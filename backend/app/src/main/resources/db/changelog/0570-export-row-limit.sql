--liquibase formatted sql
-- ACCESS-role; ACT-role-save; ACT-export.

--changeset vera:0570-export-row-limit
ALTER TABLE roles ADD COLUMN export_row_limit integer CHECK (export_row_limit IS NULL OR export_row_limit >= 0);
UPDATE roles SET export_row_limit = CASE
  WHEN id = 'admin' THEN NULL
  WHEN id = 'dig-curator' THEN 5000
  ELSE 1000
END;

--rollback ALTER TABLE roles DROP COLUMN export_row_limit;
