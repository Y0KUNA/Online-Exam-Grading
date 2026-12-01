# Review & Phúc khảo (Remark) Implementation Plan

> Phiên bản: 1.1 (cập nhật sau merge `feature/upload-complete-flow` → main)
> Dựa trên: `specification/10-implementation-spec.md` (v1.5) + `source/05-api-contracts-ver-final.md` (v1.3)
> Mục tiêu: Hoàn thiện luồng Review (GRADER_FLAG, SCORE_DIFFERENCE) và Phúc khảo (REMARK), gồm quyết định Hội đồng, chấm lại (REGRADE), finalize có versioning và retention_hold.
> v1.0: Bổ sung các phần còn thiếu so với code hiện tại; luồng ANONYMIZATION (T08/T11/T17/T18/T24/T27/T28) đã xong ở UPLOAD_COMPLETION_PLAN TICKET 09/10, plan này chỉ nhắc lại điểm nối.
> v1.1: Code merge mới đã implement ~60% grading attempt lifecycle (xem R00) và submission outbox→RabbitMQ; R01 đã xong. **Lưu ý lệch spec đã xử lý:** `confirmAttempt` từng tự chuyển GRADING→COMPLETED khi hết assignment — đã gỡ, giờ gọi Result `attempts-confirmed` để §9.1 quyết định (R00 task 6 + R02 task 2 một phần). Nguyên tắc giữ nguyên: exam-grading chỉ báo attempt CONFIRMED, Result quyết status bài thi — mọi logic chấm thêm sau này (cross mean, regrade…) không được đặt quyết định status ở exam-grading.

## Trả lời nhanh: luồng này thuộc service nào?

**Không thuộc riêng result-review-service.** Review là aggregate của result-review, nhưng luồng chạy qua 3 service:

| Thành phần | Owner | Ghi chú |
|---|---|---|
| `review`, `review_note`, `council_decision`, `final_result` (+`retention_hold`, versioning) | result-review-service | Đã có bảng V2–V4 |
| `POST /reviews/{id}/decision`, `/remark`, `/withdraw`, `/finalize`, `POST /submissions/{id}/reviews` | result-review-service | Result là orchestrator (§12): ghi outbox → gọi Submission `/status` |
| `submission.status` transitions T13–T16, T20–T23 | submission-service | Qua `POST /internal/v1/submissions/{id}/status` — **đã có đủ transition** trong `SubmissionStatusMachine` |
| Lượt chấm, `question_score`, `is_regrade`, SINGLE_REVIEW assignment, `grading-snapshot`, `attempts-confirmed`, `grader-flag` | exam-grading-service | **Đã có ~60%** (attempt lifecycle cơ bản sau merge) — còn regrade/§9.1 delegation, xem R00 |

## Hiện trạng code (đã kiểm chứng)

**Đã có:**
- result-review: `review`/`review_note`/`council_decision`/`final_result` (V2–V4: `authorized_action`, `resolution_type`, `created_by`, unique index 1 review chưa đóng); `ReviewController` (list/detail/decision/council-decision/results/export); `InternalReviewController` (`POST /reviews` chỉ ANONYMIZATION, `replace-authorization`, `{id}/state`, `resolve-action`, `resolve-replace`); `RetentionScheduler` + `PurgeClient` (đã tôn trọng `retention_hold`, `resumeGrading` cho T28).
- submission: `SubmissionStatusMachine` đủ mọi transition cần thiết (kể cả `FINALIZED→REVIEW_REQUIRED`, `REVIEW_REQUIRED→COMPLETED/FINALIZED/GRADING/READY_FOR_GRADING`); internal `/status` + `/finalize` (T20) đã có; `anonymization-issues` (T27), `retry` (T17–T19), replace-file (T24/T25) đã xong.
- exam-grading (sau merge): grading attempt lifecycle **đã có nền** — `GET /api/v1/grading/assignments`, `POST .../attempts` (`startAttempt`), `GET .../attempts/{id}` + `/context` (anonymized URL + questions + rubric ACTIVE + rubric PDF presign), `PUT .../scores` (bulk + per-question, validate `score ∈ [0,maxScore]`), `POST .../confirm` (đủ leaf questions → CONFIRMED, `total_score`=Σ); `bulkAssign` đã gọi Submission `/status` → GRADING; internal `attempt-summary` + `discard-open-work` (replace-file saga đang dùng); schema `grading_attempt`/`question_score(needs_review,note)`/`exam_question` hierarchy/rubric file; `DISCARDED` status đã dùng.
- submission: ngoài `submission_outbox`→RabbitMQ cho processing jobs (`SubmissionOutbox`/`SubmissionOutboxRelay`, V17 — **không phải** outbox §12), `/internal/v1/submissions/{id}/status` idempotent (`expectedStatus` optional, conditional update), `/finalize` (T20) đã có.
- gateway: route `/api/v1/grading/**` → exam-grading; GRADER role cho GET/POST `/api/v1/grading/**`.
- common: `outbox` package chỉ có `InMemoryOutbox`/`OutboxRelay`/`OutboxPublisher` — **chưa có `outbox_event` table cho status-call outbox §12**.

**Còn thiếu (gap) — cập nhật v1.1:**
1. exam-grading: `is_regrade`/`attempt_no`/`rubric_id`/`review_id` + nới `UNIQUE(submission_id,grader_id)`; SINGLE_REVIEW + probe `ACTION_AUTHORIZED(REGRADE)`; pseudonym trong list/context; `needsReview` bắt buộc note + gọi Result `grader-flag`; mã lỗi đúng 422/409; **`confirmAttempt` đang tự COMPLETED — phải chuyển sang gọi Result `attempts-confirmed` để §9.1 quyết định**; `grading-snapshot`, `assignments/check`; nhãn GK/CL; outbox cho status calls.
2. result-review: tạo Review `GRADER_FLAG` (kèm merge note D-21), `SCORE_DIFFERENCE`, `REMARK`; đánh giá §9.1 khi attempt confirmed; T26 (regrade confirmed → Review về OPEN); public `remark`/`withdraw`/`finalize`/`reviews`(GRADER); cửa sổ remark §9.5 + `retention_hold`; finalize saga §9.2 versioning; review detail đầy đủ (attempts GK/CL + graderId + anonymizedFileAccessUrl + allowedDecisions); outbox §12.
3. Gateway: route + role cho `/api/v1/submissions/{id}/{remark,reviews,finalize}` + `POST /api/v1/submissions/{id}/assignments` → exam-grading (hiện catch-all gửi về submission-service); **bug còn nguyên**: `PUT /api/v1/grading/**` bị rule EXAM_OFFICE (line ~40) chặn trước rule GRADER (line ~42) → GRADER không PUT được scores; thiếu rule `withdraw`.
4. Schema: result-review đã xong (R01/V5); còn thiếu cột grading regrade (xem R00 task 1).

---

### TICKET R00: Grading Attempt Lifecycle (PREREQUISITE — exam-grading-service)

