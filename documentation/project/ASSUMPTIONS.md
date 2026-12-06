# Implementation assumptions

Defaults below are copied from §1.2 of `exam-grading-spec/10-implementation-spec.md` and are configuration-backed so they can be changed without altering domain code.

| Key | Default | Rationale |
|---|---:|---|
| `REMARK_ALLOW_AFTER_FINALIZED` | `true` | D-12 permits a remark while retained detail exists. |
| `REMARK_WINDOW_DAYS` | `0` | `0` means until the original retention deadline. |
| `AUTH_LOCAL_ENABLED` | `true` | Identity issues local JWTs for the MVP. |
| `JWT_TTL_MINUTES` | `15` | No refresh token in MVP. |
| `UPLOAD_TTL_MINUTES` | `10` | Default upload-policy validity. |
| `MAX_PDF_BYTES` | `52428800` | 50 MiB maximum PDF size. |
| `RETENTION_CRON` | `0 0 2 * * *` | §9.3 daily purge sweep (result-review). |
| `RECONCILE_GRADING_CRON` | `0 */15 * * * *` | §12 safety-net sweep for submissions stuck in GRADING. |
| `app.reconcile.stale-minutes` | `15` | GRADING submissions untouched this long are re-evaluated. |
| `app.reconcile.page-size` | `100` | Page size of the internal submission list feed (server clamps ≤500). |

Review/appeal flow decisions made during REVIEW_APPEAL_PLAN implementation (spec §1.2 rule — defaults applied, listed for owner confirmation):

| # | Question | Applied default |
|---|---|---|
| Q-R1 | Keep `202 {statusSync:"PENDING"}` on `POST /submissions/{id}/reviews` now that outbox exists? | **Kept as fallback only**: outbox is primary; `202` is returned solely when the outbox/status sync cannot complete, and replay is idempotent. Happy path stays `201 {reviewId,status:"OPEN"}`. |
| Q-R2 | `review.opened_by` vs `created_by`? | `created_by uuid` for every actor (system UUID for worker, `graderId`, JWT `sub` for EO). No `opened_by` column. |
| Q-R3 | Outbox §12 for submission→identity release-binding too? | No — outbox only covers the flows listed in the §12 table; release-binding stays sync best-effort plus the existing reconciler. |
| Q-R4 | Public `POST /reviews/{id}/notes`? | Not implemented — notes merge via the grader-flag path only; add later if the frontend needs it. |
| Q-R5 | Full §9.4 export (XLSX, all GK columns) in scope? | ~~Deferred~~ **Done** — RESULTS_EXPORT_PLAN E00–E04 (export service + CSV/XLSX + guard + IT). |

Export §9.4 defaults applied (RESULTS_EXPORT_PLAN, owner-approved):

| # | Question | Applied default |
|---|---|---|
| Q-X1 | "GKi" columns = grader i or exam part i? | **Owner-confirmed**: giám khảo thứ i (GK1..GKn labels). |
| Q-X2 | Include `is_regrade` (CL) attempts in export? | No — only original GK CONFIRMED attempts; council score is already `final_score`. |
| Q-X3 | `purge_status=FAILED` keeps detail columns? | Yes — data still present; only IN_PROGRESS/PURGED blanks detail columns. |
| Q-X4 | Exam with non-FINALIZED submissions can export? | No — 409 `RESULTS_NOT_FINALIZED` + `unfinalizedCount` (Q-10). |

Other defaults to preserve while implementing: `needsReview` does not itself create a Review; non-cross-grading bulk assignment is round-robin; uploads and bulk assignments require an ACTIVE exam; templates with submissions are versioned rather than modified; export is blocked until every submission is finalized; a scan replacement with confirmed attempts returns `ATTEMPTS_EXIST`.

Exam lifecycle (BE_GAP_PLAN G2, spec §3.2 + Q-08) — implemented:

- `PATCH /api/v1/exams/{id}` merges editable fields, only while `DRAFT` (else 409 `EXAM_NOT_DRAFT`).
- `POST /api/v1/exams/{id}/activate`: `DRAFT → ACTIVE`, requires `templateId`, an ACTIVE rubric, and top-level `max_score` sum = `scale` (422 `EXAM_TEMPLATE_REQUIRED` / `EXAM_NO_ACTIVE_RUBRIC` / `SCORE_SCALE_MISMATCH`).
- `POST /api/v1/exams/{id}/close`: `ACTIVE → CLOSED`, terminal.
- Rubric re-activation supersedes the previous ACTIVE rubric (`SUPERSEDED`); rubric `UPLOADING`/`DRAFT` rows are untouched.
- Q-08 enforced: `POST /api/v1/exams/{id}/submissions` init calls `GET /internal/v1/grading/exams/{id}/status` (HMAC, submission-service only) → non-ACTIVE = 409 `EXAM_NOT_ACTIVE`, unknown exam = 404, grading unreachable = 503 `EXAM_STATUS_UNAVAILABLE`; bulk assign checks `exam.status='ACTIVE'` in the same transaction (409 `EXAM_NOT_ACTIVE`).

