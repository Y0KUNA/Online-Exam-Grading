ALTER TABLE grading_assignment
    ADD COLUMN review_id uuid,
    ADD COLUMN is_regrade boolean NOT NULL DEFAULT false;

ALTER TABLE grading_attempt
    ADD COLUMN is_regrade boolean NOT NULL DEFAULT false;

ALTER TABLE grading_assignment DROP CONSTRAINT grading_assignment_submission_id_grader_id_key;
CREATE UNIQUE INDEX uq_grading_assignment_regular_grader
    ON grading_assignment(submission_id, grader_id) WHERE NOT is_regrade;
CREATE UNIQUE INDEX uq_grading_assignment_review_grader
    ON grading_assignment(review_id, grader_id) WHERE is_regrade;
