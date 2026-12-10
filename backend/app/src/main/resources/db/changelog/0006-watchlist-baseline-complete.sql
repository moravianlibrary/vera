--liquibase formatted sql

--changeset vera:0006-watchlist-baseline-complete
ALTER TABLE watchlist_baselines
  ADD COLUMN IF NOT EXISTS baseline_complete boolean DEFAULT false NOT NULL;

--rollback ALTER TABLE watchlist_baselines DROP COLUMN baseline_complete;
