--liquibase formatted sql
-- Descriptions are stored in the languages the library uses.

--changeset vera:0610-descriptions-in-each-language
ALTER TABLE roles ADD COLUMN descriptions jsonb;
UPDATE roles SET descriptions = CASE WHEN description <> '' THEN jsonb_build_object('en', description) ELSE '{}'::jsonb END;
ALTER TABLE roles ALTER COLUMN descriptions SET NOT NULL;
ALTER TABLE roles DROP COLUMN description;

ALTER TABLE request_custodies ADD COLUMN descriptions jsonb;
UPDATE request_custodies SET descriptions = CASE WHEN description <> '' THEN jsonb_build_object('en', description) ELSE '{}'::jsonb END;
ALTER TABLE request_custodies ALTER COLUMN descriptions SET NOT NULL;
ALTER TABLE request_custodies DROP COLUMN description;
--rollback ALTER TABLE request_custodies ADD COLUMN description text NOT NULL DEFAULT ''; UPDATE request_custodies SET description = COALESCE(descriptions->>'en', ''); ALTER TABLE request_custodies DROP COLUMN descriptions; ALTER TABLE roles ADD COLUMN description text NOT NULL DEFAULT ''; UPDATE roles SET description = COALESCE(descriptions->>'en', ''); ALTER TABLE roles DROP COLUMN descriptions;
