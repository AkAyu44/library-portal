-- Lab 9, task E: a NEW migration added after V1..V4 were applied. The applied scripts stay as they
-- are (Flyway keeps their checksums); every change of the schema is the next version.
CREATE INDEX idx_accounts_owner_name ON accounts (owner_name);