**Mức độ ưu tiên:** Cao — chặn mọi ticket sau
**Dependencies:** R01 (đã xong)
**Ước tính:** còn ~6-8 giờ (đã làm ~60% qua merge)
**Trạng thái:** ✅ ĐÃ THỰC HIỆN (code) — lifecycle + regrade/§9.1 delegation đầy đủ; phần còn lại là dependency sang R03 (outbox) và R05 (gateway route)
**Luồng liên quan:** Chấm (attempt lifecycle) — nền cho GRADER_FLAG/SCORE_DIFFERENCE/REMARK/REGRADE

> Cập nhật v1.1: merge `feature/upload-complete-flow` đã implement phần lớn task 2–6, 8, 12. Phần còn lại tập trung vào regrade + tích hợp Result.

#### Task con:
1. ✅ Migration exam-grading — `V7__grading_regrade.sql`: `grading_assignment.review_id uuid` (không FK — review ở DB khác); `grading_attempt` thêm `attempt_no int NOT NULL DEFAULT 1`, `is_regrade boolean NOT NULL DEFAULT false`, `rubric_id uuid REFERENCES rubric`; `UNIQUE(submission_id,grader_id)` → partial unique (thường: `WHERE review_id IS NULL`, regrade: unique `(review_id,grader_id)`). Flyway V7 applied OK trên `exam_grading_it` @5434; IT 15/15 pass. `question_score` đã có `needs_review`/`note`.
2. ✅ `GET /api/v1/grading/assignments` — đã có sẵn + **đã thêm `pseudonym`**: `IdentityClient`/`HttpIdentityClient` mới gọi Identity `POST /internal/v1/pseudonyms/lookup` (HMAC, caller `exam-grading-service` đã có trong allowlist); `listAssignments` batch-lookup và merge `pseudonym` vào từng item; grader chỉ thấy bài mình được giao (`WHERE grader_id=?`).
3. ✅ `POST .../attempts` (`startAttempt`) — **đã bổ sung**: `attempt_no` = max+1 trong assignment, `is_regrade` = `review_id IS NOT NULL`, `rubric_id` = rubric ACTIVE mới nhất (`version desc`); response trả `attemptNo`/`isRegrade`/`rubricId`; vẫn idempotent (trả attempt đầu tiên nếu đã có).
4. ✅ `GET .../attempts/{id}/context` — **đã bổ sung `examId` + `pseudonym`** (qua `IdentityClient`); context không trả `question_score`/note của lượt nào → FR-024 (regrade không thấy điểm cũ) tự động thỏa, cần giữ khi thêm field sau này.
5. ✅ `PUT .../scores[/{questionId}]` — **đã bổ sung**: score ngoài `[0,maxScore]` → **422 `SCORE_OUT_OF_RANGE`**; attempt không còn DRAFT → **409 `ATTEMPT_NOT_EDITABLE`**; `needsReview=true` **kèm note không rỗng** → `ResultClient.graderFlag` gọi `POST /internal/v1/submissions/{id}/reviews/grader-flag` `{graderId,attemptId,reason}` + header `Idempotency-Key=attemptId:flag:<questionId>` (spec 05: `{graderId,reason}` — gửi kèm attemptId để dùng sau); `needsReview` không note chỉ lưu cờ, không gọi (Q-04/AT-F14c). ⚠️ Endpoint `grader-flag` phía Result chưa có (R02) — gọi sẽ 404 cho tới khi R02 xong; chuyển sang outbox ở R03.
6. ✅ `POST .../confirm` — đã gỡ direct `GRADING→COMPLETED` và `remaining==0` block; giờ sau commit gọi Result `POST /internal/v1/submissions/{id}/attempts-confirmed` `{submissionId,attemptId}` (idempotency-key = attemptId, gọi qua `afterCommit`). Response trả thêm `attemptNo`/`isRegrade`; giữ check "đủ required leaf questions".
7. 🟡 `POST /api/v1/submissions/{submissionId}/assignments` SINGLE_REVIEW — **đã implement** trong exam-grading: `AssignmentController.singleReview` + `AssignmentService.singleReviewAssign`; body `SingleReviewAssignmentRequest{graderId,mode,regrade,reviewId}`; `reviewId` bắt buộc (422 `REVIEW_ID_REQUIRED`), probe Result `GET /internal/v1/reviews/{id}/state` qua `ResultClient.reviewState` mới — phải `ACTION_AUTHORIZED`+`authorizedAction=REGRADE` và cùng submission (403 `REVIEW_NOT_AUTHORIZED`/409 `REVIEW_SUBMISSION_MISMATCH`); exam_id lấy từ assignment cũ của submission (422 `NO_PRIOR_GRADING` nếu chưa từng chấm); assignment có `review_id` → attempt `is_regrade=true` tự động; idempotent theo `(submission,grader,review)`; check submission status trong tx (phải `REVIEW_REQUIRED`/`GRADING`, khác → 409) rồi afterCommit `REVIEW_REQUIRED→GRADING` expectedStatus (T15b, lỗi → retry ở call sau). ⬜ Còn: gateway route (R05), IT test.
8. ✅ Bulk assign — `bulkAssign` đã gọi `changeStatus(submissionId,"GRADING",0)` từng bài sau khi tạo assignments; ⬜ nâng cấp: truyền `expectedStatus=READY_FOR_GRADING` + chuyển sang outbox khi R03 xong.
9. ✅ Internal `GET /internal/v1/grading/submissions/{id}/grading-snapshot` — đã implement trong `InternalGradingController` (path `/internal/v1/grading/...`): trả `{examId,crossGradingEnabled,graderCount,threshold,attempts:[{attemptId,graderId,totalScore,confirmedAt,isRegrade,status,attemptNo,questionScores[{questionId,score,note}]}]}`; allowlist `SNAPSHOT_CALLERS = result-review-service`.
10. ✅ Internal `GET /internal/v1/grading/submissions/{id}/assignments/check?graderId=` — đã implement trong `InternalGradingController` (allowlist `SNAPSHOT_CALLERS`), trả `{assigned:boolean}` (assignment `status<>'CANCELLED'`); client phía Result: `ExamGradingClient.assignmentCheck`/`HttpExamGradingClient` sẵn sàng cho R02 public GRADER_FLAG.
11. ✅ Nhãn GK/CL: helper `labelsFor` trong `AssignmentService` — window `row_number() over (partition by submission_id, review_id is null order by assigned_at, assignment_id)`; `review_id IS NULL` → `GK{n}`, có `review_id` → `CL{n}`. Trả `label` trong `listAssignments`, `attemptContext`, và `grading-snapshot` (attempts[].label).
12. ✅ Unit + IT tests — `InternalGradingControllerIT` bổ sung: `gradingSnapshot_returnsConfigAttemptsLabelsAndScores` (config + attempts + label GK/CL + questionScores), `gradingSnapshot_rejectsNonReviewCaller` (403), `assignmentCheck_reportsLiveAssignmentOnly`, `singleReviewAssign_createsRegradeAssignmentAndSyncsStatus` (review_id, T15b status sync, idempotent replay), `singleReviewAssign_rejectsUnauthorizedReview` (409 mismatch). IT exam-grading pass toàn bộ.

