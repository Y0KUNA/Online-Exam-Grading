ALTER TABLE review
    ADD COLUMN authorized_action varchar(32),
    ADD COLUMN previous_status varchar(32),
    ADD COLUMN regrade_attempt_id uuid,
    ADD COLUMN created_by uuid;
