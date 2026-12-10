--liquibase formatted sql

--changeset vera:0003-run-mirror-counts
ALTER TABLE runs
  ADD COLUMN mirror_stored integer CHECK (mirror_stored >= 0),
  ADD COLUMN mirror_dropped integer CHECK (mirror_dropped >= 0);

--rollback ALTER TABLE runs DROP COLUMN mirror_dropped, DROP COLUMN mirror_stored;