**Acceptance Criteria:**
- Grader chấm đủ câu → confirm → Result nhận `attempts-confirmed` → submission COMPLETED/REVIEW_REQUIRED đúng §9.1 (**không còn auto-COMPLETED**).
- `needsReview`+note → Review GRADER_FLAG mở (hoặc gộp note).
- SINGLE_REVIEW với reviewId hợp lệ → assignment regrade, giám khảo không thấy điểm cũ.

---

### TICKET R01: Schema migrations (result-review + submission nếu cần)

**Mức độ ưu tiên:** Cao
**Dependencies:** Không có
**Ước tính:** 2-3 giờ
**Trạng thái:** ✅ ĐÃ THỰC HIỆN (V5__review_remark_schema.sql; Flyway V5 applied OK trên `result_review_it` @5435)

#### Task con:
1. ✅ result-review migration mới — `V5__review_remark_schema.sql`:
   - ✅ `review` thêm `previous_status varchar(30)`, `regrade_attempt_id uuid`; **không** thêm `opened_by` — dùng `created_by` cho mọi actor (Q-R2); `technical_code` chỉnh về `varchar(40)`.
   - ✅ `review_note` rename `grader_id`→`author_id`, `note`→`text`, thêm `author_label varchar(10)` (theo spec §5).
   - ✅ `council_decision` thêm `decided_by uuid`, `decision_source varchar(10)` (`COUNCIL|REMARK`, CHECK), `final_score` → `numeric(7,2)` + CHECK bắt buộc score khi `SET_FINAL_SCORE`.
   - ✅ `final_result` thêm `superseded_at timestamptz` + partial unique `uq_final_result_submission_version(submission_id,version) WHERE submission_id IS NOT NULL`.
   - ✅ Index/partial unique `uq_review_one_unclosed` đã có (`one_open_review_per_submission`) — giữ nguyên.
2. ✅ submission-service: đã kiểm — `binding_released` (V11), `current_file_version` (V2), `finalized_at`/`retention_deadline` (V15) đều có; **không cần migration mới**.
3. ✅ exam-grading: migration nằm ở R00 task 1 — đã làm (`V7__grading_regrade.sql`).
4. ✅ Test Flyway migrate trên DB thật — V5 applied thành công trên `result_review_it` @5435 (flyway_schema_history: V1–V5 success); `RetentionSchedulerIT` 5/5 pass.

**Acceptance Criteria:** Schema khớp §5 spec 10; không phá data hiện có.

---

### TICKET R02: result-review — Review creation mở rộng + §9.1 evaluation

**Mức độ ưu tiên:** Cao
**Dependencies:** R00 (attempts-confirmed), R01
**Ước tính:** 10-12 giờ
**Trạng thái:** ✅ HOÀN THÀNH — status call đã outbox hóa ở R03, remark/decide flow hoàn thiện ở R04
**Luồng liên quan:** Review (GRADER_FLAG merge D-21, SCORE_DIFFERENCE T14) + Chấm (§9.1)

#### Task con:
1. ✅ `InternalReviewController`: tách `createReview` theo `reasonType`:
   - ✅ `ANONYMIZATION` — giữ nguyên (đã có); `POST /internal/v1/reviews` giờ reject `reasonType` khác → 422 `UNSUPPORTED_REASON_TYPE`.
   - ✅ `GRADER_FLAG` — endpoint riêng `POST /internal/v1/submissions/{id}/reviews/grader-flag` `{graderId,attemptId,reason}` (khớp HttpResultClient exam-grading): examId + nhãn GK/CL lấy từ `grading-snapshot` theo `attemptId` (404 `ATTEMPT_NOT_FOUND`, 502 `GRADING_SNAPSHOT_UNAVAILABLE`); đã có Review chưa đóng → **gộp** `review_note` (`author_id=graderId`, `author_label=GK/CLn`), trả 200 `{reviewId,merged:true}` (D-21/E-16); chưa có → tạo OPEN `created_by=graderId` (T14) + statusSync `GRADING→REVIEW_REQUIRED` reasonCode `GRADER_FLAG` (lỗi → `statusSync:PENDING`). Idempotency `attemptId:flag:<questionId>` qua `idempotency_record` (actor=system UUID, operation=`grader-flag`). Race `uq_review_one_unclosed` → fallback merge.
   - ✅ `SCORE_DIFFERENCE` — chỉ Result tự tạo (§9.1, trong `attemptConfirmed`), `created_by`=system UUID.
   - ⬜ `REMARK` — chỉ qua public `/remark` (R04), không mở internal chung.
2. ✅ Internal `POST /internal/v1/submissions/{id}/attempts-confirmed` — đã implement trong `InternalReviewController.attemptConfirmed` (sync, chưa qua outbox — R03 sẽ chuyển): snapshot qua `ExamGradingClient`/`HttpExamGradingClient` mới (HMAC `result-review-service`); T26 reopen REGRADE; Q-05 unclosed review → `SKIPPED_OPEN_REVIEW`; đủ lượt CONFIRMED (cross `graderCount`/single 1, bỏ `is_regrade`) → mọi cặp `|ti−tj| ≤ threshold` → Submission `COMPLETED` (T13), vượt → tạo Review `SCORE_DIFFERENCE` OPEN + `REVIEW_REQUIRED` reasonCode `SCORE_DIFFERENCE` (T14); chưa đủ → `WAITING`; lỗi snapshot → 502 `GRADING_SNAPSHOT_UNAVAILABLE`; lỗi status call → `statusSync:PENDING` trong response. ✅ IT xong (`InternalReviewControllerIT`, 9 test trên `result_review_it`). Fix kèm: uuid từ snapshot JSON (String) phải `UUID.fromString` trước khi bind cột uuid (tránh PSQLException varchar→uuid). ⬜ Còn: chuyển status call sang outbox §12 (R03).
3. ✅ T26: đã implement trong `attemptConfirmed` — attempt `is_regrade` CONFIRMED + Review `ACTION_AUTHORIZED(REGRADE)` → Review về `OPEN`, gán `regrade_attempt_id`, clear `authorized_action`, `version+1`, status `GRADING→REVIEW_REQUIRED` reasonCode `REGRADE` (theo bảng T26 spec; plan v1.1 ghi ngược chiều). ✅ IT xong (`attemptConfirmed_regradeConfirmed_reopensAuthorizedReview_t26` + `regradeNotConfirmed_keepsAuthorizedReview`). ⬜ Còn: verify `decide()` chỉ cho `SET_FINAL_SCORE` sau đó (§3.2 quy tắc 4) — kiểm ở R04 task 6.
4. ✅ `GET /reviews/{id}` nâng cấp đúng §4.1 — `ReviewController.detail` trả: `reasonType`, `technicalCode`, `detail` (jsonb parse), `reason`, `status`, `authorizedAction`, `resolutionType`, `previousStatus`, `regradeAttemptId`, `openedAt`/`resolvedAt`/`version`, `notes[]` (authorId/authorLabel/text/createdAt), `attempts[]` từ `grading-snapshot` (label GK/CL, graderId, totalScore, questionScores — snapshot lỗi → `[]`), `allowedDecisions[]` (§3.2: chỉ khi OPEN; `regrade_attempt_id` có giá trị → chỉ `SET_FINAL_SCORE`), `anonymizedFileAccessUrl`+`...ExpiresAt` qua `PurgeClient.anonymizedFileAccess` mới (404/409 `FILE_NOT_READY` → null). 404 `REVIEW_NOT_FOUND` khi không có. `GET /reviews` thêm `reasonType`, `limit` (default 50, max 200), cursor pagination opaque base64 `(grp|openedAt|reviewId)` — ordering unclosed-first + `opened_at desc`, response `{items,nextCursor}` (D-06). Fix kèm: `decide()` rule 4 — post-regrade chỉ `SET_FINAL_SCORE` (trước đây matrix GRADER_FLAG chặn luôn → T16 không chạy được). IT: `ReviewControllerIT` (cursor pagination OPEN-first, reasonType filter, detail projection) + unit test mới.
5. ✅ `review_note` endpoint nội bộ hoặc qua grader-flag path — gộp note đã ở task 1; public không cần `POST /reviews/{id}/notes` (frontend-demo có nhưng spec không định nghĩa public — Q-R4: không làm).
6. 🟡 Unit + IT — xong cho task 1–4 (`InternalReviewControllerTest` 8, `InternalReviewControllerIT` 9, `ReviewControllerTest` +7, `ReviewControllerIT` 3); còn bổ sung khi R04 (remark/withdraw/finalize) implement.

