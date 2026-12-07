--liquibase formatted sql

--changeset vera:0600-notification-watchlists
ALTER TABLE notification_tokens ALTER COLUMN hook_id DROP NOT NULL;
ALTER TABLE notification_tokens ADD COLUMN watchlist_id uuid REFERENCES watchlists(id) ON DELETE CASCADE;
ALTER TABLE notification_tokens ADD CONSTRAINT notification_tokens_one_focus
  CHECK (hook_id IS NULL OR watchlist_id IS NULL);
--rollback ALTER TABLE notification_tokens DROP CONSTRAINT notification_tokens_one_focus; ALTER TABLE notification_tokens DROP COLUMN watchlist_id; ALTER TABLE notification_tokens ALTER COLUMN hook_id SET NOT NULL;
