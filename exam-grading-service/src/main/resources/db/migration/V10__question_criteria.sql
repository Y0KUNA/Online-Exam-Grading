-- G6/FR-002: per-question grading criteria (spec 04 Criterion + QuestionScore.criterion_scores).
CREATE TABLE criterion (
    criterion_id uuid PRIMARY KEY,
    question_id uuid NOT NULL REFERENCES exam_question(question_id) ON DELETE CASCADE,
    label varchar(255) NOT NULL,
    description text,
    max_score numeric(7,2) NOT NULL CHECK (max_score > 0),
    order_no smallint NOT NULL,
    UNIQUE(question_id, order_no)
);
CREATE INDEX ix_criterion_question ON criterion(question_id);

-- Optional per-criterion score breakdown stored as a JSON snapshot on the
-- question score row; the breakdown must still sum to question_score.score.
ALTER TABLE question_score ADD COLUMN criterion_scores jsonb;
