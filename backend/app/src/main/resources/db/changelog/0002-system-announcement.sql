--liquibase formatted sql

--changeset vera:0002-system-announcement
CREATE TABLE system_announcement (
  id integer NOT NULL CHECK (id = 1),
  texts jsonb NOT NULL,
  severity text NOT NULL CHECK (severity IN ('info', 'warning', 'outage')),
  show_until timestamp with time zone,
  set_by uuid NOT NULL REFERENCES users (id) DEFERRABLE INITIALLY DEFERRED,
  set_at timestamp with time zone NOT NULL,
  CONSTRAINT system_announcement_texts_check CHECK (texts <> '{}'::jsonb),
  CONSTRAINT system_announcement_pkey PRIMARY KEY (id)
);

--rollback DROP TABLE system_announcement;
