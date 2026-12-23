-- V12 stored PDF metadata on exam_variant. Since V13 the canonical storage
-- is rubric (exam_variant.rubric_id), so new imports intentionally leave the
-- legacy columns empty while historical rows retain their values.
ALTER TABLE exam_variant ALTER COLUMN rubric_file_name DROP NOT NULL;
ALTER TABLE exam_variant ALTER COLUMN rubric_object_key DROP NOT NULL;
