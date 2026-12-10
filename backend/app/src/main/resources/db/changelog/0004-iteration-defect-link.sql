--liquibase formatted sql

--changeset vera:0004-iteration-defect-link
ALTER TABLE iteration_defects ADD COLUMN link text;

--rollback ALTER TABLE iteration_defects DROP COLUMN link;
