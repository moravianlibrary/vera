--liquibase formatted sql
-- ENT-run; PLG-run-files.

--changeset vera:0560-run-files
CREATE TABLE run_files (
  id uuid DEFAULT uuidv7() PRIMARY KEY,
  run_id uuid NOT NULL REFERENCES runs (id) ON DELETE CASCADE DEFERRABLE INITIALLY DEFERRED,
  name text NOT NULL,
  size bigint NOT NULL CHECK (size >= 0),
  type text NOT NULL,
  content bytea NOT NULL
);
CREATE INDEX run_files_run_id_idx ON run_files (run_id);

--rollback DROP TABLE run_files;