Question criteria + rubric scale check (BE_GAP_PLAN G6, FR-002/BR-001) — implemented:

- `criterion` table (V10): optional per-question breakdown; `criteria` accepted only on **leaf** nodes of the question tree (`PUT …/questions/tree`, `POST …/questions`); sum of `criterion.maxScore` must equal the question `maxScore` → 422 `CRITERIA_SUM_MISMATCH`.
- `GET …/questions` and grading `attemptContext` expose `criteria[]` per node.
- `PUT …/scores` and `PUT …/scores/{questionId}` accept `criterionScores:[{criterionId,score}]`: every id must belong to the question, each score ≤ criterion max, and the breakdown must sum to the question score → 422 `CRITERIA_SUM_MISMATCH`; the JSON snapshot persists in `question_score.criterion_scores` (cleared on re-save without breakdown).
- `activateRubric` validates MANUAL rubric `items[].criteria[].maxScore` sums against the leaf question at `order_no = questionOrder` → 422 `SCORE_SCALE_MISMATCH`; `DOCX_TABLE`/unparseable content is skipped. `questionOrder`↔`order_no` mapping assumes flat numbering — tree exams should keep leaf `order_no` aligned with rubric question order.

DOCX rubric import (BE_GAP_PLAN G1, FR-004) — implemented:

- `POST /api/v1/exams/{id}/rubrics/import-docx` parses the **first** table of the DOCX into `rubric.content_json` `{type:"DOCX_TABLE", rows:[{cells:[{text,rowspan,colspan}]}]}`; additional body tables are ignored.
- `gridSpan`→`colspan`, `vMerge` restart/continue→`rowspan` (merged cells collapse into the top-left cell, HTML-style). Nested tables, orphan `vMerge` continues, spans exceeding the grid, or a DOCX without any table → 422 `UNSUPPORTED_DOCX_TABLE`; non-DOCX/empty → 415 `UNSUPPORTED_MEDIA_TYPE` / 422 `EMPTY_FILE`.
- `scoreSuggestions` are regex heuristics (`Câu N`/`C N`/`Bài N` + `X điểm|đ|pts`) — prefill only, never auto-activate (spec §6.4).
- Multipart limit raised to 20MB (`spring.servlet.multipart`) — default 1MB was too small for real rubric files.

Exam grader registry (BE_GAP_PLAN G3) — implemented:

- `GET/POST/DELETE /api/v1/exams/{id}/graders` (EXAM_OFFICE only, every method). POST `{userId}` validates via Identity `users/lookup`: user must exist, `is_active=true`, `role=GRADER` → else 422 `GRADER_NOT_REGISTERED`; insert is idempotent (`ON CONFLICT DO NOTHING`). GET merges registry with Identity profiles `{userId,username,fullName}` — degrades to bare `userId` when Identity is unreachable. DELETE returns 404 `GRADER_NOT_REGISTERED` when absent.
- `exam_grader` gained `added_by`/`added_at` audit columns (V11, spec §336); `added_by` comes from the optional `X-User-Id` header.
- `bulkAssign` enforces the registry **only when it is non-empty** (Q-B1): an exam with registered graders rejects unregistered `graderIds` with 422 `GRADER_NOT_REGISTERED`; an empty registry keeps the legacy any-GRADER pool so existing flows don't break.

Single-candidate CRUD (BE_GAP_PLAN G4, FR-005) — implemented in identity-service:

- `POST /api/v1/exams/{id}/candidates` accepts `{candidateNumber,fullName,className?}` → 201 candidate projection; duplicate number → 409 `DUPLICATE_CANDIDATE_NUMBER`.
- `PATCH …/candidates/{cid}` merges the same fields; unknown/foreign candidate → 404 `CANDIDATE_NOT_FOUND`.
- `DELETE …/candidates/{cid}` is blocked by **any** `submission_binding` row (ACTIVE or RELEASED — a released binding still evidences a submission) → 409 `CANDIDATE_HAS_SUBMISSION`; this also satisfies the FK `ON DELETE RESTRICT`.

Internal endpoint naming (BE_GAP_PLAN G7) — spec-05 vs spec-10 divergence resolved with aliases:

- Canonical stays spec-10 §4.2 (`POST /internal/v1/pseudonyms/lookup`, `POST /internal/v1/submissions/{id}/attempts-confirmed`); spec-05 v1.2 names are kept as **aliases**, not replacements:
  - `GET /internal/v1/pseudonyms?submissionIds=<uuid,uuid,...>` → same handler/response as POST lookup (HMAC headers identical).
  - `POST /internal/v1/submissions/{id}/attempt-confirmed` (singular) → same idempotent handler as `attempts-confirmed`.
- Outbox event type `result.attempts-confirmed` and the stored `operation='attempts-confirmed'` idempotency label are unchanged — they are internal labels, not URL paths.
