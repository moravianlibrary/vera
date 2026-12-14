--liquibase formatted sql

-- This single changeset is the VERA 1.0.0 database baseline.
-- A release candidate's database stops it. The precondition raises its message from SQL: Liquibase
-- does not print a formatted-SQL onFailMessage, and a bare "Preconditions Failed" says nothing.
--changeset vera:0001-schema
--preconditions onFail:HALT onError:HALT onFailMessage:"This database was made by a VERA release candidate. VERA 1.0.0 starts from a new database: install afresh and load your data again."
--precondition-sql-check expectedResult:0 SELECT CASE WHEN count(*) = 0 THEN 0 ELSE CAST('This database was made by a VERA release candidate. VERA 1.0.0 starts from a new database: install afresh and load your data again.' || repeat('', count(*)::int) AS integer) END FROM information_schema.tables WHERE table_schema = 'public' AND table_name = 'users'

CREATE EXTENSION IF NOT EXISTS pg_trgm WITH SCHEMA public;

-- Entity number sequences

CREATE SEQUENCE batch_numbers
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;
CREATE SEQUENCE request_numbers
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;
CREATE SEQUENCE run_numbers
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

-- people and access

CREATE TABLE groups (
  id uuid DEFAULT uuidv7() NOT NULL,
  name text NOT NULL,
  description text NOT NULL,
  "position" integer NOT NULL,
  CONSTRAINT groups_pkey PRIMARY KEY (id)
);

-- ACCESS-local-account; ACCESS-sign-up; ACCESS-verify-email; ACCESS-password-reset.
CREATE TABLE local_passwords (
  instance_id uuid NOT NULL,
  username text NOT NULL,
  hash text NOT NULL,
  CONSTRAINT local_passwords_pkey PRIMARY KEY (instance_id, username)
);
COMMENT ON TABLE local_passwords IS 'VERA keeps local accounts'' passwords here, hashed with Argon2id by login; a plugin only checks one through its context.';

-- Redirect login flows (ACCESS-login-return).
CREATE TABLE login_flows (
  id text NOT NULL,
  instance_id uuid NOT NULL,
  return_to text NOT NULL,
  created_at timestamp with time zone NOT NULL,
  flow_data jsonb DEFAULT '{}'::jsonb NOT NULL,
  CONSTRAINT login_flows_pkey PRIMARY KEY (id)
);

CREATE TABLE pending_sign_ups (
  token_hash text NOT NULL,
  instance_id uuid NOT NULL,
  name text NOT NULL,
  email text NOT NULL,
  username text NOT NULL,
  password_hash text NOT NULL,
  return_to text NOT NULL,
  created_at timestamp with time zone NOT NULL,
  used_at timestamp with time zone,
  CONSTRAINT pending_sign_ups_pkey PRIMARY KEY (token_hash)
);
COMMENT ON TABLE pending_sign_ups IS 'ACCESS-sign-up: an account waiting for its email; its token only as SHA-256. The password is kept hashed here until the email is verified, then moves to local_passwords.';

-- Names and descriptions are stored in the languages the library uses.
CREATE TABLE roles (
  id text NOT NULL,
  name text NOT NULL,
  is_shipped boolean NOT NULL,
  proposal_batch_limit integer,
  proposal_daily_limit integer,
  list_item_limit integer,
  "position" integer NOT NULL,
  names jsonb NOT NULL,
  export_row_limit integer,
  descriptions jsonb NOT NULL,
  CONSTRAINT roles_export_row_limit_check CHECK (((export_row_limit IS NULL) OR (export_row_limit >= 0))),
  CONSTRAINT roles_list_item_limit_check CHECK (((list_item_limit IS NULL) OR (list_item_limit >= 0))),
  CONSTRAINT roles_proposal_batch_limit_check CHECK (((proposal_batch_limit IS NULL) OR (proposal_batch_limit >= 0))),
  CONSTRAINT roles_proposal_daily_limit_check CHECK (((proposal_daily_limit IS NULL) OR (proposal_daily_limit >= 0))),
  CONSTRAINT roles_pkey PRIMARY KEY (id)
);

-- People and the access data read by sessions (ACCESS-role-ways, ACCESS-group, ACCESS-suspend).
CREATE TABLE users (
  id uuid DEFAULT uuidv7() NOT NULL,
  name text NOT NULL,
  kind text NOT NULL,
  email text,
  entry text,
  suspended_at timestamp with time zone,
  "position" integer NOT NULL,
  CONSTRAINT users_kind_check CHECK ((kind = ANY (ARRAY['person'::text, 'agent'::text]))),
  CONSTRAINT users_pkey PRIMARY KEY (id)
);

-- plugins

-- Installed plugin implementations and instances (PLG-declares, PLG-settings).
CREATE TABLE plugin_implementations (
  id text NOT NULL,
  name text NOT NULL,
  kind text NOT NULL,
  versions jsonb NOT NULL,
  "position" integer NOT NULL,
  descriptor_id text NOT NULL,
  description text DEFAULT ''::text NOT NULL,
  CONSTRAINT plugin_implementations_descriptor_id_key UNIQUE (descriptor_id),
  CONSTRAINT plugin_implementations_pkey PRIMARY KEY (id)
);

-- documents and iterations

