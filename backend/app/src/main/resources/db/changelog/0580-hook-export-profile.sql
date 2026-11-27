--liquibase formatted sql

--changeset vera:0580-hook-export-profile
ALTER TABLE hooks ADD COLUMN export_profile_id uuid REFERENCES plugin_instances(id);

--rollback ALTER TABLE hooks DROP COLUMN export_profile_id;
