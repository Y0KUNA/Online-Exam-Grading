-- V12 is immutable after deployment. Move the rubric relationship into a new
-- migration and preserve every variant imported by the first V12 revision.
ALTER TABLE rubric ADD COLUMN variant_id uuid REFERENCES exam_variant(variant_id);
ALTER TABLE exam_variant ADD COLUMN rubric_id uuid REFERENCES rubric(rubric_id);

-- Earlier V12 imports stored the PDF metadata on exam_variant. Materialize a
-- normal rubric row for each of them, then link both directions.
INSERT INTO rubric (rubric_id, exam_id, variant_id, content, status, version,
                    file_name, file_size_bytes, content_type, object_key)
SELECT gen_random_uuid(), v.exam_id, v.variant_id,
       '{"type":"EXAM_VARIANT"}'::jsonb,
       CASE WHEN v.superseded_at IS NULL THEN 'ACTIVE' ELSE 'SUPERSEDED' END,
       v.version, v.rubric_file_name, 0, 'application/pdf', v.rubric_object_key
FROM exam_variant v
WHERE v.rubric_id IS NULL;

UPDATE exam_variant v
SET rubric_id = r.rubric_id
FROM rubric r
WHERE r.variant_id = v.variant_id AND v.rubric_id IS NULL;

ALTER TABLE exam_variant ALTER COLUMN rubric_id SET NOT NULL;
CREATE UNIQUE INDEX uq_rubric_active_variant ON rubric(variant_id) WHERE status='ACTIVE';

-- Existing imports predate the automatic scale update in the importer.
-- Align only exams whose current variants agree on one total; inconsistent
-- imports remain DRAFT and are rejected by the activation guard for repair.
UPDATE exam e
SET scale = totals.total_score, updated_at = now()
FROM (
    SELECT exam_id, min(total_score) AS total_score
    FROM exam_variant
    WHERE superseded_at IS NULL
    GROUP BY exam_id
    HAVING count(*) > 0 AND min(total_score) = max(total_score)
) totals
WHERE e.exam_id = totals.exam_id;