**Acceptance Criteria:**
- Confirm đủ lượt hợp lệ → COMPLETED; chênh > threshold → Review SCORE_DIFFERENCE OPEN.
- GRADER_FLAG khi đã có Review → merged note, không tạo review thứ hai.
- Review detail trả đủ attempts/allowedDecisions/anonymizedFileAccessUrl.

---

### TICKET R03: Transactional outbox §12 (common JDBC + wire vào result-review/exam-grading/submission)

**Mức độ ưu tiên:** Cao — spec §12 ghi "bắt buộc" cho các luồng T13–T16, T20–T23, attempts-confirmed, grader-flag
**Dependencies:** R01 (có thể song song)
**Ước tính:** 8-10 giờ
**Trạng thái:** ✅ HOÀN THÀNH — release-binding giữ sync theo Q-R3, worker createReview giữ sync (ngoài bảng §12)

#### Task con:
1. ✅ Migration `outbox_event` (§12 DDL) cho result-review (**V6**), exam-grading (**V8**), submission (**V18**) — bảng riêng theo §12, không tái dùng `submission_outbox` (V17, schema RabbitMQ khác). Đã verify Flyway apply trên `result_review_it`@5435 / `exam_grading_it`@5434 / `submission_it`@5433 qua IT hiện có. Release-binding hiện gọi sync best-effort trong cleanup job — theo Q-R3 giữ nguyên.
2. ✅ `common` outbox infra (`vn.edu.examgrading.common.outbox`, common/build.gradle thêm spring-jdbc/context/tx + micrometer + slf4j):
   - ✅ `JdbcOutboxPublisher.enqueue(...)` — insert PENDING trong cùng transaction của caller (JdbcTemplate chung tx), `on conflict (idempotency_key) do nothing` → replay an toàn.
   - ✅ `JdbcOutboxRelay.sweep()` — `FOR UPDATE SKIP LOCKED`, ordering §12 rule 4 (chỉ event `status<>'SENT'` sớm nhất chưa SENT của mỗi `aggregate_id` được gửi — event DEAD trước đó chặn cho tới khi replay), backoff 5s→30s→2m→10m→30m cap, `attempts>=maxAttempts`(20) → DEAD + metric `outbox_dead_total` + log ERROR; `OutboxRoute` SPI per `type`, `OutboxDeliveryException` Kind {RETRYABLE, BUSINESS_REJECTED→DEAD, ALREADY_AT_TARGET→SENT}.
   - ✅ `OutboxRelayJob` — `@Scheduled` `${OUTBOX_RELAY_INTERVAL_MS:2000}` (env name đúng spec).
   - ✅ Unit test `JdbcOutboxRelayTest` (8 test: SENT/retry-backoff/DEAD-max/business/alreadyAtTarget/no-route/backoff schedule/publisher).
   - ⬜ Wiring per-service (bean registration + routes + `@EnableScheduling` cho exam-grading) nằm ở task 4.
3. ✅ `POST /internal/v1/outbox/{eventId}/replay` mỗi service — `InternalOutboxController` mới ở cả 3 service (exam-grading/submission/result-review), verify HMAC service signature với caller = **chính service đó** (spec §12 rule 6: "service signature của chính service đó"); logic dùng chung `common.outbox.OutboxReplay`: chỉ `DEAD` → reset `PENDING` (attempts=0, next_attempt_at=now); PENDING/SENT → 409 `OUTBOX_EVENT_NOT_REPLAYABLE`, missing → 404. Unit test `OutboxReplayTest` (4 case).
4. ✅ Wire các luồng §12 (phần đã implement; T20–T23 chờ R04):
   - ✅ Exam&Grading → Result: `attempts-confirmed` + `grader-flag` — `AssignmentService` enqueue `outbox_event` **cùng transaction** với Attempt=CONFIRMED / QuestionScore (type `result.attempts-confirmed`/`result.grader-flag`, target `result-review-service`, key = attemptId / `attemptId:flag:<questionId>`); fallback sync khi `outbox==null` (test ctor).
   - ✅ Exam&Grading → Submission `/status`: bulk T12 (`bulk:<subId>:<uuid>` per call) + SINGLE_REVIEW T15b (`t15b:<reviewId>:<subId>`, trong tx thay afterCommit).
   - ✅ Result → Submission `/status`: T13 (`completed:<subId>`), T14 SCORE_DIFFERENCE (`score-diff:<reviewId>`), T14 GRADER_FLAG (`grader-flag:<reviewId>`), T26 (`t26:<reviewId>`) — `InternalReviewController.statusEvent()` enqueue cùng tx (`@Transactional` mới thêm); fallback `statusSync` khi `outbox==null`.
   - ✅ Beans: `OutboxConfig` mỗi service (publisher/relay `maxAttempts=20,batch=50`/job) + `@EnableScheduling` exam-grading; routes trong `common.outbox`: `HttpPostOutboxRoute` (generic signed POST, 4xx→DEAD) + `SubmissionStatusOutboxRoute` (chung, 409 `ILLEGAL_TRANSITION` → GET submission check đã-đúng-status thì SENT theo §12 rule 3). Common thêm jackson-databind.
   - ⬜ Submission → Identity release-binding: giữ sync theo Q-R3.
   - ⬜ Submission → Result reviews (worker T08/T11 `createReview`): vẫn sync — cân nhắc chuyển khi R04/R06.
5. ✅ Phía nhận idempotent:
   - ✅ Submission `/status` — đã idempotent sẵn (replay tại đích → 200, `expectedStatus` + conditional update); route `SubmissionStatusOutboxRoute` gửi `Idempotency-Key` nhưng endpoint không cần vì natural idempotency.
   - ✅ Result `grader-flag` — `idempotency_record` operation `grader-flag` (đã có từ R02).
   - ✅ Result `attempts-confirmed` — thêm `Idempotency-Key` header + `idempotency_record` operation `attempts-confirmed` (actor=system UUID); replay trả stored response, không eval lại. IT `attemptConfirmed_sameIdempotencyKey_replaysStoredResponse`.
   - 🐛 **Bug fix kèm**: insert `idempotency_record` trong `finishFlag`/`attempts-confirmed` ban đầu swap `operation`↔`idempotency_key` (literal operation bind vào cột key) → replay lookup không bao giờ match trên DB thật; unit test mock jdbc không bắt được, IT mới phát hiện. Đã sửa cả hai (exam-grading `discard-open-work` insert vốn đúng).
