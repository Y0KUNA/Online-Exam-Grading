# BE_GAP_PLAN — Bù các khoảng trống backend so với spec

> Nguồn: rà soát `requirements-ver1_2.json` (FR-001→025) + `source/05-api-contracts-ver-final.md` + `10-implementation-spec.md` §endpoint so với code hiện tại ().
> Phạm vi: chỉ **backend**. FE demo và Prometheus alert rules nằm ngoài plan này.
> **Trạng thái: ✅ HOÀN THÀNH** — G1→G7 xong hết.

## Bối cảnh & hiện trạng

Luồng lõi (upload → validate → anonymize → chấm → review → finalize → export → purge) đã hoàn chỉnh sau REVIEW_APPEAL_PLAN + RESULTS_EXPORT_PLAN. Phần thiếu tập trung ở **vòng đời kỳ thi và quản trị đề thi** — tức phần "chuẩn bị" trước khi kỳ thi chạy, và một số endpoint CRUD phụ.

| # | Khoảng trống | FR | Trạng thái |
|---|---|---|---|
| G1 | Import rubric DOCX (`import-docx`) | FR-004 | ✅ xong |
| G2 | Vòng đời kỳ thi: PATCH / activate / close + enforce `Exam ACTIVE` | FR-001, §3.2 | ✅ xong |
| G3 | Registry giám khảo theo kỳ thi (`exam_grader`) | FR-012 gián tiếp | ✅ xong  |
| G4 | CRUD thí sinh lẻ (add/PATCH/DELETE candidate) | FR-005 | ✅ xong |
| G5 | Hủy assignment (`DELETE …/assignments/{id}`) | FR-012 | ✅ xong  |
| G6 | Criteria per-question + validate điểm vs thang (BR-001) | FR-002 | ✅ xong  |
| G7 | Sai lệch tên internal endpoint | — | ✅ xong — alias 2 chiều |

---

## G1 — Import rubric DOCX (FR-004, must_have) — ✅ DONE

**Tác dụng**: giảm thao tác thủ công cho Phòng khảo thí — rubric thật là bảng chấm trong file Word, không có import thì EO phải nhập tay JSON (chậm, dễ sai, không demo được "import file → có bảng").

