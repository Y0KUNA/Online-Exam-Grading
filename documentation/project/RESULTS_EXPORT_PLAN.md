# RESULTS_EXPORT_PLAN — Export kết quả đầy đủ theo §9.4 (FR-021)

> Ticket tách từ REVIEW_APPEAL_PLAN **Q-R5**. Phạm vi: `GET /api/v1/exams/{examId}/results/export?format=csv|xlsx` (EXAM_OFFICE) trả file đúng §9.4 — hiện chỉ là stub 4 cột.
> **Trạng thái: ✅ HOÀN THÀNH** — E00–E04 xong (5/5 task + IT 4/4 + unit 7/7).
> Spec nguồn: `specification/10-implementation-spec.md` §9.4 + `source/05-api-contracts-ver-final.md` (endpoint export, Q-10).

## Bối cảnh & hiện trạng

- Endpoint stub tại `ReviewController.export` (~line 908): CSV thường, header `submissionId,finalScore,decisionSource,finalizedAt`, không BOM, không guard, không purge-aware.
- `final_result` (V2+V8) đã snapshot sẵn: `candidate_number/name/class_name`, `exam_name`, `subject`, `final_score`, `decision_source`, `finalized_at`, `retention_deadline`, `purge_status`, `retention_hold`, `submission_id` (NULL sau purge).
- Đã có sẵn: `PurgeClient.pseudonymLookup` (batch phách, chỉ khi chưa purge), `ExamGradingClient.gradingSnapshot` (attempts + `questionScores` + label GK/CL), gateway route `/api/v1/exams/*/results/**` → result-review, role EXAM_OFFICE.
- **Dữ liệu điểm câu KHÔNG được lưu lâu dài** (FR-025): sau purge exam-grading xóa `question_score`/attempts. Vì vậy export phải lấy điểm câu **lúc export** từ exam-grading cho submission chưa purge; submission đã purge → các cột phách/điểm câu/ghi chú để trống (§9.4).
- `exam_question` (exam-grading) có `order_no`, `item_code` (`C1..Cn`), `parent_question_id` — cần map `question_id → thứ tự câu` để đặt tên cột động `Câu1…CâuN`.

## Thiết kế chính

### Nguồn dữ liệu per-submission

| Cột §9.4 | Nguồn |
|---|---|
| Kỳ thi, Môn | `final_result.exam_name`, `subject` (snapshot V8) |
| SBD, Họ tên, Lớp | `final_result.candidate_number/name/class_name` |
| Phách | `PurgeClient.pseudonymLookup` batch — chỉ `purge_status ∈ {PENDING,FAILED}` |
| `GKi_Tổng` + `GKi_Câu1…N` + `GKi_GhiChú` | `grading-snapshot` per submission — chỉ attempt `status=CONFIRMED`, **không** `is_regrade` (lượt chấm lại không tham gia export; điểm chốt đã là `final_score`) |
| Điểm cuối, Nguồn quyết định | `final_result.final_score`, `decision_source` |
| Trạng thái | `final_result.purge_status` + `reviewStatus` (đang REVIEW_REQUIRED hay FINALIZED — tái dùng logic `GET /results`) |
| Ghi chú vấn đề | `review_note` join `review` của submission (rỗng sau purge vì review đã xóa) |

### Guard `RESULTS_NOT_FINALIZED` (Q-10)

Export chỉ hợp lệ khi **mọi submission của kỳ thi đều FINALIZED**. `final_result` chỉ tồn tại sau finalize nên không đủ để kiểm — cần đếm submission của exam từ submission-service. `GET /internal/v1/submissions` hiện chỉ filter `status/updatedBefore/cursor/limit` → **bổ sung param `examId`** (optional, AND vào WHERE). Guard: `count(submission where exam_id=? and status<>'FINALIZED') > 0` → 409 `RESULTS_NOT_FINALIZED` + `{warning, unfinalizedCount}`.

### Cột động theo kỳ thi

Số câu hỏi khác nhau mỗi kỳ thi → header CSV/XLSX sinh động: cố định định danh + `GK1_Tổng, GK1_Câu1…CâuN, GK1_GhiChú, GK2_…, Điểm_cuối, Nguồn_QĐ, Trạng_thái, Ghi_chú_vấn_đề`. Lấy `exam_question` ordered qua endpoint internal mới (§task E00). Attempt không có điểm câu (submission purge / chưa chấm) → ô trống, không làm lệch cột.