6. ✅ Reconcile dự phòng §12:
   - ✅ Submission `GET /internal/v1/submissions?status=&updatedBefore=&cursor=&limit=` — keyset pagination `(updated_at, submission_id)`, cursor opaque base64 `instant|uuid`, `nextCursor` rỗng = hết trang, limit clamp 1–500, READ_CALLERS. Test trong `InternalSubmissionControllerTest` (+3).
   - ✅ Result `ReconcileGradingJob` (`job/`, `@Scheduled(cron=${RECONCILE_GRADING_CRON:0 */15 * * * *})`, stale `${app.reconcile.stale-minutes:15}`, page `${app.reconcile.page-size:100}`): page qua feed GRADING cũ hơn cutoff → gọi `attemptConfirmed(submissionId, {}, null)` (luôn eval lại, không dùng idempotency record — tự nhiên idempotent) → metric `reconcile_fixed_total` khi result ∈ {COMPLETED, REVIEW_REQUIRED, T26}; lỗi từng bài/feed chỉ log, không chết sweep. `PurgeClient.listSubmissions` (GET ký HMAC). `ReconcileGradingJobTest` 5 case.
7. ✅ Unit + IT — `OutboxRelayIT` (result-review, `result_review_it`@5435, Flyway rebuild): 8 test trên DB thật với fake routes — ordering theo aggregate, backoff+retry, maxAttempts→DEAD, business→DEAD, alreadyAtTarget→SENT, publisher duplicate key no-op, DEAD→replay→redelivery, no-route→DEAD.
   - 🐛 **Bug fix kèm (2)**: (a) `JdbcOutboxPublisher` đặt `?::jsonb` cast sai cột (gắn vào `idempotency_key` thay `payload`) → BadSqlGrammarException trên DB thật, mock test không bắt được; (b) ordering §12 dùng `created_at` — các event cùng transaction có `now()` identical → "earliest non-SENT" không xác định → thêm cột `seq bigint GENERATED BY DEFAULT AS IDENTITY` (migration result-review V7 / exam-grading V9 / submission V19) và relay order/block theo `seq`.
   - Lưu ý semantics: mỗi sweep chỉ claim event sớm nhất chưa-SENT của mỗi aggregate → event thứ 2 cùng aggregate cần sweep kế tiếp (đã verify trong IT).

**Acceptance Criteria:** Kill service B → A vẫn commit, relay gửi lại đúng thứ tự, không mất event; replay DEAD hoạt động. ✅


---

### TICKET R04: result-review — Public remark/withdraw/finalize/reviews + cửa sổ §9.5

**Mức độ ưu tiên:** Cao
**Dependencies:** R02, R03 (outbox), R01
**Ước tính:** 10-12 giờ
**Trạng thái:** ✅ HOÀN THÀNH — 8/8 task (đây là TICKET 11 của UPLOAD_COMPLETION_PLAN, mở rộng đầy đủ)
**Luồng liên quan:** Phúc khảo T21–T23, T16, finalize T20 (§9.2/§9.5)

#### Task con:
1. ✅ `POST /api/v1/submissions/{id}/remark` (EO) — **ĐÃ THỰC HIỆN**: `ReviewController.remark` (`@Transactional`): reason bắt buộc → 422 `REASON_REQUIRED`; status lấy qua `PurgeClient.submissionDetail` (GET internal đã ký, mới thêm); chỉ `COMPLETED`/`FINALIZED` (khác → 409 `INVALID_STATE`); Review chưa đóng → 409 `REVIEW_ALREADY_OPEN` (check + unique index). FINALIZED: `allow-after-finalized=false` → 409 `REMARK_WINDOW_CLOSED`; `purge_status∈{IN_PROGRESS,PURGED,FAILED}` hoặc thiếu current result → 409 `PURGED_DATA_UNAVAILABLE`; `window-days>0` check `min(finalized_at)+N` → 409 `REMARK_WINDOW_CLOSED`; conditional update `retention_hold=true` (0 dòng → 409, thua race scheduler — AT-H08). Review `REMARK` OPEN (`previous_status`, `created_by`=JWT sub decode best-effort) + outbox `submission.status→REVIEW_REQUIRED` reasonCode `REMARK` expectedStatus hiện tại, cùng tx; fallback sync `changeStatus` khi không có publisher. Config `app.remark.window-days`/`allow-after-finalized` → env `REMARK_WINDOW_DAYS`/`REMARK_ALLOW_AFTER_FINALIZED` trong application.yml. Unit test `ReviewControllerTest` +9 case pass; full `:result-review-service:test` green.
   - ✅ FINALIZED: conditional update `final_result SET retention_hold=true WHERE is_current AND purge_status='PENDING' AND retention_deadline>now AND retention_hold=false` — 0 dòng → 409 `REMARK_WINDOW_CLOSED` (`purge_status∈{IN_PROGRESS,PURGED,FAILED}` → 409 `PURGED_DATA_UNAVAILABLE`); `REMARK_WINDOW_DAYS>0` check `first_finalized_at` (Q-14, config `app.remark.window-days`, `app.remark.allow-after-finalized`).
   - ✅ Tạo Review `REMARK` OPEN (`previous_status`, `reason`, `created_by`=JWT sub) **trong cùng transaction với hold** → outbox → Submission `COMPLETED|FINALIZED→REVIEW_REQUIRED` (T21/T22, reasonCode `REMARK`). Đã có Review chưa đóng → 409 `REVIEW_ALREADY_OPEN`.
