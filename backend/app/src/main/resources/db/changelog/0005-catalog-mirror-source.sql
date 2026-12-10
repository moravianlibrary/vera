--liquibase formatted sql

--changeset vera:0005-catalog-mirror-source
ALTER TABLE catalog_mirror ADD COLUMN source text;
ALTER TABLE catalog_mirror ADD COLUMN source_format text;
ALTER TABLE catalog_mirror ALTER COLUMN source SET COMPRESSION lz4;

--rollback ALTER TABLE catalog_mirror DROP COLUMN source_format;
--rollback ALTER TABLE catalog_mirror ALTER COLUMN source SET COMPRESSION default;
--rollback ALTER TABLE catalog_mirror DROP COLUMN source;
