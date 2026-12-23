-- A variant is immutable once it has been used by an assignment.  A later
-- import creates a new version instead of changing the grading snapshot.
CREATE TABLE exam_variant (
    variant_id uuid PRIMARY KEY,
    exam_id uuid NOT NULL REFERENCES exam(exam_id) ON DELETE CASCADE,
    variant_code varchar(80) NOT NULL,
    version integer NOT NULL,
    total_score numeric(10,2) NOT NULL,
    rubric_file_name varchar(255) NOT NULL,
    rubric_object_key varchar(700) NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    superseded_at timestamptz,
    UNIQUE (exam_id, variant_code, version)
);
CREATE UNIQUE INDEX uq_exam_variant_current
    ON exam_variant(exam_id, variant_code) WHERE superseded_at IS NULL;

CREATE TABLE exam_variant_question (
    variant_question_id uuid PRIMARY KEY,
    variant_id uuid NOT NULL REFERENCES exam_variant(variant_id) ON DELETE CASCADE,
    parent_question_id uuid REFERENCES exam_variant_question(variant_question_id) ON DELETE CASCADE,
    question_no integer NOT NULL,
    child_question varchar(40),
    item_code varchar(80) NOT NULL,
    max_score numeric(10,2) NOT NULL,
    order_no integer NOT NULL,
    UNIQUE (variant_id, item_code)
);
CREATE INDEX ix_exam_variant_question_parent ON exam_variant_question(parent_question_id);

ALTER TABLE grading_assignment ADD COLUMN variant_id uuid REFERENCES exam_variant(variant_id);
CREATE INDEX ix_grading_assignment_variant ON grading_assignment(variant_id);

