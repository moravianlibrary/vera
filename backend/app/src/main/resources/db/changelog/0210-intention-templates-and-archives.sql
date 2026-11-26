--liquibase formatted sql
-- PLAN-repeat; LC-INT-repeat; LC-INT-archive. Archives capture the displayed intention row,
-- its selected mix tree when it has a mix, and the category tree at archive time.

--changeset vera:0210-intention-templates-and-archives
CREATE TABLE intention_templates (
  id uuid DEFAULT uuidv7() PRIMARY KEY,
  name_pattern text NOT NULL,
  every text NOT NULL CHECK (every IN ('week', 'month', 'quarter')),
  funding_kind text NOT NULL CHECK (funding_kind IN ('any', 'none', 'project')),
  funding_project_id uuid REFERENCES projects (id) DEFERRABLE INITIALLY DEFERRED,
  scope_category_id uuid REFERENCES categories (id) DEFERRABLE INITIALLY DEFERRED,
  scope_conditions jsonb,
  distribution_id uuid REFERENCES mixes (id) DEFERRABLE INITIALLY DEFERRED,
  mix_revision integer CHECK (mix_revision IS NULL OR mix_revision > 0),
  target_pages integer CHECK (target_pages IS NULL OR target_pages > 0),
  is_archiving_previous boolean NOT NULL,
  since date NOT NULL,
  next_on date NOT NULL,
  created_by uuid NOT NULL REFERENCES users (id) DEFERRABLE INITIALLY DEFERRED,
  position integer NOT NULL,
  CHECK ((funding_kind = 'project') = (funding_project_id IS NOT NULL)),
  FOREIGN KEY (distribution_id, mix_revision) REFERENCES mix_revisions (mix_id, revision)
    DEFERRABLE INITIALLY DEFERRED
);
CREATE TABLE archived_intention_snapshots (
  intention_id uuid PRIMARY KEY REFERENCES intentions (id) DEFERRABLE INITIALLY DEFERRED,
  captured_row jsonb NOT NULL,
  mix_tree jsonb,
  category_tree jsonb NOT NULL
);
-- A database filled before this table existed names templates it does not hold; a reset fills
-- them again from the seed.
UPDATE intentions SET template_id = NULL
  WHERE template_id IS NOT NULL
    AND template_id NOT IN (SELECT id FROM intention_templates);
ALTER TABLE intentions
  ADD CONSTRAINT intentions_template_fk FOREIGN KEY (template_id) REFERENCES intention_templates (id)
    DEFERRABLE INITIALLY DEFERRED;

--rollback ALTER TABLE intentions DROP CONSTRAINT intentions_template_fk; DROP TABLE archived_intention_snapshots; DROP TABLE intention_templates;
