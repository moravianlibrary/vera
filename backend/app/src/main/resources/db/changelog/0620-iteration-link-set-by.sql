--liquibase formatted sql
-- A link a plugin adds records its instance, not a person; undoing this fails once such links exist.

--changeset vera:0620-iteration-link-set-by
ALTER TABLE iteration_links ALTER COLUMN set_by DROP NOT NULL;
--rollback ALTER TABLE iteration_links ALTER COLUMN set_by SET NOT NULL;