### Hiệu năng

- `grading-snapshot` hiện per-submission → N+1 call. Kỳ thi vài trăm bài vẫn chấp nhận được cho MVP (export là thao tác thủ công, hiếm). **Task optional E04b**: batch endpoint `POST /internal/v1/grading/grading-snapshots {submissionIds[]}` nếu cần.
- CSV/XLSX streaming (`StreamingResponseBody` hoặc SXSSF) — không load toàn bộ vào memory.

## Tasks

### E00 — exam-grading + submission: internal endpoints bổ sung
1. ✅ `GET /internal/v1/grading/exams/{examId}/questions` → `{examId, questions:[{questionId, orderNo, itemCode, maxScore}]}` ordered by `order_no`; caller allowlist `SNAPSHOT_CALLERS` (result-review-service); 404 khi exam không tồn tại. Unit test +3 case trong `InternalGradingControllerTest` — green.
2. ✅ `GET /internal/v1/submissions` thêm optional `examId` filter — param mới AND vào WHERE (`exam_id = ?`, parse UUID); test `list_examIdFilter_addsWhereClause` + cập nhật 3 call-site cũ — green.
3. ✅ Unit test 2 endpoint — `examQuestions` +3 case (ordered/404/wrong-caller), `list` +`examId` filter test; kèm overload `PurgeClient.listSubmissions(status, updatedBefore, examId, cursor, limit)` để E01 dùng (signature cũ giữ nguyên, delegate examId=null). Green.

### E01 — result-review: export assembly service ✅
1. ✅ `ExportService` (package `service/`) + `ExportController` mới — **đã tách khỏi `ReviewController`** theo yêu cầu (controller cũ chỉ còn delegate comment). `buildTable(examId)` trả `ExportTable{headers, rows}`: snapshot `final_result` + `pseudonymLookup` batch + `examQuestions` (thứ tự câu) + per-submission `gradingSnapshot` (lọc label `GK*`, status CONFIRMED; CL/regrade loại) + review notes `string_agg` + unclosed-review set. Lỗi snapshot từng bài → warn + ô trống (không fail cả export).
2. ✅ Guard `RESULTS_NOT_FINALIZED`: `countUnfinalized` page qua `listSubmissions(examId)` đếm `status<>'FINALIZED'`; controller trả 409 body `{code, warning, unfinalizedCount}` đúng Q-10. Lỗi gọi submission-service → propagate (RestTemplate throw → 500; chấp nhận MVP, có thể map 502 sau).
3. ✅ Unit test `ExportServiceTest` 6 case (assembly đủ cột, GK1+GK2 loại CL, purged blank, REVIEW_REQUIRED+notes, countUnfinalized paging, CSV BOM/escape) — green; full `:result-review-service:test` green.

### E02 — CSV đúng §9.4 ✅ (làm gộp trong E01)
1. ✅ BOM `\uFEFF`, `text/csv; charset=utf-8`, `Content-Disposition results-{examId}.csv`, `Cache-Control: no-store` (trên `ExportController`).
2. ✅ Escape RFC 4180 (quote khi `,"\n\r`, double `"`), CRLF.
3. ✅ Điểm format `BigDecimal.setScale(2).toPlainString()` — locale-independent.

### E03 — XLSX SXSSF ✅
1. ✅ `org.apache.poi:poi-ooxml:5.4.1` (pin version) trong `result-review-service/build.gradle`.
2. ✅ `ExportService.toXlsx` — `SXSSFWorkbook(100)` streaming, cùng `ExportTable`; test `toXlsx_writesReadableWorkbook` đọc lại bằng `XSSFWorkbook` verify — green.
3. ✅ `ExportController` nhận `format=csv|xlsx` (case-insensitive), content-type riêng, cùng guard/no-store; format khác → 422 `UNSUPPORTED_FORMAT`.