CREATE TABLE categories (
  id uuid DEFAULT uuidv7() NOT NULL,
  name text NOT NULL,
  parent_id uuid,
  "position" integer NOT NULL,
  names jsonb NOT NULL,
  CONSTRAINT categories_parent_id_fkey FOREIGN KEY (parent_id) REFERENCES categories(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT categories_pkey PRIMARY KEY (id)
);

-- Deleted keys remain reserved forever (DOC-property-delete).
CREATE TABLE deleted_property_keys (
  key text NOT NULL,
  CONSTRAINT deleted_property_keys_pkey PRIMARY KEY (key)
);

-- Documents and catalog evidence (DOC-property-values, DOC-identifiers).
CREATE TABLE documents (
  id uuid DEFAULT uuidv7() NOT NULL,
  catalog_id text NOT NULL,
  unit_type text,
  unit_value text,
  title text NOT NULL,
  type text NOT NULL,
  shelf_mark text,
  "position" bigint GENERATED ALWAYS AS IDENTITY NOT NULL,
  catalog_state jsonb,
  CONSTRAINT documents_check CHECK (((unit_type IS NULL) = (unit_value IS NULL))),
  CONSTRAINT documents_type_check CHECK ((type = ANY (ARRAY['Periodical'::text, 'Monograph'::text, 'Manuscript'::text, 'Map'::text]))),
  CONSTRAINT documents_unit_type_check CHECK (((unit_type IS NULL) OR (unit_type = ANY (ARRAY['volume-name'::text, 'volume-number'::text, 'barcode'::text])))),
  CONSTRAINT documents_pkey PRIMARY KEY (id)
);

-- Definitions for document and iteration properties (PROP-definition, PROP-value).
CREATE TABLE property_definitions (
  key text NOT NULL,
  names jsonb NOT NULL,
  visibility text NOT NULL,
  type jsonb NOT NULL,
  is_list boolean NOT NULL,
  about text NOT NULL,
  hand_tier integer,
  is_predefined boolean NOT NULL,
  "position" integer NOT NULL,
  CONSTRAINT property_definitions_about_check CHECK ((about = ANY (ARRAY['document'::text, 'attempt'::text]))),
  CONSTRAINT property_definitions_visibility_check CHECK ((visibility = ANY (ARRAY['public'::text, 'staff'::text]))),
  CONSTRAINT property_definitions_pkey PRIMARY KEY (key)
);

-- requests

-- Request custody membership read by request lists (ACCESS-custody).
CREATE TABLE request_custodies (
  id uuid DEFAULT uuidv7() NOT NULL,
  name text NOT NULL,
  is_fallback boolean NOT NULL,
  "position" integer NOT NULL,
  names jsonb NOT NULL,
  descriptions jsonb NOT NULL,
  CONSTRAINT request_custodies_pkey PRIMARY KEY (id)
);

-- lists

CREATE TABLE list_numbers (
  year integer NOT NULL,
  last integer NOT NULL,
  CONSTRAINT list_numbers_pkey PRIMARY KEY (year)
);

-- intentions and mixes

-- Plans, mixes, revisions and intentions (PLAN-intention; PLAN-mix; PLAN-mix-revision; PLAN-scope).
CREATE TABLE mixes (
  id uuid DEFAULT uuidv7() NOT NULL,
  name text NOT NULL,
  is_primary boolean NOT NULL,
  archived_at timestamp with time zone,
  shares jsonb NOT NULL,
  revision integer NOT NULL,
  "position" integer NOT NULL,
  names jsonb NOT NULL,
  CONSTRAINT mixes_revision_check CHECK ((revision > 0)),
  CONSTRAINT mixes_pkey PRIMARY KEY (id)
);

-- hooks

CREATE TABLE hook_deliveries (
  id uuid DEFAULT uuidv7() NOT NULL,
  hook_id uuid NOT NULL,
  recipient text NOT NULL,
  subjects jsonb NOT NULL,
  events jsonb NOT NULL,
  event_ids jsonb NOT NULL,
  public_text text NOT NULL,
  state text NOT NULL,
  first_at timestamp with time zone NOT NULL,
  last_at timestamp with time zone NOT NULL,
  send_at timestamp with time zone,
  attempts integer DEFAULT 0 NOT NULL,
  last_error text,
  manage_notifications_url text,
  manage_notifications_url_present boolean DEFAULT false NOT NULL,
  "position" integer NOT NULL,
  CONSTRAINT hook_deliveries_state_check CHECK ((state = ANY (ARRAY['waiting'::text, 'gave_up'::text, 'sent'::text, 'discarded'::text, 'suppressed'::text]))),
  CONSTRAINT hook_deliveries_pkey PRIMARY KEY (id)
);

CREATE TABLE hook_events (
  id uuid DEFAULT uuidv7() NOT NULL,
  code text NOT NULL,
  subject_kind text NOT NULL,
  subject_id text NOT NULL,
  occurred_at timestamp with time zone NOT NULL,
  correlation_id uuid NOT NULL,
  cause jsonb NOT NULL,
  actor jsonb NOT NULL,
  changes jsonb NOT NULL,
  reason_public text,
  reason_internal text,
  matched_at timestamp with time zone,
  CONSTRAINT hook_events_pkey PRIMARY KEY (id)
);

-- tasks and schedules

-- Durable jobs claimed by a worker with a lease (B5).
CREATE TABLE jobs (
  id bigint GENERATED ALWAYS AS IDENTITY NOT NULL,
  kind text NOT NULL,
  due_at timestamp with time zone NOT NULL,
  payload jsonb DEFAULT '{}'::jsonb NOT NULL,
  trace_parent text,
  state text DEFAULT 'due'::text NOT NULL,
  attempt integer DEFAULT 0 NOT NULL,
  lease_until timestamp with time zone,
  claimed_by text,
  ran_at timestamp with time zone,
  error text,
  CONSTRAINT jobs_attempt_check CHECK ((attempt >= 0)),
  CONSTRAINT jobs_state_check CHECK ((state = ANY (ARRAY['due'::text, 'running'::text, 'done'::text, 'failed'::text]))),
  CONSTRAINT jobs_pkey PRIMARY KEY (id)
);

CREATE TABLE task_retention (
  id integer NOT NULL,
  days integer NOT NULL,
  failed_days integer NOT NULL,
  CONSTRAINT task_retention_days_check CHECK ((days >= 7)),
  CONSTRAINT task_retention_failed_days_check CHECK ((failed_days >= 7)),
  CONSTRAINT task_retention_id_check CHECK ((id = 1)),
  CONSTRAINT task_retention_pkey PRIMARY KEY (id)
);

-- The movable test clock; wall_at records when the running clock was set and is null when frozen.
CREATE TABLE test_clock (
  id boolean DEFAULT true NOT NULL,
  at timestamp with time zone NOT NULL,
  wall_at timestamp with time zone,
  CONSTRAINT test_clock_id_check CHECK (id),
  CONSTRAINT test_clock_pkey PRIMARY KEY (id)
);

-- events

-- Event history, durable audit delivery and channel outbox (EVENT-destinations).
CREATE TABLE events (
  id uuid DEFAULT uuidv7() NOT NULL,
  code text NOT NULL,
  subject_kind text NOT NULL,
  subject_id text NOT NULL,
  at timestamp with time zone NOT NULL,
  actor jsonb NOT NULL,
  correlation_id uuid NOT NULL,
  data jsonb NOT NULL,
  reason_public text,
  reason_internal text,
  "position" bigint GENERATED ALWAYS AS IDENTITY NOT NULL,
  CONSTRAINT events_pkey PRIMARY KEY (id)
);
COMMENT ON TABLE events IS 'Append-only History entries for records.';

-- exports

CREATE TABLE audit_outbox (
  id bigint GENERATED ALWAYS AS IDENTITY NOT NULL,
  at timestamp with time zone NOT NULL,
  record jsonb NOT NULL,
  CONSTRAINT audit_outbox_pkey PRIMARY KEY (id)
);
COMMENT ON TABLE audit_outbox IS 'Audit records waiting for collector delivery.';

-- SFTP delivery records use the same outbox as other delivery channels (EVENT-destinations).
CREATE TABLE outbox (
  id bigint GENERATED ALWAYS AS IDENTITY NOT NULL,
  channel text NOT NULL,
  recipient text NOT NULL,
  payload jsonb NOT NULL,
  sent_at timestamp with time zone NOT NULL,
  CONSTRAINT outbox_channel_check CHECK ((channel = ANY (ARRAY['mail'::text, 'chat'::text, 'webhook'::text, 'push'::text, 'file'::text, 'account'::text]))),
  CONSTRAINT outbox_pkey PRIMARY KEY (id)
);
COMMENT ON TABLE outbox IS 'Messages waiting for a delivery channel.';

-- people and access

CREATE TABLE category_members (
  category_id uuid NOT NULL,
  user_id uuid NOT NULL,
  "position" integer NOT NULL,
  CONSTRAINT category_members_category_id_fkey FOREIGN KEY (category_id) REFERENCES categories(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT category_members_category_id_position_key UNIQUE (category_id, "position"),
  CONSTRAINT category_members_pkey PRIMARY KEY (category_id, user_id),
  CONSTRAINT category_members_user_id_fkey FOREIGN KEY (user_id) REFERENCES users(id) DEFERRABLE INITIALLY DEFERRED
);

CREATE TABLE group_categories (
  group_id uuid NOT NULL,
  category_id uuid NOT NULL,
  "position" integer NOT NULL,
  CONSTRAINT group_categories_category_id_fkey FOREIGN KEY (category_id) REFERENCES categories(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT group_categories_group_id_fkey FOREIGN KEY (group_id) REFERENCES groups(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT group_categories_group_id_position_key UNIQUE (group_id, "position"),
  CONSTRAINT group_categories_pkey PRIMARY KEY (group_id, category_id)
);

CREATE TABLE group_members (
  group_id uuid NOT NULL,
  user_id uuid NOT NULL,
  "position" integer NOT NULL,
  CONSTRAINT group_members_group_id_fkey FOREIGN KEY (group_id) REFERENCES groups(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT group_members_group_id_position_key UNIQUE (group_id, "position"),
  CONSTRAINT group_members_pkey PRIMARY KEY (group_id, user_id),
  CONSTRAINT group_members_user_id_fkey FOREIGN KEY (user_id) REFERENCES users(id) DEFERRABLE INITIALLY DEFERRED
);

CREATE TABLE password_resets (
  token_hash text NOT NULL,
  user_id uuid NOT NULL,
  instance_id uuid NOT NULL,
  created_at timestamp with time zone NOT NULL,
  used_at timestamp with time zone,
  CONSTRAINT password_resets_pkey PRIMARY KEY (token_hash),
  CONSTRAINT password_resets_user_id_fkey FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);
COMMENT ON TABLE password_resets IS 'ACCESS-password-reset: a link good for an hour and once.';

CREATE TABLE role_grants (
  role_id text NOT NULL,
  "position" integer NOT NULL,
  permission text NOT NULL,
  scope text,
  CONSTRAINT role_grants_scope_check CHECK (((scope IS NULL) OR (scope = ANY (ARRAY['custody'::text, 'project'::text, 'managed'::text, 'any'::text])))),
  CONSTRAINT role_grants_pkey PRIMARY KEY (role_id, "position"),
  CONSTRAINT role_grants_role_id_fkey FOREIGN KEY (role_id) REFERENCES roles(id) DEFERRABLE INITIALLY DEFERRED
);

-- Login sessions; the cookie token is stored only by its SHA-256 hash.
CREATE TABLE sessions (
  token_hash text NOT NULL,
  user_id uuid NOT NULL,
  instance_id uuid,
  plugin_state jsonb DEFAULT '{}'::jsonb NOT NULL,
  started_at timestamp with time zone NOT NULL,
  seen_at timestamp with time zone NOT NULL,
  renewed_at timestamp with time zone NOT NULL,
  CONSTRAINT sessions_pkey PRIMARY KEY (token_hash),
  CONSTRAINT sessions_user_id_fkey FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE DEFERRABLE INITIALLY DEFERRED
);

CREATE TABLE user_hand_roles (
  user_id uuid NOT NULL,
  role_id text NOT NULL,
  "position" integer NOT NULL,
  CONSTRAINT user_hand_roles_pkey PRIMARY KEY (user_id, role_id),
  CONSTRAINT user_hand_roles_role_id_fkey FOREIGN KEY (role_id) REFERENCES roles(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT user_hand_roles_user_id_fkey FOREIGN KEY (user_id) REFERENCES users(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT user_hand_roles_user_id_position_key UNIQUE (user_id, "position")
);

-- Claims returned by each identity provider are kept with the identity (WATCH-delivery; MSG-recipients).
CREATE TABLE user_identities (
  user_id uuid NOT NULL,
  instance_id uuid NOT NULL,
  external_id text NOT NULL,
  last_login_at timestamp with time zone,
  "position" integer NOT NULL,
  claims jsonb DEFAULT '{}'::jsonb NOT NULL,
  CONSTRAINT user_identities_instance_id_external_id_key UNIQUE (instance_id, external_id),
  CONSTRAINT user_identities_pkey PRIMARY KEY (user_id, instance_id, external_id),
  CONSTRAINT user_identities_user_id_fkey FOREIGN KEY (user_id) REFERENCES users(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT user_identities_user_id_position_key UNIQUE (user_id, "position")
);

CREATE TABLE user_mapped_roles (
  user_id uuid NOT NULL,
  role_id text NOT NULL,
  instance_id uuid NOT NULL,
  claim text NOT NULL,
  "position" integer NOT NULL,
  CONSTRAINT user_mapped_roles_pkey PRIMARY KEY (user_id, "position"),
  CONSTRAINT user_mapped_roles_role_id_fkey FOREIGN KEY (role_id) REFERENCES roles(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT user_mapped_roles_user_id_fkey FOREIGN KEY (user_id) REFERENCES users(id) DEFERRABLE INITIALLY DEFERRED
);

-- Per-person settings follow the signed-in person across devices.
CREATE TABLE user_settings (
  user_id uuid NOT NULL,
  settings jsonb NOT NULL,
  CONSTRAINT user_settings_pkey PRIMARY KEY (user_id),
  CONSTRAINT user_settings_user_id_fkey FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);
COMMENT ON TABLE user_settings IS 'Account and settings follow the signed-in person across devices.';

-- One system announcement at most, shown to everyone above every page and on the login page.
CREATE TABLE system_announcement (
  id integer NOT NULL,
  texts jsonb NOT NULL,
  severity text NOT NULL,
  show_until timestamp with time zone,
  set_by uuid NOT NULL,
  set_at timestamp with time zone NOT NULL,
  CONSTRAINT system_announcement_id_check CHECK ((id = 1)),
  CONSTRAINT system_announcement_pkey PRIMARY KEY (id),
  CONSTRAINT system_announcement_set_by_fkey FOREIGN KEY (set_by) REFERENCES users(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT system_announcement_severity_check CHECK ((severity = ANY (ARRAY['info'::text, 'warning'::text, 'outage'::text]))),
  CONSTRAINT system_announcement_texts_check CHECK ((texts <> '{}'::jsonb))
);

-- plugins

CREATE TABLE plugin_instances (
  id uuid DEFAULT uuidv7() NOT NULL,
  name text NOT NULL,
  implementation_id text NOT NULL,
  configuration jsonb NOT NULL,
  settings jsonb,
  triggers jsonb NOT NULL,
  is_enabled boolean NOT NULL,
  is_deleted boolean DEFAULT false NOT NULL,
  created_at timestamp with time zone NOT NULL,
  last_run_at timestamp with time zone,
  "position" integer NOT NULL,
  version text DEFAULT ''::text NOT NULL,
  policy jsonb,
  is_predefined boolean DEFAULT false NOT NULL,
  created_by uuid,
  rebuild_after timestamp with time zone,
  names jsonb NOT NULL,
  catalog_bases jsonb DEFAULT '[]'::jsonb NOT NULL,
  request_limit jsonb,
  CONSTRAINT plugin_instances_created_by_fkey FOREIGN KEY (created_by) REFERENCES users(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT plugin_instances_implementation_id_fkey FOREIGN KEY (implementation_id) REFERENCES plugin_implementations(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT plugin_instances_pkey PRIMARY KEY (id)
);

CREATE TABLE plugin_packages (
  implementation_id text NOT NULL,
  version text NOT NULL,
  sha256 text NOT NULL,
  jar bytea NOT NULL,
  signer text,
  CONSTRAINT plugin_packages_implementation_id_fkey FOREIGN KEY (implementation_id) REFERENCES plugin_implementations(id),
  CONSTRAINT plugin_packages_pkey PRIMARY KEY (implementation_id, version),
  CONSTRAINT plugin_packages_sha256_key UNIQUE (sha256)
);

CREATE TABLE plugin_uploads (
  id uuid DEFAULT uuidv7() NOT NULL,
  file_name text NOT NULL,
  uploaded_by uuid NOT NULL,
  uploaded_at timestamp with time zone NOT NULL,
  sha256 text NOT NULL,
  package jsonb NOT NULL,
  jar bytea NOT NULL,
  CONSTRAINT plugin_uploads_pkey PRIMARY KEY (id),
  CONSTRAINT plugin_uploads_uploaded_by_fkey FOREIGN KEY (uploaded_by) REFERENCES users(id)
);

-- documents and iterations

CREATE TABLE document_page_sources (
  document_id uuid NOT NULL,
  "position" integer NOT NULL,
  source text NOT NULL,
  tier integer NOT NULL,
  value integer NOT NULL,
  observed_at timestamp with time zone NOT NULL,
  set_by uuid,
  CONSTRAINT document_page_sources_source_check CHECK ((source = ANY (ARRAY['manual'::text, 'catalog'::text, 'predictor'::text]))),
  CONSTRAINT document_page_sources_value_check CHECK ((value >= 0)),
  CONSTRAINT document_page_sources_document_id_fkey FOREIGN KEY (document_id) REFERENCES documents(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT document_page_sources_pkey PRIMARY KEY (document_id, "position"),
  CONSTRAINT document_page_sources_set_by_fkey FOREIGN KEY (set_by) REFERENCES users(id) DEFERRABLE INITIALLY DEFERRED
);

-- The seed order of property keys is stable for document lists (DOC-property-values).
CREATE TABLE document_property_sources (
  document_id uuid NOT NULL,
  key text NOT NULL,
  "position" integer NOT NULL,
  source jsonb NOT NULL,
  tier integer NOT NULL,
  value jsonb NOT NULL,
  observed_at timestamp with time zone NOT NULL,
  set_by uuid,
  key_position integer DEFAULT 0 NOT NULL,
  CONSTRAINT document_property_sources_document_id_fkey FOREIGN KEY (document_id) REFERENCES documents(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT document_property_sources_pkey PRIMARY KEY (document_id, key, "position"),
  CONSTRAINT document_property_sources_set_by_fkey FOREIGN KEY (set_by) REFERENCES users(id) DEFERRABLE INITIALLY DEFERRED
);

-- Stored values used by the Documents list (VIEW-documents; DOC-property-filter).
CREATE TABLE document_property_values (
  document_id uuid NOT NULL,
  key text NOT NULL,
  ordinal integer NOT NULL,
  text_value text NOT NULL,
  number_value numeric,
  CONSTRAINT document_property_values_document_id_fkey FOREIGN KEY (document_id) REFERENCES documents(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT document_property_values_pkey PRIMARY KEY (document_id, key, ordinal)
);

CREATE TABLE document_registry_records (
  document_id uuid NOT NULL,
  "position" integer NOT NULL,
  registry text NOT NULL,
  state text NOT NULL,
  raw_state text,
  link_kind text,
  url text,
  observed_at timestamp with time zone NOT NULL,
  checked_at timestamp with time zone NOT NULL,
  error text,
  CONSTRAINT document_registry_records_link_kind_check CHECK (((link_kind IS NULL) OR (link_kind = ANY (ARRAY['content'::text, 'record'::text])))),
  CONSTRAINT document_registry_records_state_check CHECK ((state = ANY (ARRAY['CheckFailed'::text, 'NotFound'::text, 'Unmapped'::text, 'Planned'::text, 'InProgress'::text, 'Digitized'::text, 'Published'::text]))),
  CONSTRAINT document_registry_records_document_id_fkey FOREIGN KEY (document_id) REFERENCES documents(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT document_registry_records_pkey PRIMARY KEY (document_id, "position")
);

-- requests

-- Proposal batches (PROP-batch).
CREATE TABLE batches (
  id uuid DEFAULT uuidv7() NOT NULL,
  name text NOT NULL,
  submitted_by uuid NOT NULL,
  submitted_at timestamp with time zone NOT NULL,
  source_instance_id uuid,
  source_name text,
  "position" bigint GENERATED ALWAYS AS IDENTITY NOT NULL,
  number bigint DEFAULT nextval('public.batch_numbers'::regclass) NOT NULL,
  CONSTRAINT batches_number_key UNIQUE (number),
  CONSTRAINT batches_pkey PRIMARY KEY (id),
  CONSTRAINT batches_submitted_by_fkey FOREIGN KEY (submitted_by) REFERENCES users(id) DEFERRABLE INITIALLY DEFERRED
);

CREATE TABLE request_custody_groups (
  custody_id uuid NOT NULL,
  group_id uuid NOT NULL,
  "position" integer NOT NULL,
  CONSTRAINT request_custody_groups_custody_id_fkey FOREIGN KEY (custody_id) REFERENCES request_custodies(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT request_custody_groups_custody_id_position_key UNIQUE (custody_id, "position"),
  CONSTRAINT request_custody_groups_group_id_fkey FOREIGN KEY (group_id) REFERENCES groups(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT request_custody_groups_pkey PRIMARY KEY (custody_id, group_id)
);

CREATE TABLE request_custody_members (
  custody_id uuid NOT NULL,
  user_id uuid NOT NULL,
  "position" integer NOT NULL,
  CONSTRAINT request_custody_members_custody_id_fkey FOREIGN KEY (custody_id) REFERENCES request_custodies(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT request_custody_members_custody_id_position_key UNIQUE (custody_id, "position"),
  CONSTRAINT request_custody_members_pkey PRIMARY KEY (custody_id, user_id),
  CONSTRAINT request_custody_members_user_id_fkey FOREIGN KEY (user_id) REFERENCES users(id) DEFERRABLE INITIALLY DEFERRED
);

-- lists

-- Lists are stored and loaded from the installation seed (LC-LIST-state; ACT-cancel; ACT-list-create).
CREATE TABLE digitization_lists (
  id uuid DEFAULT uuidv7() NOT NULL,
  name text NOT NULL,
  starts_on date NOT NULL,
  ends_on date NOT NULL,
  target_pages integer,
  generated jsonb,
  created_by uuid NOT NULL,
  created_at timestamp with time zone NOT NULL,
  done_actor_id uuid,
  done_at timestamp with time zone,
  "position" integer NOT NULL,
  number text NOT NULL,
  CONSTRAINT digitization_lists_check CHECK (((done_actor_id IS NULL) = (done_at IS NULL))),
  CONSTRAINT digitization_lists_target_pages_check CHECK (((target_pages IS NULL) OR (target_pages >= 0))),
  CONSTRAINT digitization_lists_created_by_fkey FOREIGN KEY (created_by) REFERENCES users(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT digitization_lists_done_actor_id_fkey FOREIGN KEY (done_actor_id) REFERENCES users(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT digitization_lists_number_key UNIQUE (number),
  CONSTRAINT digitization_lists_pkey PRIMARY KEY (id)
);

-- intentions and mixes

CREATE TABLE mix_revisions (
  mix_id uuid NOT NULL,
  revision integer NOT NULL,
  shares jsonb NOT NULL,
  at timestamp with time zone NOT NULL,
  label text,
  "position" integer NOT NULL,
  CONSTRAINT mix_revisions_revision_check CHECK ((revision > 0)),
  CONSTRAINT mix_revisions_mix_id_fkey FOREIGN KEY (mix_id) REFERENCES mixes(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT mix_revisions_pkey PRIMARY KEY (mix_id, revision)
);

-- projects

-- Projects read by document lists (PROJECT-create, PROJECT-review).
CREATE TABLE projects (
  id uuid DEFAULT uuidv7() NOT NULL,
  name text NOT NULL,
  state text NOT NULL,
  starts_on date NOT NULL,
  ends_on date NOT NULL,
  manager_id uuid NOT NULL,
  priority text,
  "position" integer NOT NULL,
  description text DEFAULT ''::text NOT NULL,
  created_at timestamp with time zone,
  acted_by uuid,
  acted_at timestamp with time zone,
  reason text,
  CONSTRAINT projects_priority_check CHECK (((priority IS NULL) OR (priority = ANY (ARRAY['Low'::text, 'Normal'::text, 'High'::text, 'Urgent'::text])))),
  CONSTRAINT projects_state_check CHECK ((state = ANY (ARRAY['Proposed'::text, 'Approved'::text, 'Rejected'::text]))),
  CONSTRAINT projects_state_fields CHECK ((((acted_by IS NULL) AND (acted_at IS NULL) AND (reason IS NULL)) OR ((state = 'Approved'::text) AND (priority IS NOT NULL) AND (acted_by IS NOT NULL) AND (acted_at IS NOT NULL) AND (reason IS NULL)) OR ((state = 'Rejected'::text) AND (priority IS NULL) AND (acted_by IS NOT NULL) AND (acted_at IS NOT NULL) AND (reason IS NOT NULL)))),
  CONSTRAINT projects_acted_by_fkey FOREIGN KEY (acted_by) REFERENCES users(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT projects_manager_id_fkey FOREIGN KEY (manager_id) REFERENCES users(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT projects_pkey PRIMARY KEY (id)
);

-- hooks

CREATE TABLE hook_attempts (
  id uuid DEFAULT uuidv7() NOT NULL,
  delivery_id uuid NOT NULL,
  at timestamp with time zone NOT NULL,
  result text NOT NULL,
  detail text NOT NULL,
  duration_ms integer NOT NULL,
  "position" integer NOT NULL,
  CONSTRAINT hook_attempts_result_check CHECK ((result = ANY (ARRAY['sent'::text, 'failed'::text]))),
  CONSTRAINT hook_attempts_delivery_id_fkey FOREIGN KEY (delivery_id) REFERENCES hook_deliveries(id) ON DELETE CASCADE,
  CONSTRAINT hook_attempts_pkey PRIMARY KEY (id)
);

-- watchlists

CREATE TABLE push_devices (
  id uuid DEFAULT uuidv7() NOT NULL,
  user_id uuid NOT NULL,
  endpoint text NOT NULL,
  p256dh text NOT NULL,
  auth text NOT NULL,
  created_at timestamp with time zone NOT NULL,
  CONSTRAINT push_devices_pkey PRIMARY KEY (id),
  CONSTRAINT push_devices_user_id_endpoint_key UNIQUE (user_id, endpoint),
  CONSTRAINT push_devices_user_id_fkey FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE TABLE watchlist_mail_windows (
  id uuid DEFAULT uuidv7() NOT NULL,
  user_id uuid NOT NULL,
  send_at timestamp with time zone NOT NULL,
  state text NOT NULL,
  CONSTRAINT watchlist_mail_windows_state_check CHECK ((state = ANY (ARRAY['waiting'::text, 'sent'::text, 'empty'::text]))),
  CONSTRAINT watchlist_mail_windows_pkey PRIMARY KEY (id),
  CONSTRAINT watchlist_mail_windows_user_id_fkey FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  CONSTRAINT watchlist_mail_windows_user_id_send_at_key UNIQUE (user_id, send_at)
);

CREATE TABLE watchlists (
  id uuid DEFAULT uuidv7() NOT NULL,
  owner_id uuid NOT NULL,
  name text NOT NULL,
  view text NOT NULL,
  filter jsonb NOT NULL,
  audience jsonb NOT NULL,
  created_at timestamp with time zone NOT NULL,
  copied_from uuid,
  filter_version integer DEFAULT 1 NOT NULL,
  "position" integer NOT NULL,
  names jsonb NOT NULL,
  CONSTRAINT watchlists_copied_from_fkey FOREIGN KEY (copied_from) REFERENCES watchlists(id),
  CONSTRAINT watchlists_owner_id_fkey FOREIGN KEY (owner_id) REFERENCES users(id),
  CONSTRAINT watchlists_pkey PRIMARY KEY (id)
);

-- plugins

-- Catalog mirror records stay available to documents that name them (PLG-api-mirror).
CREATE TABLE catalog_mirror (
  instance_id uuid NOT NULL,
  catalog_id text NOT NULL,
  title text NOT NULL,
  type text NOT NULL,
  units jsonb,
  record jsonb NOT NULL,
  fetched_at timestamp with time zone NOT NULL,
  "position" integer NOT NULL,
  dropped_at timestamp with time zone,
  source text COMPRESSION lz4,
  source_format text,
  CONSTRAINT catalog_mirror_instance_id_fkey FOREIGN KEY (instance_id) REFERENCES plugin_instances(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT catalog_mirror_pkey PRIMARY KEY (instance_id, catalog_id)
);

CREATE TABLE catalog_mirror_sync (
  instance_id uuid NOT NULL,
  synced_at timestamp with time zone NOT NULL,
  CONSTRAINT catalog_mirror_sync_instance_id_fkey FOREIGN KEY (instance_id) REFERENCES plugin_instances(id) ON DELETE CASCADE,
  CONSTRAINT catalog_mirror_sync_pkey PRIMARY KEY (instance_id)
);

-- Plugin cursors resume long-running work (PLG-api-cursor).
CREATE TABLE plugin_cursors (
  instance_id uuid NOT NULL,
  operation text NOT NULL,
  cursor text,
  CONSTRAINT plugin_cursors_instance_id_fkey FOREIGN KEY (instance_id) REFERENCES plugin_instances(id) ON DELETE CASCADE DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT plugin_cursors_pkey PRIMARY KEY (instance_id, operation)
);

-- requests

-- Requests and their decision data (VIEW-requests, ACT-request-decide, ENT-batch).
CREATE TABLE requests (
  id uuid DEFAULT uuidv7() NOT NULL,
  document_id uuid NOT NULL,
  requester_id uuid NOT NULL,
  at timestamp with time zone NOT NULL,
  reason text,
  batch_id uuid NOT NULL,
  project_id uuid,
  checked_at timestamp with time zone,
  decision text NOT NULL,
  is_after_project_approval boolean,
  iteration_relation text,
  iteration_id uuid,
  rescan_actor_id uuid,
  rescan_at timestamp with time zone,
  rescan_note text,
  decline_actor_id uuid,
  decline_at timestamp with time zone,
  decline_public_text text,
  decline_internal_text text,
  withdrawn_at timestamp with time zone,
  tracks_iteration_id uuid,
  approval_after_check_category_id uuid,
  approval_after_check_priority text,
  number bigint DEFAULT nextval('public.request_numbers'::regclass) NOT NULL,
  CONSTRAINT requests_check CHECK (((decision <> 'Pending'::text) OR (is_after_project_approval IS NOT NULL))),
  CONSTRAINT requests_check1 CHECK (((decision <> 'Approved'::text) OR ((iteration_relation IS NULL) = (iteration_id IS NULL)))),
  CONSTRAINT requests_check2 CHECK (((decision <> 'Denied'::text) OR ((decline_actor_id IS NOT NULL) AND (decline_at IS NOT NULL) AND (decline_public_text IS NOT NULL)))),
  CONSTRAINT requests_check3 CHECK (((decision <> 'Withdrawn'::text) OR (withdrawn_at IS NOT NULL))),
  CONSTRAINT requests_check4 CHECK (((decision <> 'Duplicate'::text) OR (tracks_iteration_id IS NOT NULL))),
  CONSTRAINT requests_decision_check CHECK ((decision = ANY (ARRAY['Pending'::text, 'Approved'::text, 'Denied'::text, 'Withdrawn'::text, 'Duplicate'::text]))),
  CONSTRAINT requests_iteration_relation_check CHECK (((iteration_relation IS NULL) OR (iteration_relation = ANY (ARRAY['Originates'::text, 'Tracks'::text])))),
  CONSTRAINT requests_batch_id_fkey FOREIGN KEY (batch_id) REFERENCES batches(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT requests_decline_actor_id_fkey FOREIGN KEY (decline_actor_id) REFERENCES users(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT requests_document_id_fkey FOREIGN KEY (document_id) REFERENCES documents(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT requests_number_key UNIQUE (number),
  CONSTRAINT requests_pkey PRIMARY KEY (id),
  CONSTRAINT requests_project_id_fkey FOREIGN KEY (project_id) REFERENCES projects(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT requests_requester_id_fkey FOREIGN KEY (requester_id) REFERENCES users(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT requests_rescan_actor_id_fkey FOREIGN KEY (rescan_actor_id) REFERENCES users(id) DEFERRABLE INITIALLY DEFERRED
);

-- intentions and mixes

-- Intention templates support repeating intentions (PLAN-repeat; LC-INT-repeat).
CREATE TABLE intention_templates (
  id uuid DEFAULT uuidv7() NOT NULL,
  name_pattern text NOT NULL,
  every text NOT NULL,
  funding_kind text NOT NULL,
  funding_project_id uuid,
  scope_category_id uuid,
  scope_conditions jsonb,
  distribution_id uuid,
  mix_revision integer,
  target_pages integer,
  is_archiving_previous boolean NOT NULL,
  since date NOT NULL,
  next_on date NOT NULL,
  created_by uuid NOT NULL,
  "position" integer NOT NULL,
  description text DEFAULT ''::text NOT NULL,
  name_patterns jsonb NOT NULL,
  CONSTRAINT intention_templates_check CHECK (((funding_kind = 'project'::text) = (funding_project_id IS NOT NULL))),
  CONSTRAINT intention_templates_every_check CHECK ((every = ANY (ARRAY['week'::text, 'month'::text, 'quarter'::text]))),
  CONSTRAINT intention_templates_funding_kind_check CHECK ((funding_kind = ANY (ARRAY['any'::text, 'none'::text, 'project'::text]))),
  CONSTRAINT intention_templates_mix_revision_check CHECK (((mix_revision IS NULL) OR (mix_revision > 0))),
  CONSTRAINT intention_templates_target_pages_check CHECK (((target_pages IS NULL) OR (target_pages > 0))),
  CONSTRAINT intention_templates_created_by_fkey FOREIGN KEY (created_by) REFERENCES users(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT intention_templates_distribution_id_fkey FOREIGN KEY (distribution_id) REFERENCES mixes(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT intention_templates_distribution_id_mix_revision_fkey FOREIGN KEY (distribution_id, mix_revision) REFERENCES mix_revisions(mix_id, revision) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT intention_templates_funding_project_id_fkey FOREIGN KEY (funding_project_id) REFERENCES projects(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT intention_templates_pkey PRIMARY KEY (id),
  CONSTRAINT intention_templates_scope_category_id_fkey FOREIGN KEY (scope_category_id) REFERENCES categories(id) DEFERRABLE INITIALLY DEFERRED
);

-- projects

CREATE TABLE project_member_groups (
  project_id uuid NOT NULL,
  group_id uuid NOT NULL,
  "position" integer NOT NULL,
  CONSTRAINT project_member_groups_group_id_fkey FOREIGN KEY (group_id) REFERENCES groups(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT project_member_groups_pkey PRIMARY KEY (project_id, group_id),
  CONSTRAINT project_member_groups_project_id_fkey FOREIGN KEY (project_id) REFERENCES projects(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT project_member_groups_project_id_position_key UNIQUE (project_id, "position")
);

CREATE TABLE project_members (
  project_id uuid NOT NULL,
  user_id uuid NOT NULL,
  "position" integer NOT NULL,
  CONSTRAINT project_members_pkey PRIMARY KEY (project_id, user_id),
  CONSTRAINT project_members_project_id_fkey FOREIGN KEY (project_id) REFERENCES projects(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT project_members_project_id_position_key UNIQUE (project_id, "position"),
  CONSTRAINT project_members_user_id_fkey FOREIGN KEY (user_id) REFERENCES users(id) DEFERRABLE INITIALLY DEFERRED
);

-- hooks

-- Existing free-text conditions are kept as authored (PLG-hook-conditions).
CREATE TABLE hooks (
  id uuid DEFAULT uuidv7() NOT NULL,
  name text NOT NULL,
  events jsonb NOT NULL,
  channel_id uuid NOT NULL,
  recipient text NOT NULL,
  message text NOT NULL,
  batch jsonb,
  retry jsonb NOT NULL,
  recipient_preference jsonb,
  include_private boolean DEFAULT false NOT NULL,
  state text NOT NULL,
  created_by uuid NOT NULL,
  created_at timestamp with time zone NOT NULL,
  pause jsonb,
  "position" integer NOT NULL,
  conditions jsonb DEFAULT '{}'::jsonb NOT NULL,
  export_profile_id uuid,
  CONSTRAINT hooks_state_check CHECK ((state = ANY (ARRAY['active'::text, 'paused'::text]))),
  CONSTRAINT hooks_channel_id_fkey FOREIGN KEY (channel_id) REFERENCES plugin_instances(id),
  CONSTRAINT hooks_created_by_fkey FOREIGN KEY (created_by) REFERENCES users(id),
  CONSTRAINT hooks_export_profile_id_fkey FOREIGN KEY (export_profile_id) REFERENCES plugin_instances(id),
  CONSTRAINT hooks_pkey PRIMARY KEY (id)
);

-- watchlists

CREATE TABLE watchlist_baselines (
  user_id uuid NOT NULL,
  watchlist_id uuid NOT NULL,
  filter_version integer NOT NULL,
  baseline_complete boolean DEFAULT false NOT NULL,
  CONSTRAINT watchlist_baselines_pkey PRIMARY KEY (user_id, watchlist_id, filter_version),
  CONSTRAINT watchlist_baselines_user_id_fkey FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  CONSTRAINT watchlist_baselines_watchlist_id_fkey FOREIGN KEY (watchlist_id) REFERENCES watchlists(id) ON DELETE CASCADE
);

CREATE TABLE watchlist_entries (
  user_id uuid NOT NULL,
  watchlist_id uuid NOT NULL,
  record_id text NOT NULL,
  entered_at timestamp with time zone NOT NULL,
  baseline boolean DEFAULT false NOT NULL,
  filter_version integer DEFAULT 1 NOT NULL,
  delivered_at jsonb DEFAULT '{}'::jsonb NOT NULL,
  push_delivered_at timestamp with time zone,
  CONSTRAINT watchlist_entries_pkey PRIMARY KEY (user_id, watchlist_id, record_id, entered_at),
  CONSTRAINT watchlist_entries_user_id_fkey FOREIGN KEY (user_id) REFERENCES users(id),
  CONSTRAINT watchlist_entries_watchlist_id_fkey FOREIGN KEY (watchlist_id) REFERENCES watchlists(id) ON DELETE CASCADE
);

CREATE TABLE watchlist_memberships (
  user_id uuid NOT NULL,
  watchlist_id uuid NOT NULL,
  record_id text NOT NULL,
  CONSTRAINT watchlist_memberships_pkey PRIMARY KEY (user_id, watchlist_id, record_id),
  CONSTRAINT watchlist_memberships_user_id_fkey FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  CONSTRAINT watchlist_memberships_watchlist_id_fkey FOREIGN KEY (watchlist_id) REFERENCES watchlists(id) ON DELETE CASCADE
);

CREATE TABLE watchlist_push_batches (
  id uuid DEFAULT uuidv7() NOT NULL,
  user_id uuid NOT NULL,
  watchlist_id uuid NOT NULL,
  first_at timestamp with time zone NOT NULL,
  send_at timestamp with time zone NOT NULL,
  state text NOT NULL,
  CONSTRAINT watchlist_push_batches_state_check CHECK ((state = ANY (ARRAY['waiting'::text, 'sent'::text, 'empty'::text]))),
  CONSTRAINT watchlist_push_batches_pkey PRIMARY KEY (id),
  CONSTRAINT watchlist_push_batches_user_id_fkey FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  CONSTRAINT watchlist_push_batches_watchlist_id_fkey FOREIGN KEY (watchlist_id) REFERENCES watchlists(id) ON DELETE CASCADE
);

CREATE TABLE watchlist_viewers (
  user_id uuid NOT NULL,
  watchlist_id uuid NOT NULL,
  seen_at timestamp with time zone,
  "position" integer NOT NULL,
  push boolean DEFAULT true NOT NULL,
  push_since timestamp with time zone,
  channels jsonb DEFAULT '{}'::jsonb NOT NULL,
  confirmed_filter text,
  CONSTRAINT watchlist_viewers_pkey PRIMARY KEY (user_id, watchlist_id),
  CONSTRAINT watchlist_viewers_user_id_fkey FOREIGN KEY (user_id) REFERENCES users(id),
  CONSTRAINT watchlist_viewers_watchlist_id_fkey FOREIGN KEY (watchlist_id) REFERENCES watchlists(id) ON DELETE CASCADE
);

-- tasks and schedules

-- Tasks and schedules produce durable runs (ENT-run; ENT-schedule; PLG-run-items).
CREATE TABLE runs (
  id uuid DEFAULT uuidv7() NOT NULL,
  what text NOT NULL,
  instance_id uuid,
  core_name text,
  trigger jsonb NOT NULL,
  started_by uuid,
  state text NOT NULL,
  started_at timestamp with time zone NOT NULL,
  finished_at timestamp with time zone,
  item_count integer NOT NULL,
  done_count integer NOT NULL,
  items_per_minute double precision,
  changes jsonb,
  failure text,
  note text,
  cancelled_by uuid,
  rerun_of uuid,
  number bigint DEFAULT nextval('public.run_numbers'::regclass) NOT NULL,
  mirror_stored integer,
  mirror_dropped integer,
  CONSTRAINT runs_mirror_dropped_check CHECK ((mirror_dropped >= 0)),
  CONSTRAINT runs_mirror_stored_check CHECK ((mirror_stored >= 0)),
  CONSTRAINT runs_done_count_check CHECK ((done_count >= 0)),
  CONSTRAINT runs_item_count_check CHECK ((item_count >= 0)),
  CONSTRAINT runs_state_check CHECK ((state = ANY (ARRAY['Running'::text, 'Done'::text, 'DoneWithErrors'::text, 'Failed'::text, 'Cancelled'::text, 'Skipped'::text]))),
  CONSTRAINT runs_cancelled_by_fkey FOREIGN KEY (cancelled_by) REFERENCES users(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT runs_instance_id_fkey FOREIGN KEY (instance_id) REFERENCES plugin_instances(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT runs_number_key UNIQUE (number),
  CONSTRAINT runs_pkey PRIMARY KEY (id),
  CONSTRAINT runs_rerun_of_fkey FOREIGN KEY (rerun_of) REFERENCES runs(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT runs_started_by_fkey FOREIGN KEY (started_by) REFERENCES users(id) DEFERRABLE INITIALLY DEFERRED
);

-- A queued occurrence is also the stale-job token; position preserves seed order (ENT-schedule).
CREATE TABLE schedules (
  id uuid DEFAULT uuidv7() NOT NULL,
  instance_id uuid NOT NULL,
  name text NOT NULL,
  cadence jsonb NOT NULL,
  overlap text NOT NULL,
  paused_by uuid,
  paused_at timestamp with time zone,
  pause_reason text,
  created_by uuid NOT NULL,
  since date NOT NULL,
  next_at timestamp with time zone,
  "position" integer DEFAULT 0 NOT NULL,
  names jsonb NOT NULL,
  CONSTRAINT schedules_check CHECK (((paused_by IS NULL) = (paused_at IS NULL))),
  CONSTRAINT schedules_check1 CHECK (((paused_by IS NULL) = (pause_reason IS NULL))),
  CONSTRAINT schedules_overlap_check CHECK ((overlap = ANY (ARRAY['skip'::text, 'wait'::text]))),
  CONSTRAINT schedules_created_by_fkey FOREIGN KEY (created_by) REFERENCES users(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT schedules_instance_id_fkey FOREIGN KEY (instance_id) REFERENCES plugin_instances(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT schedules_paused_by_fkey FOREIGN KEY (paused_by) REFERENCES users(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT schedules_pkey PRIMARY KEY (id)
);

-- plugins

CREATE TABLE catalog_mirror_keys (
  instance_id uuid NOT NULL,
  catalog_id text NOT NULL,
  kind text NOT NULL,
  value text NOT NULL,
  normalized text NOT NULL,
  unit text,
  "position" integer NOT NULL,
  CONSTRAINT catalog_mirror_keys_kind_check CHECK ((kind = ANY (ARRAY['identifier'::text, 'barcode'::text, 'shelfMark'::text]))),
  CONSTRAINT catalog_mirror_keys_instance_id_catalog_id_fkey FOREIGN KEY (instance_id, catalog_id) REFERENCES catalog_mirror(instance_id, catalog_id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT catalog_mirror_keys_pkey PRIMARY KEY (instance_id, catalog_id, kind, "position")
);

-- documents and iterations

-- Digitization iterations and their rule data (LC-ITER-ingest, STAT-validation, LC-ITER-links).
CREATE TABLE iterations (
  id uuid DEFAULT uuidv7() NOT NULL,
  document_id uuid NOT NULL,
  attempt integer NOT NULL,
  request_id uuid NOT NULL,
  category_id uuid NOT NULL,
  priority text NOT NULL,
  project_id uuid,
  progress text NOT NULL,
  list_id uuid,
  former_list_name text,
  restriction_rule text,
  restriction_public_text jsonb,
  restriction_internal_text jsonb,
  restriction_found_at timestamp with time zone,
  override_actor_id uuid,
  override_at timestamp with time zone,
  override_note text,
  cancellation_cause text,
  cancellation_actor_id uuid,
  cancellation_at timestamp with time zone,
  cancellation_public_text text,
  cancellation_internal_text text,
  ingest_failure_attempts integer,
  ingest_failure_error text,
  digitized_at timestamp with time zone,
  scan_dpi integer,
  CONSTRAINT iterations_attempt_check CHECK ((attempt > 0)),
  CONSTRAINT iterations_cancellation_cause_check CHECK (((cancellation_cause IS NULL) OR (cancellation_cause = ANY (ARRAY['Decided'::text, 'NotDigitizable'::text])))),
  CONSTRAINT iterations_former_list_name_check CHECK (((list_id IS NULL) OR (former_list_name IS NULL))),
  CONSTRAINT iterations_ingest_failure_attempts_check CHECK (((ingest_failure_attempts IS NULL) OR (ingest_failure_attempts > 0))),
  CONSTRAINT iterations_priority_check CHECK ((priority = ANY (ARRAY['Low'::text, 'Normal'::text, 'High'::text, 'Urgent'::text]))),
  CONSTRAINT iterations_progress_check CHECK ((progress = ANY (ARRAY['Enqueued'::text, 'IngestFailed'::text, 'Ready'::text, 'Planned'::text, 'InProgress'::text, 'Digitized'::text, 'Published'::text]))),
  CONSTRAINT iterations_scan_dpi_check CHECK (((scan_dpi IS NULL) OR (scan_dpi > 0))),
  CONSTRAINT iterations_cancellation_actor_id_fkey FOREIGN KEY (cancellation_actor_id) REFERENCES users(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT iterations_category_id_fkey FOREIGN KEY (category_id) REFERENCES categories(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT iterations_document_id_attempt_key UNIQUE (document_id, attempt),
  CONSTRAINT iterations_document_id_fkey FOREIGN KEY (document_id) REFERENCES documents(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT iterations_list_fk FOREIGN KEY (list_id) REFERENCES digitization_lists(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT iterations_override_actor_id_fkey FOREIGN KEY (override_actor_id) REFERENCES users(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT iterations_pkey PRIMARY KEY (id),
  CONSTRAINT iterations_project_id_fkey FOREIGN KEY (project_id) REFERENCES projects(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT iterations_request_id_fkey FOREIGN KEY (request_id) REFERENCES requests(id) DEFERRABLE INITIALLY DEFERRED
);

-- requests

CREATE TABLE request_existing_copies (
  request_id uuid NOT NULL,
  "position" integer NOT NULL,
  source text NOT NULL,
  state text NOT NULL,
  link text,
  iteration_id uuid,
  seen_at timestamp with time zone NOT NULL,
  found_after_approval boolean NOT NULL,
  CONSTRAINT request_existing_copies_state_check CHECK ((state = ANY (ARRAY['CheckFailed'::text, 'NotFound'::text, 'Unmapped'::text, 'Planned'::text, 'InProgress'::text, 'Digitized'::text, 'Published'::text]))),
  CONSTRAINT request_existing_copies_pkey PRIMARY KEY (request_id, "position"),
  CONSTRAINT request_existing_copies_request_id_fkey FOREIGN KEY (request_id) REFERENCES requests(id) DEFERRABLE INITIALLY DEFERRED
);

CREATE TABLE request_placements (
  request_id uuid NOT NULL,
  custody_id uuid NOT NULL,
  "position" integer NOT NULL,
  CONSTRAINT request_placements_custody_id_fkey FOREIGN KEY (custody_id) REFERENCES request_custodies(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT request_placements_pkey PRIMARY KEY (request_id, custody_id),
  CONSTRAINT request_placements_request_id_fkey FOREIGN KEY (request_id) REFERENCES requests(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT request_placements_request_id_position_key UNIQUE (request_id, "position")
);

CREATE TABLE request_states (
  request_id uuid NOT NULL,
  document_id uuid NOT NULL,
  public_status text NOT NULL,
  is_asker boolean NOT NULL,
  CONSTRAINT request_states_public_status_check CHECK ((public_status = ANY (ARRAY['WaitingForReview'::text, 'NotAccepted'::text, 'Withdrawn'::text, 'BeingAdded'::text, 'BeingChecked'::text, 'WaitingToBeScheduled'::text, 'Scheduled'::text, 'Available'::text, 'OnHold'::text, 'NotAvailable'::text]))),
  CONSTRAINT request_states_document_id_fkey FOREIGN KEY (document_id) REFERENCES documents(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT request_states_pkey PRIMARY KEY (request_id),
  CONSTRAINT request_states_request_id_fkey FOREIGN KEY (request_id) REFERENCES requests(id) DEFERRABLE INITIALLY DEFERRED
);

-- Stored classifier suggestions for checked requests (VIEW-requests, PLG-api-kinds).
CREATE TABLE request_suggestions (
  request_id uuid NOT NULL,
  category_id uuid NOT NULL,
  reason jsonb NOT NULL,
  classifier_id uuid NOT NULL,
  CONSTRAINT request_suggestions_category_id_fkey FOREIGN KEY (category_id) REFERENCES categories(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT request_suggestions_classifier_id_fkey FOREIGN KEY (classifier_id) REFERENCES plugin_instances(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT request_suggestions_pkey PRIMARY KEY (request_id),
  CONSTRAINT request_suggestions_request_id_fkey FOREIGN KEY (request_id) REFERENCES requests(id) DEFERRABLE INITIALLY DEFERRED
);

-- intentions and mixes

CREATE TABLE intentions (
  id uuid DEFAULT uuidv7() NOT NULL,
  name text NOT NULL,
  description text NOT NULL,
  funding_kind text NOT NULL,
  funding_project_id uuid,
  project_id uuid,
  scope_category_id uuid,
  scope_conditions jsonb,
  distribution_id uuid,
  mix_revision integer,
  target_pages integer,
  counts_from date NOT NULL,
  ends_on date,
  is_overall boolean NOT NULL,
  template_id uuid,
  archived_actor_kind text,
  archived_actor_user_id uuid,
  archived_at timestamp with time zone,
  "position" integer NOT NULL,
  CONSTRAINT intentions_archived_actor_kind_check CHECK (((archived_actor_kind IS NULL) OR (archived_actor_kind = ANY (ARRAY['user'::text, 'system'::text])))),
  CONSTRAINT intentions_check CHECK (((funding_kind = 'project'::text) = (funding_project_id IS NOT NULL))),
  CONSTRAINT intentions_check1 CHECK (((archived_at IS NULL) = (archived_actor_kind IS NULL))),
  CONSTRAINT intentions_check2 CHECK (((archived_actor_kind = 'user'::text) = (archived_actor_user_id IS NOT NULL))),
  CONSTRAINT intentions_funding_kind_check CHECK ((funding_kind = ANY (ARRAY['any'::text, 'none'::text, 'project'::text]))),
  CONSTRAINT intentions_mix_revision_check CHECK (((mix_revision IS NULL) OR (mix_revision > 0))),
  CONSTRAINT intentions_target_pages_check CHECK (((target_pages IS NULL) OR (target_pages > 0))),
  CONSTRAINT intentions_archived_actor_user_id_fkey FOREIGN KEY (archived_actor_user_id) REFERENCES users(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT intentions_distribution_id_fkey FOREIGN KEY (distribution_id) REFERENCES mixes(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT intentions_distribution_id_mix_revision_fkey FOREIGN KEY (distribution_id, mix_revision) REFERENCES mix_revisions(mix_id, revision) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT intentions_funding_project_id_fkey FOREIGN KEY (funding_project_id) REFERENCES projects(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT intentions_pkey PRIMARY KEY (id),
  CONSTRAINT intentions_project_id_fkey FOREIGN KEY (project_id) REFERENCES projects(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT intentions_scope_category_id_fkey FOREIGN KEY (scope_category_id) REFERENCES categories(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT intentions_template_fk FOREIGN KEY (template_id) REFERENCES intention_templates(id) DEFERRABLE INITIALLY DEFERRED
);

-- watchlists

CREATE TABLE notification_tokens (
  token_hash text NOT NULL,
  user_id uuid NOT NULL,
  hook_id uuid,
  created_at timestamp with time zone NOT NULL,
  expires_at timestamp with time zone NOT NULL,
  watchlist_id uuid,
  CONSTRAINT notification_tokens_one_focus CHECK (((hook_id IS NULL) OR (watchlist_id IS NULL))),
  CONSTRAINT notification_tokens_hook_id_fkey FOREIGN KEY (hook_id) REFERENCES hooks(id) ON DELETE CASCADE,
  CONSTRAINT notification_tokens_pkey PRIMARY KEY (token_hash),
  CONSTRAINT notification_tokens_user_id_fkey FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  CONSTRAINT notification_tokens_watchlist_id_fkey FOREIGN KEY (watchlist_id) REFERENCES watchlists(id) ON DELETE CASCADE
);

-- tasks and schedules

-- Files produced by a run are retained with that run (ENT-run; PLG-run-files).
CREATE TABLE run_files (
  id uuid DEFAULT uuidv7() NOT NULL,
  run_id uuid NOT NULL,
  name text NOT NULL,
  size bigint NOT NULL,
  type text NOT NULL,
  content bytea NOT NULL,
  CONSTRAINT run_files_size_check CHECK ((size >= 0)),
  CONSTRAINT run_files_pkey PRIMARY KEY (id),
  CONSTRAINT run_files_run_id_fkey FOREIGN KEY (run_id) REFERENCES runs(id) ON DELETE CASCADE DEFERRABLE INITIALLY DEFERRED
);

CREATE TABLE run_log (
  run_id uuid NOT NULL,
  at timestamp with time zone NOT NULL,
  text text NOT NULL,
  is_error boolean NOT NULL,
  "position" integer NOT NULL,
  CONSTRAINT run_log_pkey PRIMARY KEY (run_id, "position"),
  CONSTRAINT run_log_run_id_fkey FOREIGN KEY (run_id) REFERENCES runs(id) ON DELETE CASCADE DEFERRABLE INITIALLY DEFERRED
);

-- documents and iterations

-- Stored list states, written only by documents (STAT-validation, STAT-public, VIEW-documents).
CREATE TABLE document_states (
  document_id uuid NOT NULL,
  current_iteration_id uuid,
  project_id uuid,
  batch_id uuid,
  addition_state text,
  page_count integer,
  existing_copy_state text NOT NULL,
  CONSTRAINT document_states_addition_state_check CHECK (((addition_state IS NULL) OR (addition_state = ANY (ARRAY['awaiting'::text, 'declined'::text, 'withdrawn'::text, 'forbidden'::text, 'reviewNeeded'::text, 'deniedInReview'::text, 'adding'::text, 'failed'::text, 'added'::text, 'cancelled'::text])))),
  CONSTRAINT document_states_existing_copy_state_check CHECK ((existing_copy_state = ANY (ARRAY['CheckFailed'::text, 'Unmapped'::text, 'Planned'::text, 'InProgress'::text, 'Digitized'::text, 'Published'::text, 'None'::text]))),
  CONSTRAINT document_states_batch_id_fkey FOREIGN KEY (batch_id) REFERENCES batches(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT document_states_current_iteration_id_fkey FOREIGN KEY (current_iteration_id) REFERENCES iterations(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT document_states_document_id_fkey FOREIGN KEY (document_id) REFERENCES documents(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT document_states_pkey PRIMARY KEY (document_id),
  CONSTRAINT document_states_project_id_fkey FOREIGN KEY (project_id) REFERENCES projects(id) DEFERRABLE INITIALLY DEFERRED
);

CREATE TABLE iteration_defects (
  iteration_id uuid NOT NULL,
  "position" integer NOT NULL,
  key text NOT NULL,
  instance_id uuid NOT NULL,
  rule_code text NOT NULL,
  subject text NOT NULL,
  public_text jsonb NOT NULL,
  internal_text jsonb NOT NULL,
  first_seen_at timestamp with time zone NOT NULL,
  link text,
  CONSTRAINT iteration_defects_iteration_id_fkey FOREIGN KEY (iteration_id) REFERENCES iterations(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT iteration_defects_iteration_id_key_key UNIQUE (iteration_id, key),
  CONSTRAINT iteration_defects_pkey PRIMARY KEY (iteration_id, "position")
);

CREATE TABLE iteration_links (
  iteration_id uuid NOT NULL,
  "position" integer NOT NULL,
  id uuid NOT NULL,
  url text NOT NULL,
  instance_id uuid,
  set_by uuid,
  set_at timestamp with time zone NOT NULL,
  is_primary boolean NOT NULL,
  CONSTRAINT iteration_links_iteration_id_fkey FOREIGN KEY (iteration_id) REFERENCES iterations(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT iteration_links_iteration_id_id_key UNIQUE (iteration_id, id),
  CONSTRAINT iteration_links_iteration_id_url_key UNIQUE (iteration_id, url),
  CONSTRAINT iteration_links_pkey PRIMARY KEY (iteration_id, "position"),
  CONSTRAINT iteration_links_set_by_fkey FOREIGN KEY (set_by) REFERENCES users(id) DEFERRABLE INITIALLY DEFERRED
);

CREATE TABLE iteration_property_sources (
  iteration_id uuid NOT NULL,
  key text NOT NULL,
  "position" integer NOT NULL,
  source jsonb NOT NULL,
  tier integer NOT NULL,
  value jsonb NOT NULL,
  observed_at timestamp with time zone NOT NULL,
  set_by uuid,
  key_position integer DEFAULT 0 NOT NULL,
  CONSTRAINT iteration_property_sources_iteration_id_fkey FOREIGN KEY (iteration_id) REFERENCES iterations(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT iteration_property_sources_pkey PRIMARY KEY (iteration_id, key, "position"),
  CONSTRAINT iteration_property_sources_set_by_fkey FOREIGN KEY (set_by) REFERENCES users(id) DEFERRABLE INITIALLY DEFERRED
);

CREATE TABLE iteration_states (
  iteration_id uuid NOT NULL,
  document_id uuid NOT NULL,
  status text NOT NULL,
  validation text NOT NULL,
  is_restricted boolean NOT NULL,
  review_state text,
  waiting_since timestamp with time zone,
  CONSTRAINT iteration_states_review_state_check CHECK (((review_state IS NULL) OR (review_state = ANY (ARRAY['Needed'::text, 'Denied'::text, 'Approved'::text, 'Forbidden'::text])))),
  CONSTRAINT iteration_states_status_check CHECK ((status = ANY (ARRAY['Declined'::text, 'Withdrawn'::text, 'AwaitingReview'::text, 'BeingAdded'::text, 'Cancelled'::text, 'NotDigitizable'::text, 'Forbidden'::text, 'ValidationDenied'::text, 'ReviewNeeded'::text, 'Enqueued'::text, 'IngestFailed'::text, 'Ready'::text, 'Planned'::text, 'InProgress'::text, 'Digitized'::text, 'Published'::text]))),
  CONSTRAINT iteration_states_validation_check CHECK ((validation = ANY (ARRAY['Needed'::text, 'Denied'::text, 'Approved'::text, 'NotRequired'::text]))),
  CONSTRAINT iteration_states_document_id_fkey FOREIGN KEY (document_id) REFERENCES documents(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT iteration_states_iteration_id_fkey FOREIGN KEY (iteration_id) REFERENCES iterations(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT iteration_states_pkey PRIMARY KEY (iteration_id)
);

CREATE TABLE iteration_verdicts (
  iteration_id uuid NOT NULL,
  "position" integer NOT NULL,
  verdict text NOT NULL,
  defect_keys text[] NOT NULL,
  actor_id uuid NOT NULL,
  at timestamp with time zone NOT NULL,
  note text NOT NULL,
  public_text text,
  CONSTRAINT iteration_verdicts_verdict_check CHECK ((verdict = ANY (ARRAY['Approved'::text, 'Denied'::text, 'Revoked'::text]))),
  CONSTRAINT iteration_verdicts_actor_id_fkey FOREIGN KEY (actor_id) REFERENCES users(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT iteration_verdicts_iteration_id_fkey FOREIGN KEY (iteration_id) REFERENCES iterations(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT iteration_verdicts_pkey PRIMARY KEY (iteration_id, "position")
);

-- intentions and mixes

-- Archives capture the displayed intention row and its selected mix and category trees.
CREATE TABLE archived_intention_snapshots (
  intention_id uuid NOT NULL,
  captured_row jsonb NOT NULL,
  mix_tree jsonb,
  category_tree jsonb NOT NULL,
  CONSTRAINT archived_intention_snapshots_intention_id_fkey FOREIGN KEY (intention_id) REFERENCES intentions(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT archived_intention_snapshots_pkey PRIMARY KEY (intention_id)
);

-- tasks and schedules

CREATE TABLE run_errors (
  run_id uuid NOT NULL,
  iteration_id uuid,
  message text NOT NULL,
  at_item integer NOT NULL,
  "position" integer NOT NULL,
  CONSTRAINT run_errors_at_item_check CHECK ((at_item >= 0)),
  CONSTRAINT run_errors_iteration_id_fkey FOREIGN KEY (iteration_id) REFERENCES iterations(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT run_errors_pkey PRIMARY KEY (run_id, "position"),
  CONSTRAINT run_errors_run_id_fkey FOREIGN KEY (run_id) REFERENCES runs(id) ON DELETE CASCADE DEFERRABLE INITIALLY DEFERRED
);

CREATE TABLE run_items (
  run_id uuid NOT NULL,
  iteration_id uuid NOT NULL,
  error text,
  "position" integer NOT NULL,
  CONSTRAINT run_items_iteration_id_fkey FOREIGN KEY (iteration_id) REFERENCES iterations(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT run_items_pkey PRIMARY KEY (run_id, "position"),
  CONSTRAINT run_items_run_id_fkey FOREIGN KEY (run_id) REFERENCES runs(id) ON DELETE CASCADE DEFERRABLE INITIALLY DEFERRED
);

-- Run targets retain the documents and iterations covered by a run (PLG-run-items).
CREATE TABLE run_targets (
  run_id uuid NOT NULL,
  "position" integer NOT NULL,
  document_id uuid NOT NULL,
  iteration_id uuid,
  request_id uuid,
  CONSTRAINT run_targets_document_id_fkey FOREIGN KEY (document_id) REFERENCES documents(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT run_targets_iteration_id_fkey FOREIGN KEY (iteration_id) REFERENCES iterations(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT run_targets_pkey PRIMARY KEY (run_id, "position"),
  CONSTRAINT run_targets_request_id_fkey FOREIGN KEY (request_id) REFERENCES requests(id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT run_targets_run_id_fkey FOREIGN KEY (run_id) REFERENCES runs(id) ON DELETE CASCADE DEFERRABLE INITIALLY DEFERRED
);

-- Circular references need both tables to exist first.

ALTER TABLE requests ADD CONSTRAINT requests_iteration_id_fkey FOREIGN KEY (iteration_id) REFERENCES iterations(id) DEFERRABLE INITIALLY DEFERRED;
ALTER TABLE requests ADD CONSTRAINT requests_tracks_iteration_id_fkey FOREIGN KEY (tracks_iteration_id) REFERENCES iterations(id) DEFERRABLE INITIALLY DEFERRED;

CREATE INDEX catalog_mirror_catalog_id_trgm ON catalog_mirror USING gin (catalog_id gin_trgm_ops);
CREATE INDEX catalog_mirror_keys_lookup ON catalog_mirror_keys (kind, normalized);
CREATE INDEX catalog_mirror_position ON catalog_mirror (instance_id, "position");
CREATE INDEX catalog_mirror_title_trgm ON catalog_mirror USING gin (title gin_trgm_ops);
CREATE INDEX catalog_mirror_with_source ON catalog_mirror (instance_id, catalog_id) WHERE source IS NOT NULL;
CREATE INDEX catalog_mirror_without_source ON catalog_mirror (instance_id) WHERE source IS NULL;
CREATE INDEX document_property_values_key_text ON document_property_values (key, text_value);
CREATE INDEX documents_catalog_id_trgm ON documents USING gin (catalog_id gin_trgm_ops);
CREATE UNIQUE INDEX documents_catalog_unit_key ON documents (catalog_id, unit_value) NULLS NOT DISTINCT;
CREATE INDEX documents_shelf_mark_trgm ON documents USING gin (shelf_mark gin_trgm_ops);
CREATE INDEX documents_title_trgm ON documents USING gin (title gin_trgm_ops);
CREATE INDEX documents_unit_value_trgm ON documents USING gin (unit_value gin_trgm_ops);
CREATE INDEX events_correlation ON events (correlation_id);
CREATE INDEX events_subject ON events (subject_kind, subject_id, at);
CREATE INDEX hook_deliveries_hook ON hook_deliveries (hook_id, state);
CREATE INDEX hook_events_subject ON hook_events (subject_kind, subject_id, occurred_at);
CREATE INDEX hook_events_unmatched ON hook_events (occurred_at, id) WHERE (matched_at IS NULL);
CREATE INDEX iterations_document ON iterations (document_id);
CREATE INDEX jobs_due ON jobs (state, due_at);
CREATE UNIQUE INDEX request_custodies_one_fallback ON request_custodies (is_fallback) WHERE is_fallback;
CREATE INDEX requests_batch ON requests (batch_id);
CREATE INDEX requests_document ON requests (document_id);
CREATE INDEX requests_requester ON requests (requester_id);
CREATE INDEX run_files_run_id_idx ON run_files (run_id);
CREATE INDEX run_targets_document_idx ON run_targets (document_id);
CREATE INDEX runs_started_at_idx ON runs (started_at DESC);
CREATE INDEX runs_state_idx ON runs (state);
CREATE INDEX sessions_user ON sessions (user_id);
CREATE INDEX watchlist_entries_unseen ON watchlist_entries (user_id, watchlist_id, entered_at) WHERE (baseline = false);
CREATE INDEX watchlist_mail_windows_due ON watchlist_mail_windows (send_at) WHERE (state = 'waiting'::text);
CREATE INDEX watchlist_push_batches_due ON watchlist_push_batches (send_at) WHERE (state = 'waiting'::text);
CREATE INDEX watchlists_owner ON watchlists (owner_id, "position");

--rollback ALTER TABLE requests DROP CONSTRAINT requests_tracks_iteration_id_fkey; ALTER TABLE requests DROP CONSTRAINT requests_iteration_id_fkey;
--rollback DROP TABLE run_targets;
--rollback DROP TABLE run_items;
--rollback DROP TABLE run_errors;
--rollback DROP TABLE archived_intention_snapshots;
--rollback DROP TABLE iteration_verdicts;
--rollback DROP TABLE iteration_states;
--rollback DROP TABLE iteration_property_sources;
--rollback DROP TABLE iteration_links;
--rollback DROP TABLE iteration_defects;
--rollback DROP TABLE document_states;
--rollback DROP TABLE run_log;
--rollback DROP TABLE run_files;
--rollback DROP TABLE notification_tokens;
--rollback DROP TABLE intentions;
--rollback DROP TABLE request_suggestions;
--rollback DROP TABLE request_states;
--rollback DROP TABLE request_placements;
--rollback DROP TABLE request_existing_copies;
--rollback DROP TABLE iterations;
--rollback DROP TABLE catalog_mirror_keys;
--rollback DROP TABLE schedules;
--rollback DROP TABLE runs;
--rollback DROP TABLE watchlist_viewers;
--rollback DROP TABLE watchlist_push_batches;
--rollback DROP TABLE watchlist_memberships;
--rollback DROP TABLE watchlist_entries;
--rollback DROP TABLE watchlist_baselines;
--rollback DROP TABLE hooks;
--rollback DROP TABLE project_members;
--rollback DROP TABLE project_member_groups;
--rollback DROP TABLE intention_templates;
--rollback DROP TABLE requests;
--rollback DROP TABLE plugin_cursors;
--rollback DROP TABLE catalog_mirror_sync;
--rollback DROP TABLE catalog_mirror;
--rollback DROP TABLE watchlists;
--rollback DROP TABLE watchlist_mail_windows;
--rollback DROP TABLE push_devices;
--rollback DROP TABLE hook_attempts;
--rollback DROP TABLE projects;
--rollback DROP TABLE mix_revisions;
--rollback DROP TABLE digitization_lists;
--rollback DROP TABLE request_custody_members;
--rollback DROP TABLE request_custody_groups;
--rollback DROP TABLE batches;
--rollback DROP TABLE document_registry_records;
--rollback DROP TABLE document_property_values;
--rollback DROP TABLE document_property_sources;
--rollback DROP TABLE document_page_sources;
--rollback DROP TABLE plugin_uploads;
--rollback DROP TABLE plugin_packages;
--rollback DROP TABLE plugin_instances;
--rollback DROP TABLE user_settings;
--rollback DROP TABLE system_announcement;
--rollback DROP TABLE user_mapped_roles;
--rollback DROP TABLE user_identities;
--rollback DROP TABLE user_hand_roles;
--rollback DROP TABLE sessions;
--rollback DROP TABLE role_grants;
--rollback DROP TABLE password_resets;
--rollback DROP TABLE group_members;
--rollback DROP TABLE group_categories;
--rollback DROP TABLE category_members;
--rollback DROP TABLE outbox;
--rollback DROP TABLE audit_outbox;
--rollback DROP TABLE events;
--rollback DROP TABLE test_clock;
--rollback DROP TABLE task_retention;
--rollback DROP TABLE jobs;
--rollback DROP TABLE hook_events;
--rollback DROP TABLE hook_deliveries;
--rollback DROP TABLE mixes;
--rollback DROP TABLE list_numbers;
--rollback DROP TABLE request_custodies;
--rollback DROP TABLE property_definitions;
--rollback DROP TABLE documents;
--rollback DROP TABLE deleted_property_keys;
--rollback DROP TABLE categories;
--rollback DROP TABLE plugin_implementations;
--rollback DROP TABLE users;
--rollback DROP TABLE roles;
--rollback DROP TABLE pending_sign_ups;
--rollback DROP TABLE login_flows;
--rollback DROP TABLE local_passwords;
--rollback DROP TABLE groups;
--rollback DROP SEQUENCE run_numbers;
--rollback DROP SEQUENCE request_numbers;
--rollback DROP SEQUENCE batch_numbers;
--rollback DROP EXTENSION IF EXISTS pg_trgm;
