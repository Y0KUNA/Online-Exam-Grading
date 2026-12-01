-- R04 task 3 / spec 04 data model + §9.2: FinalResult is the long-lived
-- result snapshot. It must carry the identity + exam-core fields captured at
-- finalize time so export/results still work after the detail purge deletes
-- candidate rows, bindings and pseudonyms (§9.4/FR-025). No pseudonym or
-- per-question scores are stored here.
ALTER TABLE final_result
    ADD COLUMN IF NOT EXISTS candidate_id uuid,
    ADD COLUMN IF NOT EXISTS candidate_number varchar(50),
    ADD COLUMN IF NOT EXISTS candidate_name varchar(255),
    ADD COLUMN IF NOT EXISTS class_name varchar(120),
    ADD COLUMN IF NOT EXISTS exam_name varchar(255),
    ADD COLUMN IF NOT EXISTS subject varchar(255);
