# Multi-exam-variant import

`POST /api/v1/exams/{examId}/variants/import/preview` and `POST /api/v1/exams/{examId}/variants/import` accept multipart parts `structure` (`structure.xlsx`) and zero or more `pdfs`.

The workbook must contain exactly one sheet and the ordered headers `exam_variant, question, child_question, score`. Every code needs exactly one `<code>.pdf`; PDFs are checked by signature. Extra PDFs whose code is absent from Excel are ignored. A child row does not require a parent row; the importer creates that parent with the sum of its children. Preview has `{valid, errors, variants}` and has no side effects. Import rejects the entire request on any error.

Data model: `exam_variant` is versioned and immutable; `exam_variant_question` is its tree; and `exam_variant.rubric_id` points to the one rubric PDF for that variant. `rubric.variant_id` is the reverse association. Parent scores are computed from children, never added twice. `grading_assignment.variant_id` snapshots the current variant at assignment time, so later imports supersede only future assignments and cannot change an in-progress, graded, result, or review snapshot.

The legacy single-question-tree/rubric APIs remain unchanged for existing exams. A submission without `exam_variant` follows that legacy path; a submission with a code is rejected at assignment time when no current imported variant exists for that code.

All current variants of one exam must have the same total score. Import sets the exam scale to that total; activation validates current variant totals rather than the legacy shared question tree.