2. ✅ `POST /api/v1/reviews/{id}/withdraw` (EO) — **ĐÃ THỰC HIỆN**: `ReviewController.withdraw` (`@Transactional`): chỉ `reason_type=REMARK` + status `OPEN|ACTION_AUTHORIZED` (khác → 422 `DECISION_NOT_ALLOWED` / 409 `REVIEW_ALREADY_DECIDED`); lấy status hiện tại qua `submissionDetail` làm `expectedStatus`; gọi `examGrading.discardRegrade(reviewId)` trước (idempotent, lỗi → 502 `GRADING_UNAVAILABLE`) → Review `RESOLVED(WITHDRAWN)` conditional update → `previous_status=FINALIZED` thì `retention_hold=false` (D-15 giữ nguyên finalized_at/deadline) → outbox `submission.status` về `previous_status` reasonCode `REMARK_WITHDRAWN`. Exam-grading: `AssignmentService.discardRegrade` (hủy assignment `review_id` + discard attempt DRAFT; CONFIRMED giữ lịch sử FR-024) + `POST /internal/v1/grading/reviews/{id}/discard-regrade` (caller result-review). Submission: `SubmissionStatusMachine` thêm `GRADING→FINALIZED` (T23 khi đang chấm lại bài FINALIZED — spec line 146). Unit test +6 case pass.
3. ✅ `POST /api/v1/submissions/{id}/finalize` (EO, `{confirm:true}`) — **ĐÃ THỰC HIỆN**: `ReviewController.finalize` (`@Transactional`): `confirm!=true` → 422 `CONFIRM_REQUIRED`; FINALIZED + có current result → 200 idempotent cùng `resultId` (E-10); status khác COMPLETED → 409 `INVALID_STATE`; Review chưa đóng → 409 `OPEN_REVIEW`; confirmed non-regrade < required (cross?`graderCount`:1) → 409 `INSUFFICIENT_GRADING`; score ∈ [0,`exam.scale`] → 422 `SCORE_OUT_OF_RANGE`. Nguồn điểm: `CouncilDecision SET_FINAL_SCORE` mới nhất (source `REMARK` nếu review REMARK, else `COUNCIL`) → cross mean HALF_UP scale2 → single. Snapshot identity (`PurgeClient.submissionIdentity`) + exam core/scale (exam-grading `GET /internal/v1/exams/{id}/core`+`/scale` — **đã thêm**, SNAPSHOT_CALLERS) lưu vào `final_result` (migration **V8** thêm `candidate_id/candidate_number/candidate_name/exam_name/subject` theo spec 04). Lần đầu: v1 `is_current`, `retention_deadline=+365d`; re-finalize: 1 tx supersede (`is_current=false,superseded_at=now`) + insert v(n+1) copy nguyên deadline (D-15). Outbox route mới `submission.finalize` (`SubmissionFinalizeOutboxRoute` trong common → `POST /internal/v1/submissions/{id}/finalize`, 409 probe status==FINALIZED → delivered); fallback sync `PurgeClient.finalizeSubmission` khi không có publisher (lỗi → 202 `statusSync:PENDING`). Unit test +8 case pass; full suite green.
   - ✅ Submission `COMPLETED`, không Review chưa đóng, đủ lượt → xác định nguồn: `CouncilDecision SET_FINAL_SCORE` mới nhất (`decision_source`=`COUNCIL` hoặc `REMARK`) → else cross mean → else single.
   - ✅ Snapshot identity (Identity `GET /internal/v1/submissions/{id}/identity`) + exam core (exam-grading `GET /internal/v1/exams/{id}/core`, `/scale` — **cần thêm**, xem 05 line 19).
   - ✅ `finalized_at=now`, `retention_deadline=+1 năm lịch UTC`; FinalResult `version=1,is_current` lần đầu; **sau phúc khảo**: 1 transaction — bản cũ `is_current=false,superseded_at=now`, insert `version+1` (`is_current`, `retention_hold=false`, **copy nguyên `retention_deadline` từ v1**, D-15).
   - ✅ Outbox → Submission `/finalize` (T20; submission endpoint đã idempotent E-10). Lỗi giữa chừng → retry an toàn theo `submissionId+version`.
4. ✅ `POST /api/v1/submissions/{id}/reviews` public — **ĐÃ THỰC HIỆN**: `ReviewController.createReview` (`@Transactional`): chỉ `reasonType=GRADER_FLAG` (khác → 422 `UNSUPPORTED_REASON_TYPE`, REMARK chỉ qua `/remark`); `reason` trống → 422 `REASON_REQUIRED`; `graderId`=JWT `sub` (không parse được → 403 `RESOURCE_FORBIDDEN`); `examGrading.assignmentCheck` fail → 403 `RESOURCE_FORBIDDEN`; status ≠ GRADING → 409 `INVALID_STATE`. Review chưa đóng → **gộp note** 200 `{merged:true}` (D-21/E-16, `author_label`=nhãn GK/CL từ snapshot, race insert → merge fallback). Tạo mới → outbox `submission.status→REVIEW_REQUIRED` expectedStatus `GRADING` reasonCode `GRADER_FLAG` (T14) cùng tx; fallback sync `changeStatus`. Unit test +6 case pass.
5. ✅ `GET /api/v1/exams/{id}/results` join — **ĐÃ THỰC HIỆN**: thêm `class_name` vào V8 + `finalize` insert. Endpoint results giờ trả `candidateNumber/candidateName/className/examName/subject` từ snapshot `final_result`, `pseudonym` qua `PurgeClient.pseudonyms()` batch (`POST /pseudonyms/lookup`, chỉ cho submission chưa purge — `purge_status∈{PENDING}`) và `reviewStatus`: `REVIEW_REQUIRED` khi có review chưa đóng, else `FINALIZED`. Sau purge chỉ còn cột lõi (§9.4/9.5.6). Unit test `results_joinsSnapshotPseudonymAndReviewStatus` pass. Export CSV/XLSX đầy đủ cột §9.4 (hiện export chỉ 4 cột — nâng cấp hoặc tách ticket; **đề xuất tách** vì độc lập).
6. ✅ Decision flow mở rộng — **ĐÃ THỰC HIỆN**: `decide()` (`@Transactional`, nhận `Authorization`): `council_decision` insert giờ ghi `decided_by`=JWT sub + `decision_source` (`REMARK` khi review REMARK, else `COUNCIL` — cột V5 trước bỏ trống). Rule 4 đã có sẵn: `regrade_attempt_id!=null` → chỉ `SET_FINAL_SCORE` (T26). **T16 mới**: `SET_FINAL_SCORE` resolve review xong → `statusEvent` outbox `submission.status` `REVIEW_REQUIRED→COMPLETED` reasonCode `REVIEW_RESOLVED` idempotency `review-resolved:{id}`; sync fallback lỗi → **202 `{statusSync:"PENDING"}`** (quyết định đã commit, retry idempotent — đúng 05-api-contracts §council-decision). Trả `ResponseEntity` (200/202); `legacyDecision` (`/council-decision`) cũng `@Transactional` + forward auth. Overload `decide(id, body)` package-private cho test. Unit test +4 case (`enqueuesReviewResolved_t16`, `decisionSourceRemark`, `syncFailure_returns202Pending`, `dismiss_doesNotEmitReviewResolved`) pass; full suite green. **Bổ sung T23**: `DISMISS` trên review `REMARK` = bác phúc khảo (§9.5.3/AT-F18) — trước đây chỉ resolve review khiến submission kẹt `REVIEW_REQUIRED` + hold kẹt → purge chặn vĩnh viễn. Nay: `previous_status` null → 409 `INVALID_STATE`; `submissionDetail` lấy status hiện tại làm expectedStatus; `examGrading.discardRegrade` trước (lỗi → 502 `GRADING_UNAVAILABLE`, review vẫn OPEN); sau resolve → `previous_status=FINALIZED` thì `retention_hold=false, retention_hold_at=null` (D-15 giữ finalized_at/deadline); outbox `submission.status` về `previous_status` reasonCode `REMARK_DISMISSED` idem `remark-dismissed:{id}`; lỗi sync → 202 PENDING như T16. Unit test +3 case (`remarkDismiss_t23_*`, `remarkDismiss_completedPrevious_*`, `remarkDismiss_gradingDown_502*`) pass.
7. ✅ Metric `review_open_age_hours`, `retention_hold_age_days` (§3.2/§9.3) — **ĐÃ THỰC HIỆN**: `metrics/ReviewAgingMetrics` component đăng ký 2 Gauge (đánh giá lazy khi scrape, không cần scheduler): `review_open_age_hours` = tuổi giờ của review chưa đóng lâu nhất (`min(opened_at)` trên `OPEN|ACTION_AUTHORIZED`, 0 khi không có) — cảnh báo review treo; `retention_hold_age_days` = tuổi ngày của hold lâu nhất (`min(retention_hold_at)` trên `is_current AND retention_hold`, 0 khi không có) — cảnh báo phúc khảo quá hạn. Migration **V9** thêm `final_result.retention_hold_at`; remark set `=now()` cùng hold, withdraw/DISMISS-T23 clear `=null`. Unit test `ReviewAgingMetricsTest` (SimpleMeterRegistry) pass.
8. ✅ Unit + IT — **ĐÃ THỰC HIỆN**: `ReviewFlowIT` (DB `result_review_it` @5435, Flyway V1–V9, clients mock, không outbox → sync fallback) — **11 test pass**: remark COMPLETED→REVIEW_REQUIRED không hold; remark FINALIZED→`retention_hold`+`hold_at`; purged→409 `PURGED_DATA_UNAVAILABLE`; window hết→409 `REMARK_WINDOW_CLOSED`; review chưa đóng→409 `REVIEW_ALREADY_OPEN`; withdraw FINALIZED→`RESOLVED(WITHDRAWN)`+gỡ hold+deadline giữ nguyên+`REMARK_WITHDRAWN`; DISMISS-T23→gỡ hold+`REMARK_DISMISSED`; finalize v1 snapshot identity/exam + `finalizeSubmission`; re-finalize v2 supersede + **deadline giữ nguyên**; OPEN_REVIEW→409; FINALIZED idempotent cùng resultId.

