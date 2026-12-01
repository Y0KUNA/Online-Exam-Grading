
-- grading_assignment.review_id liên kết assignment chấm lại với Review đã được
-- Hội đồng AUTHORIZE(REGRADE). KHÔNG FK — review nằm ở result-review DB khác.
-- UNIQUE(submission_id, grader_id) cũ chặn luôn regrade cùng cặp bài+giám khảo
-- → đổi thành partial unique: assignment thường vẫn unique, assignment regrade
-- unique theo (review_id, grader_id).
ALTER TABLE grading_assignment
    ADD COLUMN IF NOT EXISTS review_id uuid;

ALTER TABLE grading_assignment
    DROP CONSTRAINT IF EXISTS grading_assignment_submission_id_grader_id_key;

CREATE UNIQUE INDEX IF NOT EXISTS uq_assignment_submission_grader
    ON grading_assignment(submission_id, grader_id) WHERE review_id IS NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uq_assignment_review_grader
    ON grading_assignment(review_id, grader_id) WHERE review_id IS NOT NULL;
CREATE INDEX IF NOT EXISTS ix_assignment_review
    ON grading_assignment(review_id) WHERE review_id IS NOT NULL;

-- grading_attempt: attempt_no tăng dần trong cùng assignment (lượt regrade là
-- attempt mới), is_regrade đánh dấu lượt chấm lại (không tính vào §9.1),
-- rubric_id ghim rubric ACTIVE tại thời điểm bắt đầu lượt chấm (D-07).
ALTER TABLE grading_attempt
    ADD COLUMN IF NOT EXISTS attempt_no integer NOT NULL DEFAULT 1,
    ADD COLUMN IF NOT EXISTS is_regrade boolean NOT NULL DEFAULT false,
    ADD COLUMN IF NOT EXISTS rubric_id uuid REFERENCES rubric(rubric_id);
