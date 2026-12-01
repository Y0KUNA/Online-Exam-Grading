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
