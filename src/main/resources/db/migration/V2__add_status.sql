-- Lab 9, section 5: the second migration changes the schema that V1 created; V1 itself is never edited.
ALTER TABLE accounts
    ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE';
