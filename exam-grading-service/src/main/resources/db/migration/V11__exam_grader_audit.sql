-- G3/spec §336: audit columns on the per-exam grader registry.
ALTER TABLE exam_grader
    ADD COLUMN added_by uuid,
    ADD COLUMN added_at timestamptz NOT NULL DEFAULT now();
