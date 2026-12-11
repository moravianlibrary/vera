--liquibase formatted sql

--changeset vera:0007-catalog-mirror-source-indexes
CREATE INDEX IF NOT EXISTS catalog_mirror_with_source
  ON catalog_mirror (instance_id, catalog_id) WHERE source IS NOT NULL;
CREATE INDEX IF NOT EXISTS catalog_mirror_without_source
  ON catalog_mirror (instance_id) WHERE source IS NULL;

--rollback DROP INDEX IF EXISTS catalog_mirror_without_source;
--rollback DROP INDEX IF EXISTS catalog_mirror_with_source;
