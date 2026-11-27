--liquibase formatted sql

--changeset vera:0590-documents-unique
-- One document per catalog record and unit: two proposals of a new record at once must meet on it.
CREATE UNIQUE INDEX documents_catalog_unit_key ON documents (catalog_id, unit_value) NULLS NOT DISTINCT;
--rollback DROP INDEX documents_catalog_unit_key;