**Acceptance Criteria:**
- Remark trong/ngoài cửa sổ đúng 409; hold set/gỡ đúng; withdraw/DISMISS về `previous_status`.
- REGRADE → chấm lại → SET_FINAL_SCORE → finalize → FinalResult v2, `retention_deadline` không đổi.
- `finalize` idempotent, không tạo version thừa.

---

### TICKET R05: Gateway routes + OpenAPI + phân quyền

**Mức độ ưu tiên:** Cao (chặn E2E)
**Dependencies:** R02–R04 (biết path cuối)
**Ước tính:** 3-4 giờ
**Trạng thái:** ✅ HOÀN THÀNH — 4/4 task (routes + security roles + OpenAPI contracts + internal-404 verified); kèm fix bug client path `/internal/v1/grading/exams/*`

#### Task con:
1. `application.yml` gateway — thêm route **trước** catch-all `/api/v1/submissions/**`:
   - ✅ `POST /api/v1/submissions/*/remark`, `*/finalize`, `*/reviews` → result-review-service (`RESULT_REVIEW_URL`) — route `submission-review-actions` (`Path` + `Method=POST`).
   - ✅ `POST /api/v1/submissions/*/assignments` → exam-grading-service — route `submission-assignments`.
   - ✅ `/api/v1/grading/**` → exam-grading đã có; `POST /api/v1/exams/*/assignments` đã route exam-grading (phủ `/api/v1/exams/**`).
   - Lưu ý Spring Cloud Gateway: predicate `Path` match theo thứ tự khai báo — đặt các route cụ thể trên route `submission` chung. `:api-gateway:test` green.
2. `GatewaySecurityConfig` — **ĐÃ THỰC HIỆN**:
   - ✅ `GET|POST /api/v1/grading/**` → GRADER đã có.
   - ✅ `POST /api/v1/submissions/*/reviews` → `hasAnyRole("GRADER","EXAM_OFFICE")` — rule đặt **trước** `POST /submissions/** → EXAM_OFFICE`.
   - ✅ `POST /api/v1/reviews/*/withdraw` → `hasRole("EXAM_OFFICE")` — trước rơi vào `anyExchange().authenticated()` (GRADER gọi được!).
   - ✅ `POST /api/v1/submissions/*/remark|finalize|assignments` → cover bởi `POST /api/v1/submissions/** → EXAM_OFFICE` (đúng spec: chỉ EO).
   - ✅ 🔴 **PUT conflict đã fix**: `PUT /api/v1/grading/** → GRADER` đưa lên **trước** rule EO gộp (PUT exams+submissions); `/api/v1/grading/**` chỉ có endpoint chấm điểm của grader nên an toàn.
   - Test: +5 case role-matrix trong `GatewaySecurityConfigTest` (`graderFlagReview`, `withdraw_officeOnly`, `remarkAndFinalize_officeOnly`, `submissionAssignments_officeOnly`, `gradingPut_scores_graderAllowed`) — 11/11 pass.
3. ✅ OpenAPI: `contracts/openapi/*.yaml` cập nhật mọi endpoint mới (spec §0 quy tắc).
   - ✅ Tạo mới `result-review.yaml` — toàn bộ public surface: reviews list/detail, `/decision` (§3.2 matrix), `/council-decision` legacy, `/withdraw`, `/remark`, `/finalize`, `/reviews` (GRADER_FLAG), results list + export.
   - ✅ `gateway.yaml` — thêm 10 path public tương ứng (reviews CRUD/decision/withdraw, remark/finalize/reviews/assignments, results).
   - ✅ `exam-grading.yaml` — thêm internal endpoints: `grading-snapshot`, `assignments/check`, `discard-regrade`, `exams/{id}/core`, `exams/{id}/scale` (đủ bộ client-side mới của R04).
   - 🔧 **Bug fix đi kèm**: `HttpExamGradingClient` gọi `/internal/v1/exams/{id}/core|scale` nhưng controller serve `/internal/v1/grading/exams/{id}/core|scale` → sửa path + javadoc `ExamGradingClient` (trước fix, finalize/remark sẽ 404 `SNAPSHOT_UNAVAILABLE`/`EXAM_SCALE_UNAVAILABLE` trên production).
   - Validate: parse YAML OK; `:exam-grading-service:test :result-review-service:test :api-gateway:test` green.
4. ✅ `/internal/**` vẫn 404 qua gateway — `InternalPathNotFoundFilter` (WebFilter `HIGHEST_PRECEDENCE`, chạy trước security+routing) trả 404 cho mọi path `/internal/*`; route table chỉ expose `/api/v1/**`, `/storage/**`, `/.well-known/jwks.json` nên không route nào nuốt internal path. Test bổ sung: `internalPrefixVariantsReturnNotFound` + `publicPathPassesThrough` — `:api-gateway:test` green.

**Acceptance Criteria:** GRADER gọi được scores/confirm/flag; COUNCIL chỉ decision; EO remark/withdraw/finalize/assignments; sai role → 403. → ✅ ĐẠT (role matrix test 11 case trong `GatewaySecurityConfigTest`; route coverage theo application.yml; internal 404 verified).

---

### TICKET R06: Reconcile + metrics + dọn dẹp