### E04 — purge-aware + tổng hợp
1. ✅ `purge_status ∈ {IN_PROGRESS,PURGED}` → blank cột phách/GK*/ghi chú — `ExportService.isLive` loại 2 trạng thái này khỏi `liveSet`; `pseudonymLookup`/`unclosedReviews`/`issueNotes`/`gradingSnapshot` chỉ chạy trên liveIds; row non-live render ô trống. Unit test `buildTable_purgedRow_blanksDetailColumns` cover.
2. ✅ `ExportControllerIT` 4 test trên `result_review_it` (Flyway V1–V9, mock clients): CSV trước purge đủ cột §9.4 (BOM, GK1/GK2_Tổng+Câu+Ghi chú, phách, ghi chú vấn đề), sau purge chỉ cột lõi + không gọi snapshot/pseudonym, unfinalized → 409 `{code,unfinalizedCount}`, format lạ → 422. **Bug fix phát hiện nhờ IT**: `issueNotes` query dùng `rn.note` nhưng V5 đã rename thành `rn.text` → sửa. 4/4 pass.
3. ✅ Docs: `result-review.yaml` export mô tả đầy đủ (format csv/xlsx, 409 + `unfinalizedCount`, cột §9.4, purge behavior); `exam-grading.yaml` thêm `exams/{id}/questions`; `submission.yaml` thêm collection `GET /internal/v1/submissions` (kèm `examId`); `ASSUMPTIONS.md` ghi Q-X1..X4 đã duyệt + Q-R5 → Done. YAML validate OK.

### E04b (optional) — batch snapshot endpoint
`POST /internal/v1/grading/grading-snapshots` nhận `{submissionIds:[…]}` trả map theo submissionId — chỉ làm nếu đo thấy export chậm.

## Acceptance Criteria

- [ ] `format=csv` trả UTF-8 BOM, escape RFC 4180, đủ cột §9.4, `no-store`.
- [ ] `format=xlsx` mở được bằng Excel, streaming SXSSF.
- [ ] Còn submission chưa FINALIZED → 409 `RESULTS_NOT_FINALIZED` + `unfinalizedCount`.
- [ ] Sau purge: chỉ cột lõi (định danh snapshot + điểm cuối + nguồn + trạng thái), không phách/điểm câu/ghi chú.
- [ ] Điểm câu lấy từ attempt CONFIRMED không-regrade; nhãn GK1.. theo `assigned_at`.
- [ ] Role: chỉ EXAM_OFFICE (đã có ở gateway; verify test).
- [ ] `:result-review-service:test`, `:exam-grading-service:test`, `:submission-service:test` green.

## Câu hỏi cần xác nhận

| # | Vấn đề | Đề xuất mặc định |
|---|---|---|
| Q-X1 | ~~"GKi" trong §9.4 là **giám khảo thứ i** (GK1/GK2 label) hay **phần thi thứ i**?~~ | **ĐÃ CHỐT bởi chủ dự án**: GKi = giám khảo thứ i — khớp label `GK1..GKn` của grading-snapshot và UI council. Cột động theo `graderCount` thực tế của submission. |
| Q-X2 | Lượt `is_regrade` (CL) có đưa vào export? | **Đã duyệt mặc định**: không — chỉ attempt gốc GK; điểm chốt đã phản ánh quyết định hội đồng. |
| Q-X3 | Submission `purge_status=FAILED` (purge lỗi, data còn) có lấy điểm câu không? | **Đã duyệt mặc định**: có — data còn nguyên; chỉ `IN_PROGRESS`/`PURGED` mới blank. |
| Q-X4 | Exam có submission FAILED/không chấm được thì export bị chặn? | **Đã duyệt mặc định**: có — theo đúng Q-10 "mọi bài FINALIZED"; EO phải xử lý bài lỗi trước. |

## Notes

- Không lưu điểm câu vào `final_result` — vi phạm FR-025 nếu giữ sau purge; nếu sau này cần export offline định kỳ thì cân nhắc bảng `result_export_snapshot` riêng có retention riêng.
- `reviewStatus`/`Ghi chú vấn đề` tái dùng query của `GET /results` (unclosed review → REVIEW_REQUIRED).
- FE: `frontend-demo` đã có `exportResults` mock — khi làm FE thật chỉ cần trỏ đúng endpoint + `format` param.
