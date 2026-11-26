--liquibase formatted sql
-- Proposal batches (PROP-batch).

--changeset vera:0013-batches
CREATE TABLE batches (
  id uuid DEFAULT uuidv7() PRIMARY KEY,
  name text NOT NULL,
  submitted_by uuid NOT NULL REFERENCES users (id) DEFERRABLE INITIALLY DEFERRED,
  submitted_at timestamptz NOT NULL,
  source_instance_id uuid,
  source_name text
);
--rollback DROP TABLE batches;