**Mức độ ưu tiên:** Trung bình
**Dependencies:** R02, R03, R04
**Ước tính:** 3-4 giờ
**Trạng thái:** ✅ HOÀN THÀNH — 4/4 task (reconcile job + aging metrics exposed + orphan-verified + ASSUMPTIONS.md cập nhật Q-R1..Q-R5 + config keys mới)

#### Task con:
1. ✅ Result `reconcile-grading` job 15 phút (§12) — **đã implement đầy đủ**:
   - `GET /internal/v1/submissions?status=&updatedBefore=&cursor=&limit=` trong `InternalSubmissionController.list` — keyset pagination `(updated_at, submission_id)`, `nextCursor` base64 opaque, limit clamp ≤500, caller allowlist `READ_CALLERS` (gồm result-review-service); unit test `list_filtersAndPaginatesWithCursor`/`list_lastPage_returnsEmptyCursor`/`list_disallowedCaller_throws403`.
   - `PurgeClient.listSubmissions` (HMAC signed) → `ReconcileGradingJob` cron `RECONCILE_GRADING_CRON` mặc định `0 */15 * * * *`, stale `app.reconcile.stale-minutes` mặc định 15, page-size 100; mỗi item gọi `InternalReviewController.attemptConfirmed(id, {}, null)` (idempotent — guard review chưa đóng trả `SKIPPED_OPEN_REVIEW`); kết quả `COMPLETED|REVIEW_REQUIRED|T26` → counter `reconcile_fixed_total`; lỗi từng item chỉ warn, lỗi feed chỉ log — không throw. `@EnableScheduling` đã bật.
   - Test `ReconcileGradingJobTest` 5 case (paging+metric, REVIEW_REQUIRED/T26, item failure, feed failure, empty) — green cùng `InternalSubmissionControllerTest`.
2. ✅ Review aging metrics + alert hooks (`review_open_age_hours`, `retention_hold_age_days`) — **ĐÃ HOÀN THIỆN**:
   - `metrics/ReviewAgingMetrics` (từ R04 task 7): 2 Gauge lazy-eval — `review_open_age_hours` = tuổi giờ review chưa đóng lâu nhất (`OPEN|ACTION_AUTHORIZED`), `retention_hold_age_days` = tuổi ngày hold lâu nhất (`is_current AND retention_hold`); 0 khi không có — javadoc ghi rõ ngữ nghĩa alert (review treo chờ hội đồng/EO, phúc khảo quá hạn).
   - **Bổ sung task này**: `application.yml` result-review `management.endpoints.web.exposure.include` thêm `metrics` → `/actuator/metrics/{name}` scrape được (trước chỉ `health,info` nên gauge đăng ký nhưng không lộ ra ngoài). `/actuator/**` không qua gateway nên chỉ internal scrape — an toàn. Đồng thời expose luôn `outbox_dead_total` (counter từ `JdbcOutboxRelay`).
   - Test `ReviewAgingMetricsTest` 2 case (giá trị + default-0) — `:result-review-service:test` full suite green.
3. ✅ Review orphan sau purge — **đã verify không có đường orphan**:
   - `RetentionScheduler.deleteOwnReviewData` xóa theo `submission_id`: `council_decision` → `review_note` → `review` → `audit_log` (con trước, cha sau), chạy **trước** `markPurged`; lỗi giữa chừng → `markPurgeFailed` → sweep sau retry (delete idempotent).
   - Race remark-vs-purge đã đóng 2 lớp: remark `@Transactional` set `retention_hold=true` bằng conditional UPDATE `purge_status='PENDING' AND retention_hold=false` (row lock serialize với `claimForPurge` — ai commit trước thắng, bên thua nhận 409); review insert sau hold trong cùng tx → insert fail thì hold rollback.
   - `markPurged` set `submission_id=NULL` chỉ sau khi mọi delete xong; review của submission chưa finalize (GRADER_FLAG/SCORE_DIFFERENCE) không bao giờ vào diện purge.
   - Không có FK cross-service (by design, khác DB); `audit_log` trong result-review không có writer nào → delete là defensive, không bỏ sót row.
4. ✅ Docs: `ASSUMPTIONS.md` đã thêm bảng Q-R1..Q-R5 (default thực tế đã áp dụng, kể cả sai lệch so với đề xuất — Q-R1 giữ 202 làm fallback outbox) + config keys mới (`RETENTION_CRON`, `RECONCILE_GRADING_CRON`, `app.reconcile.*`).

---

## Thứ tự thực hiện khuyến nghị

R01 (schema) ✅ ──→ R00 (grading lifecycle — còn phần regrade/§9.1) ──→ R02 (review creation + §9.1)
                                                                  ├─→ R03 (outbox) ──→ R04 (remark/finalize)
R05 (gateway — PUT /grading/** conflict là bug chặn GRADER, nên làm sớm) ──→ R06 (reconcile/metrics)


## Câu hỏi cần chủ dự án xác nhận (đưa vào ASSUMPTIONS.md)

| # | Vấn đề | Đề xuất mặc định |
|---|---|---|
| Q-R1 | `POST /api/v1/submissions/{id}/reviews` public cho GRADER — gateway route về result-review; spec 05 ghi "Review được ghi trước, sau đó yêu cầu Submission chuyển status" → 202 `statusSync:PENDING` có còn cần nếu đã có outbox? | Bỏ 202, outbox đảm bảo; giữ response 201 `{reviewId,status:"OPEN"}` |
| Q-R2 | `review.opened_by` vs `created_by` — spec §5 có `opened_by varchar(100)` (04) và `created_by uuid` (10); code đang có `created_by uuid` | Dùng `created_by` cho mọi actor (worker=system UUID, GRADER=graderId, EO=JWT sub); không thêm `opened_by` |
| Q-R3 | Outbox §12 làm đầy đủ cho cả submission→identity release-binding (hiện đang sync best-effort)? | Chỉ làm cho các luồng spec liệt kê trong bảng §12; release-binding giữ nguyên cơ chế hiện tại + reconciler đã có |
| Q-R4 | `POST /reviews/{id}/notes` public có trong spec không? | Không — chỉ gộp note qua grader-flag; nếu cần thêm sau |
| Q-R5 | Export §9.4 đầy đủ (XLSX, mọi cột GK) nằm trong scope plan này? | Tách ticket riêng — độc lập với remark |

## Notes

- Mọi logic thời gian dùng `Clock` inject; không service nào query DB service khác; không PII/phách/điểm câu trong log.
- ~~`review.version` check trong `decide()`~~ → đã giải quyết ở R04 task 6: `decide()` `@Transactional`, status transition qua outbox `expectedStatus=REVIEW_REQUIRED` + `UPDATE review ... WHERE status='OPEN'` trả 0 → 409.
- ~~COUNCIL `decision` chưa check `finalScore ≤ Exam.scale`~~ → đã giải quyết ở R04: `GET /internal/v1/grading/exams/{id}/scale` (thêm R00) + check `SCORE_OUT_OF_RANGE`; endpoint path đúng `/internal/v1/grading/exams/...` (fix bug client ở R05 task 3).
- `GRADER` hiện không đọc được `/api/v1/submissions/**` (gateway EO-only) — đúng spec E-06; grader dùng `/api/v1/grading/**`.
