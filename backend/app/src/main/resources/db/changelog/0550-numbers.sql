--liquibase formatted sql
-- Entity numbers remain readable and are never reused.

--changeset vera:0550-numbers
CREATE SEQUENCE batch_numbers;
CREATE SEQUENCE run_numbers;
CREATE SEQUENCE request_numbers;

ALTER TABLE digitization_lists ADD COLUMN number text NOT NULL UNIQUE;
ALTER TABLE batches ADD COLUMN number bigint NOT NULL UNIQUE DEFAULT nextval('batch_numbers');
ALTER TABLE runs ADD COLUMN number bigint NOT NULL UNIQUE DEFAULT nextval('run_numbers');
ALTER TABLE requests ADD COLUMN number bigint NOT NULL UNIQUE DEFAULT nextval('request_numbers');

CREATE TABLE list_numbers (
  year integer PRIMARY KEY,
  last integer NOT NULL
);
--rollback DROP TABLE list_numbers; ALTER TABLE requests DROP COLUMN number; ALTER TABLE runs DROP COLUMN number; ALTER TABLE batches DROP COLUMN number; ALTER TABLE digitization_lists DROP COLUMN number; DROP SEQUENCE request_numbers; DROP SEQUENCE run_numbers; DROP SEQUENCE batch_numbers;