- ✅ `poi-ooxml:5.4.1` trong `exam-grading-service` (cùng version result-review)
- ✅ `POST /api/v1/exams/{id}/rubrics/import-docx` multipart → `DocxRubricParser` parse **bảng đầu tiên** 1-1 → `rubric.content_json` dạng `DOCX_TABLE`; response 201 `{rubricId,status:"DRAFT",table,scoreSuggestions}`
- ✅ Merge handling: `gridSpan`→colspan, `vMerge` restart/continue→rowspan; nested table / vMerge mồ côi / span vượt lưới / DOCX không bảng → 422 `UNSUPPORTED_DOCX_TABLE`; non-DOCX → 415 `UNSUPPORTED_MEDIA_TYPE`; rỗng → 422 `EMPTY_FILE`
- ✅ `scoreSuggestions` regex (`Câu N`/`C N`/`Bài N` + `X điểm/đ/pts`) — chỉ gợi ý, không tự activate
- ✅ Tests: 7 `DocxRubricParserTest` (bảng thường, vMerge rowspan, gridSpan, nested, orphan merge, non-docx, no-table) + 3 `ExamServiceTest`; multipart limit 20MB trong application.yml; gateway route sẵn có (POST exams/** → EXAM_OFFICE); OpenAPI gateway.yaml

## G2 — Vòng đời kỳ thi (FR-001, §3.2) — ✅ DONE

**Tác dụng**: "công tắc" mở/đóng kỳ thi — trước activate không ai được upload/chấm; đồng thời enforce precondition T01 "Exam ACTIVE" vốn trước đây không được check ở đâu cả.

- ✅ `PATCH /api/v1/exams/{id}` — merge fields, chỉ `DRAFT` (409 `EXAM_NOT_DRAFT`)
- ✅ `POST /{id}/activate` — guards: templateId + rubric ACTIVE + tổng `max_score` = `scale` (422 `EXAM_TEMPLATE_REQUIRED`/`EXAM_NO_ACTIVE_RUBRIC`/`SCORE_SCALE_MISMATCH`)
- ✅ `POST /{id}/close` — `ACTIVE→CLOSED` terminal (409 `EXAM_NOT_ACTIVE`)
- ✅ Rubric re-activate → bản ACTIVE cũ `SUPERSEDED` (fix luôn bug reset cả UPLOADING)
- ✅ Q-08: submission init gọi `GET /internal/v1/grading/exams/{id}/status` → 409 `EXAM_NOT_ACTIVE` / 404 / 503; `bulkAssign` check status trong tx
- ✅ Gateway PATCH→EO + role test; OpenAPI; 8 unit test `ExamServiceTest`

## G3 — `exam_grader` registry (FR-012 gián tiếp) — ✅ DONE

**Tác dụng**: giới hạn giám khảo theo kỳ thi — trước bulk-assign lấy **toàn bộ** GRADER trong hệ thống, không phân biệt môn.

- ✅ V11 migration: `exam_grader` + `added_by`/`added_at` (spec §336)
- ✅ `GET/POST/DELETE /api/v1/exams/{id}/graders` — POST validate Identity `users/lookup` (tồn tại + active + role GRADER → 422 `GRADER_NOT_REGISTERED`); GET merge `{userId,username,fullName}`; DELETE 404 khi chưa đăng ký
- ✅ `IdentityClient.usersLookup` + `HttpIdentityClient` (HMAC, caller exam-grading-service — đã có allowlist sẵn)
- ✅ `bulkAssign`: exam đã đăng ký grader → mọi `graderId` phải thuộc registry → 422 `GRADER_NOT_REGISTERED`; registry rỗng → fallback mọi GRADER (Q-B1)
- ✅ Gateway: graders endpoints EO-only mọi method (rule riêng trước broad GET); DELETE `/api/v1/exams/**` → EO
- ✅ Tests: 7 `GraderRegistryServiceTest` + 2 IT `bulkAssign` + 1 gateway role-matrix; OpenAPI gateway.yaml

## G4 — CRUD thí sinh lẻ (FR-005) — ✅ DONE

**Tác dụng**: sửa sai sót roster không cần re-import CSV — thêm/sửa/xóa lẻ.

- ✅ `POST /api/v1/exams/{id}/candidates` (JSON) — 201 projection; trùng `candidateNumber` → 409 `DUPLICATE_CANDIDATE_NUMBER`
- ✅ `PATCH /candidates/{cid}` — merge `candidateNumber`/`fullName`/`className`; sai exam → 404 `CANDIDATE_NOT_FOUND`; trùng số → 409
- ✅ `DELETE /candidates/{cid}` — chặn khi có `submission_binding` (mọi status) → 409 `CANDIDATE_HAS_SUBMISSION`; thiếu → 404
- ✅ Gateway/role sẵn có (`candidates/**` → identity, EO-only mọi method); +7 `CandidateControllerTest`

## G5 — Hủy assignment (FR-012) — ✅ DONE

**Tác dụng**: đường lui khi gán nhầm/giám khảo nghỉ — hiện không có, phải sửa DB tay.

- ✅ `DELETE /api/v1/exams/{id}/assignments/{assignmentId}` → `AssignmentService.cancelAssignment` + `AssignmentController`
- ✅ Spec §3.2 thắng Q-B2 default: `ASSIGNED|IN_PROGRESS → CANCELLED`; `COMPLETED`/`CANCELLED` → 409 `ASSIGNMENT_NOT_OPEN:<status>`; sai exam/không tồn tại → 404 `ASSIGNMENT_NOT_FOUND`
- ✅ Lượt `DRAFT` → `DISCARDED` (truy vết); lượt `CONFIRMED` → 409 `ATTEMPTS_EXIST` (dùng DISMISS/REGRADE)
- ✅ Gateway DELETE `/api/v1/exams/**` → EO đã mở từ G3; OpenAPI gateway.yaml +path
- ✅ Submission status **không revert** (submission-service sở hữu; bài vẫn GRADING chờ EO giao lại — giống `discardOpenWork`)
- ✅ Tests: +3 `InternalGradingControllerIT` trên DB thật (18/18 pass)

## G6 — Criteria + scale validation (FR-002, BR-001) — ✅ DONE

**Tác dụng**: `criteria` = tiêu chí chấm con cho rubric chi tiết; scale-check chặn đề sai thang **trước khi chấm**.

- ✅ Tổng `max_score` vs `scale` khi activate exam (G2)
- ✅ V10 migration: bảng `criterion` (question_id FK cascade, label, description, max_score>0, order_no) + `question_score.criterion_scores jsonb`
- ✅ `CRITERIA_SUM_MISMATCH` — tổng criterion.max_score = question.max_score khi lưu cây câu hỏi (`PUT …/questions/tree`, `POST …/questions`); criteria chỉ nhận trên **leaf**, non-leaf bị bỏ qua
- ✅ Criteria expose trong `GET …/questions` và `attemptContext` (mỗi node có `criteria[]`)
- ✅ `criterionScores` trong `PUT …/scores` + `PUT …/scores/{questionId}`: mọi criterionId phải thuộc câu, score ≤ max criterion, tổng = score câu → sai thì 422 `CRITERIA_SUM_MISMATCH`; snapshot jsonb lưu cùng `question_score`
- ✅ `activateRubric` check MANUAL rubric: `items[].criteria[].maxScore` tổng theo `questionOrder` (= leaf `order_no`) phải = `question.max_score` → 422 `SCORE_SCALE_MISMATCH`; `DOCX_TABLE`/content lạ bỏ qua
- ✅ Tests: +6 `ExamServiceTest`, +3 `InternalGradingControllerIT` (jsonb persist + 2 case 422)

## G7 — Align tên internal (cosmetic) — ✅ DONE

- ✅ Phát hiện spec-05 (v1.2) và spec-10 §4.2 **bất đồng có chủ đích**: spec-10 E-08 ghi nhận 05 thiếu batch lookup → thêm `POST /pseudonyms/lookup`; §4.2 dùng `attempts-confirmed` số nhiều
- ✅ Giữ canonical theo spec-10 + thêm **alias** theo spec-05: `GET /internal/v1/pseudonyms?submissionIds=…` (PseudonymController, cùng HMAC) và `POST …/attempt-confirmed` singular (InternalReviewController, cùng handler idempotent)
- ✅ Outbox event `result.attempts-confirmed` + label `operation` giữ nguyên (internal label, không phải URL)
- ✅ OpenAPI identity.yaml +GET alias; ASSUMPTIONS.md ghi nhận; +2 `PseudonymControllerTest`

## Câu hỏi mở (kèm default đề xuất)

| Mã | Câu hỏi | Đề xuất |
|---|---|---|
| Q-B1 | Exam chưa đăng ký `exam_grader` → bulk-assign dùng danh sách nào? | **Đã implement**: fallback mọi GRADER (registry rỗng = chưa cấu hình) |
| Q-B2 | DELETE assignment ở status nào? | **Đã implement theo spec §3.2**: `ASSIGNED\|IN_PROGRESS → CANCELLED`, chặn bởi lượt CONFIRMED |
| Q-B3 | `close` chặn gì? | Đã implement: chặn activate lại + bulk assign (non-ACTIVE); init đã chặn từ G2 |
| Q-B4 | Criteria bắt buộc? | **Đã implement**: optional per-question (Q-B4 default) — leaf không criteria vẫn hợp lệ; `criterionScores` chỉ bắt buộc khớp khi được gửi |
| Q-B5 | CLOSED quay lại ACTIVE? | Không — terminal (đã implement) |

## Thứ tự đề xuất

1. ~~**G2**~~ ✅ xong
2. ~~**G6**~~ ✅ xong
3. ~~**G1**~~ ✅ xong
4. ~~**G3**~~ ✅ xong
5. ~~**G4**~~ ✅ xong
6. ~~**G5**~~ ✅ xong
7. ~~**G7**~~ ✅ xong — **BE_GAP_PLAN hoàn thành toàn bộ**
