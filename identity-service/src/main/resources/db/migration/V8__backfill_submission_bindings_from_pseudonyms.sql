-- Existing submissions created before submission_binding was introduced still
-- have an identity link in pseudonym. Restore the active office projection so
-- those submissions can be matched to roster rows after candidate_id was
-- removed from the Submission database.
INSERT INTO submission_binding (
    binding_id, exam_id, submission_id, candidate_id, status, created_at
)
SELECT
    gen_random_uuid(), p.exam_id, p.submission_id, p.candidate_id, 'ACTIVE', p.created_at
FROM pseudonym p
JOIN candidate c
    ON c.candidate_id = p.candidate_id
   AND c.exam_id = p.exam_id
LEFT JOIN submission_binding b
    ON b.submission_id = p.submission_id
WHERE b.submission_id IS NULL
ON CONFLICT DO NOTHING;
