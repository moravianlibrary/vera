--
-- PostgreSQL database dump
--

\restrict iGyEj5aTSaLZB4HN7xfzGRF2XYkENsKzmv3H954G8svR2VLa5g9PvQ44dKZu1CZ

-- Dumped from database version 18.6 (Debian 18.6-1.pgdg13+2)
-- Dumped by pg_dump version 18.6 (Debian 18.6-1.pgdg13+2)

SET statement_timeout = 0;
SET lock_timeout = 0;
SET idle_in_transaction_session_timeout = 0;
SET transaction_timeout = 0;
SET client_encoding = 'UTF8';
SET standard_conforming_strings = on;
SELECT pg_catalog.set_config('search_path', '', false);
SET check_function_bodies = false;
SET xmloption = content;
SET client_min_messages = warning;
SET row_security = off;

--
-- Name: pg_trgm; Type: EXTENSION; Schema: -; Owner: -
--

CREATE EXTENSION IF NOT EXISTS pg_trgm WITH SCHEMA public;


--
-- Name: EXTENSION pg_trgm; Type: COMMENT; Schema: -; Owner: -
--

COMMENT ON EXTENSION pg_trgm IS 'text similarity measurement and index searching based on trigrams';


SET default_tablespace = '';

SET default_table_access_method = heap;

--
-- Name: archived_intention_snapshots; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.archived_intention_snapshots (
    intention_id uuid NOT NULL,
    captured_row jsonb NOT NULL,
    mix_tree jsonb,
    category_tree jsonb NOT NULL
);


--
-- Name: audit_outbox; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.audit_outbox (
    id bigint NOT NULL,
    at timestamp with time zone NOT NULL,
    record jsonb NOT NULL
);


--
-- Name: TABLE audit_outbox; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON TABLE public.audit_outbox IS 'Audit records waiting for collector delivery.';


--
-- Name: audit_outbox_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.audit_outbox ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.audit_outbox_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: batch_numbers; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.batch_numbers
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: batches; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.batches (
    id uuid DEFAULT uuidv7() NOT NULL,
    name text NOT NULL,
    submitted_by uuid NOT NULL,
    submitted_at timestamp with time zone NOT NULL,
    source_instance_id uuid,
    source_name text,
    "position" bigint NOT NULL,
    number bigint DEFAULT nextval('public.batch_numbers'::regclass) NOT NULL
);


--
-- Name: batches_position_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.batches ALTER COLUMN "position" ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.batches_position_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: catalog_mirror; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.catalog_mirror (
    instance_id uuid NOT NULL,
    catalog_id text NOT NULL,
    title text NOT NULL,
    type text NOT NULL,
    units jsonb,
    record jsonb NOT NULL,
    fetched_at timestamp with time zone NOT NULL,
    "position" integer NOT NULL,
    dropped_at timestamp with time zone
);


--
-- Name: catalog_mirror_keys; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.catalog_mirror_keys (
    instance_id uuid NOT NULL,
    catalog_id text NOT NULL,
    kind text NOT NULL,
    value text NOT NULL,
    normalized text NOT NULL,
    unit text,
    "position" integer NOT NULL,
    CONSTRAINT catalog_mirror_keys_kind_check CHECK ((kind = ANY (ARRAY['identifier'::text, 'barcode'::text, 'shelfMark'::text])))
);


--
-- Name: catalog_mirror_sync; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.catalog_mirror_sync (
    instance_id uuid NOT NULL,
    synced_at timestamp with time zone NOT NULL
);


--
-- Name: categories; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.categories (
    id uuid DEFAULT uuidv7() NOT NULL,
    name text NOT NULL,
    parent_id uuid,
    "position" integer NOT NULL,
    names jsonb NOT NULL
);


--
-- Name: category_members; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.category_members (
    category_id uuid NOT NULL,
    user_id uuid NOT NULL,
    "position" integer NOT NULL
);


--
-- Name: databasechangelog; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.databasechangelog (
    id character varying(255) NOT NULL,
    author character varying(255) NOT NULL,
    filename character varying(255) NOT NULL,
    dateexecuted timestamp without time zone NOT NULL,
    orderexecuted integer NOT NULL,
    exectype character varying(10) NOT NULL,
    md5sum character varying(35),
    description character varying(255),
    comments character varying(255),
    tag character varying(255),
    liquibase character varying(20),
    contexts character varying(255),
    labels character varying(255),
    deployment_id character varying(10)
);


--
-- Name: databasechangeloglock; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.databasechangeloglock (
    id integer NOT NULL,
    locked boolean NOT NULL,
    lockgranted timestamp without time zone,
    lockedby character varying(255)
);


--
-- Name: deleted_property_keys; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.deleted_property_keys (
    key text NOT NULL
);


--
-- Name: digitization_lists; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.digitization_lists (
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
    CONSTRAINT digitization_lists_target_pages_check CHECK (((target_pages IS NULL) OR (target_pages >= 0)))
);


--
-- Name: document_page_sources; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.document_page_sources (
    document_id uuid NOT NULL,
    "position" integer NOT NULL,
    source text NOT NULL,
    tier integer NOT NULL,
    value integer NOT NULL,
    observed_at timestamp with time zone NOT NULL,
    set_by uuid,
    CONSTRAINT document_page_sources_source_check CHECK ((source = ANY (ARRAY['manual'::text, 'catalog'::text, 'predictor'::text]))),
    CONSTRAINT document_page_sources_value_check CHECK ((value >= 0))
);


--
-- Name: document_property_sources; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.document_property_sources (
    document_id uuid NOT NULL,
    key text NOT NULL,
    "position" integer NOT NULL,
    source jsonb NOT NULL,
    tier integer NOT NULL,
    value jsonb NOT NULL,
    observed_at timestamp with time zone NOT NULL,
    set_by uuid,
    key_position integer DEFAULT 0 NOT NULL
);


--
-- Name: document_property_values; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.document_property_values (
    document_id uuid NOT NULL,
    key text NOT NULL,
    ordinal integer NOT NULL,
    text_value text NOT NULL,
    number_value numeric
);


--
-- Name: document_registry_records; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.document_registry_records (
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
    CONSTRAINT document_registry_records_state_check CHECK ((state = ANY (ARRAY['CheckFailed'::text, 'NotFound'::text, 'Unmapped'::text, 'Planned'::text, 'InProgress'::text, 'Digitized'::text, 'Published'::text])))
);


--
-- Name: document_states; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.document_states (
    document_id uuid NOT NULL,
    current_iteration_id uuid,
    project_id uuid,
    batch_id uuid,
    addition_state text,
    page_count integer,
    existing_copy_state text NOT NULL,
    CONSTRAINT document_states_addition_state_check CHECK (((addition_state IS NULL) OR (addition_state = ANY (ARRAY['awaiting'::text, 'declined'::text, 'withdrawn'::text, 'forbidden'::text, 'reviewNeeded'::text, 'deniedInReview'::text, 'adding'::text, 'failed'::text, 'added'::text, 'cancelled'::text])))),
    CONSTRAINT document_states_existing_copy_state_check CHECK ((existing_copy_state = ANY (ARRAY['CheckFailed'::text, 'Unmapped'::text, 'Planned'::text, 'InProgress'::text, 'Digitized'::text, 'Published'::text, 'None'::text])))
);


--
-- Name: documents; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.documents (
    id uuid DEFAULT uuidv7() NOT NULL,
    catalog_id text NOT NULL,
    unit_type text,
    unit_value text,
    title text NOT NULL,
    type text NOT NULL,
    shelf_mark text,
    "position" bigint NOT NULL,
    catalog_state jsonb,
    CONSTRAINT documents_check CHECK (((unit_type IS NULL) = (unit_value IS NULL))),
    CONSTRAINT documents_type_check CHECK ((type = ANY (ARRAY['Periodical'::text, 'Monograph'::text, 'Manuscript'::text, 'Map'::text]))),
    CONSTRAINT documents_unit_type_check CHECK (((unit_type IS NULL) OR (unit_type = ANY (ARRAY['volume-name'::text, 'volume-number'::text, 'barcode'::text]))))
);


--
-- Name: documents_position_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.documents ALTER COLUMN "position" ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.documents_position_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: events; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.events (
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
    "position" bigint NOT NULL
);


--
-- Name: TABLE events; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON TABLE public.events IS 'Append-only History entries for records.';


--
-- Name: events_position_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.events ALTER COLUMN "position" ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.events_position_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: group_categories; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.group_categories (
    group_id uuid NOT NULL,
    category_id uuid NOT NULL,
    "position" integer NOT NULL
);


--
-- Name: group_members; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.group_members (
    group_id uuid NOT NULL,
    user_id uuid NOT NULL,
    "position" integer NOT NULL
);


--
-- Name: groups; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.groups (
    id uuid DEFAULT uuidv7() NOT NULL,
    name text NOT NULL,
    description text NOT NULL,
    "position" integer NOT NULL
);


--
-- Name: hook_attempts; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.hook_attempts (
    id uuid DEFAULT uuidv7() NOT NULL,
    delivery_id uuid NOT NULL,
    at timestamp with time zone NOT NULL,
    result text NOT NULL,
    detail text NOT NULL,
    duration_ms integer NOT NULL,
    "position" integer NOT NULL,
    CONSTRAINT hook_attempts_result_check CHECK ((result = ANY (ARRAY['sent'::text, 'failed'::text])))
);


--
-- Name: hook_deliveries; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.hook_deliveries (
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
    CONSTRAINT hook_deliveries_state_check CHECK ((state = ANY (ARRAY['waiting'::text, 'gave_up'::text, 'sent'::text, 'discarded'::text, 'suppressed'::text])))
);


--
-- Name: hook_events; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.hook_events (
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
    matched_at timestamp with time zone
);


--
-- Name: hooks; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.hooks (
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
    CONSTRAINT hooks_state_check CHECK ((state = ANY (ARRAY['active'::text, 'paused'::text])))
);


--
-- Name: intention_templates; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.intention_templates (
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
    CONSTRAINT intention_templates_target_pages_check CHECK (((target_pages IS NULL) OR (target_pages > 0)))
);


--
-- Name: intentions; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.intentions (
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
    CONSTRAINT intentions_target_pages_check CHECK (((target_pages IS NULL) OR (target_pages > 0)))
);


--
-- Name: iteration_defects; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.iteration_defects (
    iteration_id uuid NOT NULL,
    "position" integer NOT NULL,
    key text NOT NULL,
    instance_id uuid NOT NULL,
    rule_code text NOT NULL,
    subject text NOT NULL,
    public_text jsonb NOT NULL,
    internal_text jsonb NOT NULL,
    first_seen_at timestamp with time zone NOT NULL
);


--
-- Name: iteration_links; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.iteration_links (
    iteration_id uuid NOT NULL,
    "position" integer NOT NULL,
    id uuid NOT NULL,
    url text NOT NULL,
    instance_id uuid,
    set_by uuid,
    set_at timestamp with time zone NOT NULL,
    is_primary boolean NOT NULL
);


--
-- Name: iteration_property_sources; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.iteration_property_sources (
    iteration_id uuid NOT NULL,
    key text NOT NULL,
    "position" integer NOT NULL,
    source jsonb NOT NULL,
    tier integer NOT NULL,
    value jsonb NOT NULL,
    observed_at timestamp with time zone NOT NULL,
    set_by uuid,
    key_position integer DEFAULT 0 NOT NULL
);


--
-- Name: iteration_states; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.iteration_states (
    iteration_id uuid NOT NULL,
    document_id uuid NOT NULL,
    status text NOT NULL,
    validation text NOT NULL,
    is_restricted boolean NOT NULL,
    review_state text,
    waiting_since timestamp with time zone,
    CONSTRAINT iteration_states_review_state_check CHECK (((review_state IS NULL) OR (review_state = ANY (ARRAY['Needed'::text, 'Denied'::text, 'Approved'::text, 'Forbidden'::text])))),
    CONSTRAINT iteration_states_status_check CHECK ((status = ANY (ARRAY['Declined'::text, 'Withdrawn'::text, 'AwaitingReview'::text, 'BeingAdded'::text, 'Cancelled'::text, 'NotDigitizable'::text, 'Forbidden'::text, 'ValidationDenied'::text, 'ReviewNeeded'::text, 'Enqueued'::text, 'IngestFailed'::text, 'Ready'::text, 'Planned'::text, 'InProgress'::text, 'Digitized'::text, 'Published'::text]))),
    CONSTRAINT iteration_states_validation_check CHECK ((validation = ANY (ARRAY['Needed'::text, 'Denied'::text, 'Approved'::text, 'NotRequired'::text])))
);


--
-- Name: iteration_verdicts; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.iteration_verdicts (
    iteration_id uuid NOT NULL,
    "position" integer NOT NULL,
    verdict text NOT NULL,
    defect_keys text[] NOT NULL,
    actor_id uuid NOT NULL,
    at timestamp with time zone NOT NULL,
    note text NOT NULL,
    public_text text,
    CONSTRAINT iteration_verdicts_verdict_check CHECK ((verdict = ANY (ARRAY['Approved'::text, 'Denied'::text, 'Revoked'::text])))
);


--
-- Name: iterations; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.iterations (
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
    CONSTRAINT iterations_scan_dpi_check CHECK (((scan_dpi IS NULL) OR (scan_dpi > 0)))
);


--
-- Name: jobs; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.jobs (
    id bigint NOT NULL,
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
    CONSTRAINT jobs_state_check CHECK ((state = ANY (ARRAY['due'::text, 'running'::text, 'done'::text, 'failed'::text])))
);


--
-- Name: jobs_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.jobs ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.jobs_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: list_numbers; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.list_numbers (
    year integer NOT NULL,
    last integer NOT NULL
);


--
-- Name: local_passwords; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.local_passwords (
    instance_id uuid NOT NULL,
    username text NOT NULL,
    hash text NOT NULL
);


--
-- Name: TABLE local_passwords; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON TABLE public.local_passwords IS 'VERA keeps local accounts'' passwords here, hashed with Argon2id by login; a plugin only checks one through its context.';


--
-- Name: login_flows; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.login_flows (
    id text NOT NULL,
    instance_id uuid NOT NULL,
    return_to text NOT NULL,
    created_at timestamp with time zone NOT NULL,
    flow_data jsonb DEFAULT '{}'::jsonb NOT NULL
);


--
-- Name: mix_revisions; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.mix_revisions (
    mix_id uuid NOT NULL,
    revision integer NOT NULL,
    shares jsonb NOT NULL,
    at timestamp with time zone NOT NULL,
    label text,
    "position" integer NOT NULL,
    CONSTRAINT mix_revisions_revision_check CHECK ((revision > 0))
);


--
-- Name: mixes; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.mixes (
    id uuid DEFAULT uuidv7() NOT NULL,
    name text NOT NULL,
    is_primary boolean NOT NULL,
    archived_at timestamp with time zone,
    shares jsonb NOT NULL,
    revision integer NOT NULL,
    "position" integer NOT NULL,
    names jsonb NOT NULL,
    CONSTRAINT mixes_revision_check CHECK ((revision > 0))
);


--
-- Name: notification_tokens; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.notification_tokens (
    token_hash text NOT NULL,
    user_id uuid NOT NULL,
    hook_id uuid,
    created_at timestamp with time zone NOT NULL,
    expires_at timestamp with time zone NOT NULL,
    watchlist_id uuid,
    CONSTRAINT notification_tokens_one_focus CHECK (((hook_id IS NULL) OR (watchlist_id IS NULL)))
);


--
-- Name: outbox; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.outbox (
    id bigint NOT NULL,
    channel text NOT NULL,
    recipient text NOT NULL,
    payload jsonb NOT NULL,
    sent_at timestamp with time zone NOT NULL,
    CONSTRAINT outbox_channel_check CHECK ((channel = ANY (ARRAY['mail'::text, 'chat'::text, 'webhook'::text, 'push'::text, 'file'::text, 'account'::text])))
);


--
-- Name: TABLE outbox; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON TABLE public.outbox IS 'Messages waiting for a delivery channel.';


--
-- Name: outbox_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.outbox ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.outbox_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: password_resets; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.password_resets (
    token_hash text NOT NULL,
    user_id uuid NOT NULL,
    instance_id uuid NOT NULL,
    created_at timestamp with time zone NOT NULL,
    used_at timestamp with time zone
);


--
-- Name: TABLE password_resets; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON TABLE public.password_resets IS 'ACCESS-password-reset: a link good for an hour and once.';


--
-- Name: pending_sign_ups; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.pending_sign_ups (
    token_hash text NOT NULL,
    instance_id uuid NOT NULL,
    name text NOT NULL,
    email text NOT NULL,
    username text NOT NULL,
    password_hash text NOT NULL,
    return_to text NOT NULL,
    created_at timestamp with time zone NOT NULL,
    used_at timestamp with time zone
);


--
-- Name: TABLE pending_sign_ups; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON TABLE public.pending_sign_ups IS 'ACCESS-sign-up: an account waiting for its email; its token only as SHA-256. The password is kept hashed here until the email is verified, then moves to local_passwords.';


--
-- Name: plugin_cursors; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.plugin_cursors (
    instance_id uuid NOT NULL,
    operation text NOT NULL,
    cursor text
);


--
-- Name: plugin_implementations; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.plugin_implementations (
    id text NOT NULL,
    name text NOT NULL,
    kind text NOT NULL,
    versions jsonb NOT NULL,
    "position" integer NOT NULL,
    descriptor_id text NOT NULL,
    description text DEFAULT ''::text NOT NULL
);


--
-- Name: plugin_instances; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.plugin_instances (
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
    request_limit jsonb
);


--
-- Name: plugin_packages; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.plugin_packages (
    implementation_id text NOT NULL,
    version text NOT NULL,
    sha256 text NOT NULL,
    jar bytea NOT NULL,
    signer text
);


--
-- Name: plugin_uploads; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.plugin_uploads (
    id uuid DEFAULT uuidv7() NOT NULL,
    file_name text NOT NULL,
    uploaded_by uuid NOT NULL,
    uploaded_at timestamp with time zone NOT NULL,
    sha256 text NOT NULL,
    package jsonb NOT NULL,
    jar bytea NOT NULL
);


--
-- Name: project_member_groups; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.project_member_groups (
    project_id uuid NOT NULL,
    group_id uuid NOT NULL,
    "position" integer NOT NULL
);


--
-- Name: project_members; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.project_members (
    project_id uuid NOT NULL,
    user_id uuid NOT NULL,
    "position" integer NOT NULL
);


--
-- Name: projects; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.projects (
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
    CONSTRAINT projects_state_fields CHECK ((((acted_by IS NULL) AND (acted_at IS NULL) AND (reason IS NULL)) OR ((state = 'Approved'::text) AND (priority IS NOT NULL) AND (acted_by IS NOT NULL) AND (acted_at IS NOT NULL) AND (reason IS NULL)) OR ((state = 'Rejected'::text) AND (priority IS NULL) AND (acted_by IS NOT NULL) AND (acted_at IS NOT NULL) AND (reason IS NOT NULL))))
);


--
-- Name: property_definitions; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.property_definitions (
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
    CONSTRAINT property_definitions_visibility_check CHECK ((visibility = ANY (ARRAY['public'::text, 'staff'::text])))
);


--
-- Name: push_devices; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.push_devices (
    id uuid DEFAULT uuidv7() NOT NULL,
    user_id uuid NOT NULL,
    endpoint text NOT NULL,
    p256dh text NOT NULL,
    auth text NOT NULL,
    created_at timestamp with time zone NOT NULL
);


--
-- Name: request_custodies; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.request_custodies (
    id uuid DEFAULT uuidv7() NOT NULL,
    name text NOT NULL,
    is_fallback boolean NOT NULL,
    "position" integer NOT NULL,
    names jsonb NOT NULL,
    descriptions jsonb NOT NULL
);


--
-- Name: request_custody_groups; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.request_custody_groups (
    custody_id uuid NOT NULL,
    group_id uuid NOT NULL,
    "position" integer NOT NULL
);


--
-- Name: request_custody_members; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.request_custody_members (
    custody_id uuid NOT NULL,
    user_id uuid NOT NULL,
    "position" integer NOT NULL
);


--
-- Name: request_existing_copies; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.request_existing_copies (
    request_id uuid NOT NULL,
    "position" integer NOT NULL,
    source text NOT NULL,
    state text NOT NULL,
    link text,
    iteration_id uuid,
    seen_at timestamp with time zone NOT NULL,
    found_after_approval boolean NOT NULL,
    CONSTRAINT request_existing_copies_state_check CHECK ((state = ANY (ARRAY['CheckFailed'::text, 'NotFound'::text, 'Unmapped'::text, 'Planned'::text, 'InProgress'::text, 'Digitized'::text, 'Published'::text])))
);


--
-- Name: request_numbers; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.request_numbers
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: request_placements; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.request_placements (
    request_id uuid NOT NULL,
    custody_id uuid NOT NULL,
    "position" integer NOT NULL
);


--
-- Name: request_states; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.request_states (
    request_id uuid NOT NULL,
    document_id uuid NOT NULL,
    public_status text NOT NULL,
    is_asker boolean NOT NULL,
    CONSTRAINT request_states_public_status_check CHECK ((public_status = ANY (ARRAY['WaitingForReview'::text, 'NotAccepted'::text, 'Withdrawn'::text, 'BeingAdded'::text, 'BeingChecked'::text, 'WaitingToBeScheduled'::text, 'Scheduled'::text, 'Available'::text, 'OnHold'::text, 'NotAvailable'::text])))
);


--
-- Name: request_suggestions; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.request_suggestions (
    request_id uuid NOT NULL,
    category_id uuid NOT NULL,
    reason jsonb NOT NULL,
    classifier_id uuid NOT NULL
);


--
-- Name: requests; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.requests (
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
    CONSTRAINT requests_iteration_relation_check CHECK (((iteration_relation IS NULL) OR (iteration_relation = ANY (ARRAY['Originates'::text, 'Tracks'::text]))))
);


--
-- Name: role_grants; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.role_grants (
    role_id text NOT NULL,
    "position" integer NOT NULL,
    permission text NOT NULL,
    scope text,
    CONSTRAINT role_grants_scope_check CHECK (((scope IS NULL) OR (scope = ANY (ARRAY['custody'::text, 'project'::text, 'managed'::text, 'any'::text]))))
);


--
-- Name: roles; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.roles (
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
    CONSTRAINT roles_proposal_daily_limit_check CHECK (((proposal_daily_limit IS NULL) OR (proposal_daily_limit >= 0)))
);


--
-- Name: run_errors; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.run_errors (
    run_id uuid NOT NULL,
    iteration_id uuid,
    message text NOT NULL,
    at_item integer NOT NULL,
    "position" integer NOT NULL,
    CONSTRAINT run_errors_at_item_check CHECK ((at_item >= 0))
);


--
-- Name: run_files; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.run_files (
    id uuid DEFAULT uuidv7() NOT NULL,
    run_id uuid NOT NULL,
    name text NOT NULL,
    size bigint NOT NULL,
    type text NOT NULL,
    content bytea NOT NULL,
    CONSTRAINT run_files_size_check CHECK ((size >= 0))
);


--
-- Name: run_items; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.run_items (
    run_id uuid NOT NULL,
    iteration_id uuid NOT NULL,
    error text,
    "position" integer NOT NULL
);


--
-- Name: run_log; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.run_log (
    run_id uuid NOT NULL,
    at timestamp with time zone NOT NULL,
    text text NOT NULL,
    is_error boolean NOT NULL,
    "position" integer NOT NULL
);


--
-- Name: run_numbers; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.run_numbers
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: run_targets; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.run_targets (
    run_id uuid NOT NULL,
    "position" integer NOT NULL,
    document_id uuid NOT NULL,
    iteration_id uuid,
    request_id uuid
);


--
-- Name: runs; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.runs (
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
    CONSTRAINT runs_done_count_check CHECK ((done_count >= 0)),
    CONSTRAINT runs_item_count_check CHECK ((item_count >= 0)),
    CONSTRAINT runs_state_check CHECK ((state = ANY (ARRAY['Running'::text, 'Done'::text, 'DoneWithErrors'::text, 'Failed'::text, 'Cancelled'::text, 'Skipped'::text])))
);


--
-- Name: schedules; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.schedules (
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
    CONSTRAINT schedules_overlap_check CHECK ((overlap = ANY (ARRAY['skip'::text, 'wait'::text])))
);


--
-- Name: sessions; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.sessions (
    token_hash text NOT NULL,
    user_id uuid NOT NULL,
    instance_id uuid,
    plugin_state jsonb DEFAULT '{}'::jsonb NOT NULL,
    started_at timestamp with time zone NOT NULL,
    seen_at timestamp with time zone NOT NULL,
    renewed_at timestamp with time zone NOT NULL
);


--
-- Name: task_retention; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.task_retention (
    id integer NOT NULL,
    days integer NOT NULL,
    failed_days integer NOT NULL,
    CONSTRAINT task_retention_days_check CHECK ((days >= 7)),
    CONSTRAINT task_retention_failed_days_check CHECK ((failed_days >= 7)),
    CONSTRAINT task_retention_id_check CHECK ((id = 1))
);


--
-- Name: test_clock; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.test_clock (
    id boolean DEFAULT true NOT NULL,
    at timestamp with time zone NOT NULL,
    wall_at timestamp with time zone,
    CONSTRAINT test_clock_id_check CHECK (id)
);


--
-- Name: user_hand_roles; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.user_hand_roles (
    user_id uuid NOT NULL,
    role_id text NOT NULL,
    "position" integer NOT NULL
);


--
-- Name: user_identities; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.user_identities (
    user_id uuid NOT NULL,
    instance_id uuid NOT NULL,
    external_id text NOT NULL,
    last_login_at timestamp with time zone,
    "position" integer NOT NULL,
    claims jsonb DEFAULT '{}'::jsonb NOT NULL
);


--
-- Name: user_mapped_roles; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.user_mapped_roles (
    user_id uuid NOT NULL,
    role_id text NOT NULL,
    instance_id uuid NOT NULL,
    claim text NOT NULL,
    "position" integer NOT NULL
);


--
-- Name: user_settings; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.user_settings (
    user_id uuid NOT NULL,
    settings jsonb NOT NULL
);


--
-- Name: TABLE user_settings; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON TABLE public.user_settings IS 'Account and settings follow the signed-in person across devices.';


--
-- Name: users; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.users (
    id uuid DEFAULT uuidv7() NOT NULL,
    name text NOT NULL,
    kind text NOT NULL,
    email text,
    entry text,
    suspended_at timestamp with time zone,
    "position" integer NOT NULL,
    CONSTRAINT users_kind_check CHECK ((kind = ANY (ARRAY['person'::text, 'agent'::text])))
);


--
-- Name: watchlist_baselines; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.watchlist_baselines (
    user_id uuid NOT NULL,
    watchlist_id uuid NOT NULL,
    filter_version integer NOT NULL
);


--
-- Name: watchlist_entries; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.watchlist_entries (
    user_id uuid NOT NULL,
    watchlist_id uuid NOT NULL,
    record_id text NOT NULL,
    entered_at timestamp with time zone NOT NULL,
    baseline boolean DEFAULT false NOT NULL,
    filter_version integer DEFAULT 1 NOT NULL,
    delivered_at jsonb DEFAULT '{}'::jsonb NOT NULL,
    push_delivered_at timestamp with time zone
);


--
-- Name: watchlist_mail_windows; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.watchlist_mail_windows (
    id uuid DEFAULT uuidv7() NOT NULL,
    user_id uuid NOT NULL,
    send_at timestamp with time zone NOT NULL,
    state text NOT NULL,
    CONSTRAINT watchlist_mail_windows_state_check CHECK ((state = ANY (ARRAY['waiting'::text, 'sent'::text, 'empty'::text])))
);


--
-- Name: watchlist_memberships; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.watchlist_memberships (
    user_id uuid NOT NULL,
    watchlist_id uuid NOT NULL,
    record_id text NOT NULL
);


--
-- Name: watchlist_push_batches; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.watchlist_push_batches (
    id uuid DEFAULT uuidv7() NOT NULL,
    user_id uuid NOT NULL,
    watchlist_id uuid NOT NULL,
    first_at timestamp with time zone NOT NULL,
    send_at timestamp with time zone NOT NULL,
    state text NOT NULL,
    CONSTRAINT watchlist_push_batches_state_check CHECK ((state = ANY (ARRAY['waiting'::text, 'sent'::text, 'empty'::text])))
);


--
-- Name: watchlist_viewers; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.watchlist_viewers (
    user_id uuid NOT NULL,
    watchlist_id uuid NOT NULL,
    seen_at timestamp with time zone,
    "position" integer NOT NULL,
    push boolean DEFAULT true NOT NULL,
    push_since timestamp with time zone,
    channels jsonb DEFAULT '{}'::jsonb NOT NULL,
    confirmed_filter text
);


--
-- Name: watchlists; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.watchlists (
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
    names jsonb NOT NULL
);


--
-- Name: archived_intention_snapshots archived_intention_snapshots_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.archived_intention_snapshots
    ADD CONSTRAINT archived_intention_snapshots_pkey PRIMARY KEY (intention_id);


--
-- Name: audit_outbox audit_outbox_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.audit_outbox
    ADD CONSTRAINT audit_outbox_pkey PRIMARY KEY (id);


--
-- Name: batches batches_number_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.batches
    ADD CONSTRAINT batches_number_key UNIQUE (number);


--
-- Name: batches batches_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.batches
    ADD CONSTRAINT batches_pkey PRIMARY KEY (id);


--
-- Name: catalog_mirror_keys catalog_mirror_keys_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.catalog_mirror_keys
    ADD CONSTRAINT catalog_mirror_keys_pkey PRIMARY KEY (instance_id, catalog_id, kind, "position");


--
-- Name: catalog_mirror catalog_mirror_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.catalog_mirror
    ADD CONSTRAINT catalog_mirror_pkey PRIMARY KEY (instance_id, catalog_id);


--
-- Name: catalog_mirror_sync catalog_mirror_sync_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.catalog_mirror_sync
    ADD CONSTRAINT catalog_mirror_sync_pkey PRIMARY KEY (instance_id);


--
-- Name: categories categories_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.categories
    ADD CONSTRAINT categories_pkey PRIMARY KEY (id);


--
-- Name: category_members category_members_category_id_position_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.category_members
    ADD CONSTRAINT category_members_category_id_position_key UNIQUE (category_id, "position");


--
-- Name: category_members category_members_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.category_members
    ADD CONSTRAINT category_members_pkey PRIMARY KEY (category_id, user_id);


--
-- Name: databasechangeloglock databasechangeloglock_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.databasechangeloglock
    ADD CONSTRAINT databasechangeloglock_pkey PRIMARY KEY (id);


--
-- Name: deleted_property_keys deleted_property_keys_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.deleted_property_keys
    ADD CONSTRAINT deleted_property_keys_pkey PRIMARY KEY (key);


--
-- Name: digitization_lists digitization_lists_number_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.digitization_lists
    ADD CONSTRAINT digitization_lists_number_key UNIQUE (number);


--
-- Name: digitization_lists digitization_lists_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.digitization_lists
    ADD CONSTRAINT digitization_lists_pkey PRIMARY KEY (id);


--
-- Name: document_page_sources document_page_sources_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.document_page_sources
    ADD CONSTRAINT document_page_sources_pkey PRIMARY KEY (document_id, "position");


--
-- Name: document_property_sources document_property_sources_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.document_property_sources
    ADD CONSTRAINT document_property_sources_pkey PRIMARY KEY (document_id, key, "position");


--
-- Name: document_property_values document_property_values_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.document_property_values
    ADD CONSTRAINT document_property_values_pkey PRIMARY KEY (document_id, key, ordinal);


--
-- Name: document_registry_records document_registry_records_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.document_registry_records
    ADD CONSTRAINT document_registry_records_pkey PRIMARY KEY (document_id, "position");


--
-- Name: document_states document_states_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.document_states
    ADD CONSTRAINT document_states_pkey PRIMARY KEY (document_id);


--
-- Name: documents documents_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.documents
    ADD CONSTRAINT documents_pkey PRIMARY KEY (id);


--
-- Name: events events_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.events
    ADD CONSTRAINT events_pkey PRIMARY KEY (id);


--
-- Name: group_categories group_categories_group_id_position_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.group_categories
    ADD CONSTRAINT group_categories_group_id_position_key UNIQUE (group_id, "position");


--
-- Name: group_categories group_categories_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.group_categories
    ADD CONSTRAINT group_categories_pkey PRIMARY KEY (group_id, category_id);


--
-- Name: group_members group_members_group_id_position_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.group_members
    ADD CONSTRAINT group_members_group_id_position_key UNIQUE (group_id, "position");


--
-- Name: group_members group_members_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.group_members
    ADD CONSTRAINT group_members_pkey PRIMARY KEY (group_id, user_id);


--
-- Name: groups groups_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.groups
    ADD CONSTRAINT groups_pkey PRIMARY KEY (id);


--
-- Name: hook_attempts hook_attempts_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.hook_attempts
    ADD CONSTRAINT hook_attempts_pkey PRIMARY KEY (id);


--
-- Name: hook_deliveries hook_deliveries_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.hook_deliveries
    ADD CONSTRAINT hook_deliveries_pkey PRIMARY KEY (id);


--
-- Name: hook_events hook_events_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.hook_events
    ADD CONSTRAINT hook_events_pkey PRIMARY KEY (id);


--
-- Name: hooks hooks_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.hooks
    ADD CONSTRAINT hooks_pkey PRIMARY KEY (id);


--
-- Name: intention_templates intention_templates_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.intention_templates
    ADD CONSTRAINT intention_templates_pkey PRIMARY KEY (id);


--
-- Name: intentions intentions_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.intentions
    ADD CONSTRAINT intentions_pkey PRIMARY KEY (id);


--
-- Name: iteration_defects iteration_defects_iteration_id_key_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.iteration_defects
    ADD CONSTRAINT iteration_defects_iteration_id_key_key UNIQUE (iteration_id, key);


--
-- Name: iteration_defects iteration_defects_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.iteration_defects
    ADD CONSTRAINT iteration_defects_pkey PRIMARY KEY (iteration_id, "position");


--
-- Name: iteration_links iteration_links_iteration_id_id_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.iteration_links
    ADD CONSTRAINT iteration_links_iteration_id_id_key UNIQUE (iteration_id, id);


--
-- Name: iteration_links iteration_links_iteration_id_url_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.iteration_links
    ADD CONSTRAINT iteration_links_iteration_id_url_key UNIQUE (iteration_id, url);


--
-- Name: iteration_links iteration_links_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.iteration_links
    ADD CONSTRAINT iteration_links_pkey PRIMARY KEY (iteration_id, "position");


--
-- Name: iteration_property_sources iteration_property_sources_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.iteration_property_sources
    ADD CONSTRAINT iteration_property_sources_pkey PRIMARY KEY (iteration_id, key, "position");


--
-- Name: iteration_states iteration_states_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.iteration_states
    ADD CONSTRAINT iteration_states_pkey PRIMARY KEY (iteration_id);


--
-- Name: iteration_verdicts iteration_verdicts_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.iteration_verdicts
    ADD CONSTRAINT iteration_verdicts_pkey PRIMARY KEY (iteration_id, "position");


--
-- Name: iterations iterations_document_id_attempt_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.iterations
    ADD CONSTRAINT iterations_document_id_attempt_key UNIQUE (document_id, attempt);


--
-- Name: iterations iterations_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.iterations
    ADD CONSTRAINT iterations_pkey PRIMARY KEY (id);


--
-- Name: jobs jobs_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.jobs
    ADD CONSTRAINT jobs_pkey PRIMARY KEY (id);


--
-- Name: list_numbers list_numbers_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.list_numbers
    ADD CONSTRAINT list_numbers_pkey PRIMARY KEY (year);


--
-- Name: local_passwords local_passwords_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.local_passwords
    ADD CONSTRAINT local_passwords_pkey PRIMARY KEY (instance_id, username);


--
-- Name: login_flows login_flows_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.login_flows
    ADD CONSTRAINT login_flows_pkey PRIMARY KEY (id);


--
-- Name: mix_revisions mix_revisions_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.mix_revisions
    ADD CONSTRAINT mix_revisions_pkey PRIMARY KEY (mix_id, revision);


--
-- Name: mixes mixes_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.mixes
    ADD CONSTRAINT mixes_pkey PRIMARY KEY (id);


--
-- Name: notification_tokens notification_tokens_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.notification_tokens
    ADD CONSTRAINT notification_tokens_pkey PRIMARY KEY (token_hash);


--
-- Name: outbox outbox_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.outbox
    ADD CONSTRAINT outbox_pkey PRIMARY KEY (id);


--
-- Name: password_resets password_resets_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.password_resets
    ADD CONSTRAINT password_resets_pkey PRIMARY KEY (token_hash);


--
-- Name: pending_sign_ups pending_sign_ups_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pending_sign_ups
    ADD CONSTRAINT pending_sign_ups_pkey PRIMARY KEY (token_hash);


--
-- Name: plugin_cursors plugin_cursors_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.plugin_cursors
    ADD CONSTRAINT plugin_cursors_pkey PRIMARY KEY (instance_id, operation);


--
-- Name: plugin_implementations plugin_implementations_descriptor_id_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.plugin_implementations
    ADD CONSTRAINT plugin_implementations_descriptor_id_key UNIQUE (descriptor_id);


--
-- Name: plugin_implementations plugin_implementations_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.plugin_implementations
    ADD CONSTRAINT plugin_implementations_pkey PRIMARY KEY (id);


--
-- Name: plugin_instances plugin_instances_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.plugin_instances
    ADD CONSTRAINT plugin_instances_pkey PRIMARY KEY (id);


--
-- Name: plugin_packages plugin_packages_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.plugin_packages
    ADD CONSTRAINT plugin_packages_pkey PRIMARY KEY (implementation_id, version);


--
-- Name: plugin_packages plugin_packages_sha256_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.plugin_packages
    ADD CONSTRAINT plugin_packages_sha256_key UNIQUE (sha256);


--
-- Name: plugin_uploads plugin_uploads_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.plugin_uploads
    ADD CONSTRAINT plugin_uploads_pkey PRIMARY KEY (id);


--
-- Name: project_member_groups project_member_groups_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.project_member_groups
    ADD CONSTRAINT project_member_groups_pkey PRIMARY KEY (project_id, group_id);


--
-- Name: project_member_groups project_member_groups_project_id_position_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.project_member_groups
    ADD CONSTRAINT project_member_groups_project_id_position_key UNIQUE (project_id, "position");


--
-- Name: project_members project_members_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.project_members
    ADD CONSTRAINT project_members_pkey PRIMARY KEY (project_id, user_id);


--
-- Name: project_members project_members_project_id_position_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.project_members
    ADD CONSTRAINT project_members_project_id_position_key UNIQUE (project_id, "position");


--
-- Name: projects projects_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.projects
    ADD CONSTRAINT projects_pkey PRIMARY KEY (id);


--
-- Name: property_definitions property_definitions_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.property_definitions
    ADD CONSTRAINT property_definitions_pkey PRIMARY KEY (key);


--
-- Name: push_devices push_devices_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.push_devices
    ADD CONSTRAINT push_devices_pkey PRIMARY KEY (id);


--
-- Name: push_devices push_devices_user_id_endpoint_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.push_devices
    ADD CONSTRAINT push_devices_user_id_endpoint_key UNIQUE (user_id, endpoint);


--
-- Name: request_custodies request_custodies_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.request_custodies
    ADD CONSTRAINT request_custodies_pkey PRIMARY KEY (id);


--
-- Name: request_custody_groups request_custody_groups_custody_id_position_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.request_custody_groups
    ADD CONSTRAINT request_custody_groups_custody_id_position_key UNIQUE (custody_id, "position");


--
-- Name: request_custody_groups request_custody_groups_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.request_custody_groups
    ADD CONSTRAINT request_custody_groups_pkey PRIMARY KEY (custody_id, group_id);


--
-- Name: request_custody_members request_custody_members_custody_id_position_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.request_custody_members
    ADD CONSTRAINT request_custody_members_custody_id_position_key UNIQUE (custody_id, "position");


--
-- Name: request_custody_members request_custody_members_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.request_custody_members
    ADD CONSTRAINT request_custody_members_pkey PRIMARY KEY (custody_id, user_id);


--
-- Name: request_existing_copies request_existing_copies_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.request_existing_copies
    ADD CONSTRAINT request_existing_copies_pkey PRIMARY KEY (request_id, "position");


--
-- Name: request_placements request_placements_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.request_placements
    ADD CONSTRAINT request_placements_pkey PRIMARY KEY (request_id, custody_id);


--
-- Name: request_placements request_placements_request_id_position_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.request_placements
    ADD CONSTRAINT request_placements_request_id_position_key UNIQUE (request_id, "position");


--
-- Name: request_states request_states_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.request_states
    ADD CONSTRAINT request_states_pkey PRIMARY KEY (request_id);


--
-- Name: request_suggestions request_suggestions_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.request_suggestions
    ADD CONSTRAINT request_suggestions_pkey PRIMARY KEY (request_id);


--
-- Name: requests requests_number_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.requests
    ADD CONSTRAINT requests_number_key UNIQUE (number);


--
-- Name: requests requests_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.requests
    ADD CONSTRAINT requests_pkey PRIMARY KEY (id);


--
-- Name: role_grants role_grants_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.role_grants
    ADD CONSTRAINT role_grants_pkey PRIMARY KEY (role_id, "position");


--
-- Name: roles roles_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.roles
    ADD CONSTRAINT roles_pkey PRIMARY KEY (id);


--
-- Name: run_errors run_errors_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.run_errors
    ADD CONSTRAINT run_errors_pkey PRIMARY KEY (run_id, "position");


--
-- Name: run_files run_files_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.run_files
    ADD CONSTRAINT run_files_pkey PRIMARY KEY (id);


--
-- Name: run_items run_items_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.run_items
    ADD CONSTRAINT run_items_pkey PRIMARY KEY (run_id, "position");


--
-- Name: run_log run_log_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.run_log
    ADD CONSTRAINT run_log_pkey PRIMARY KEY (run_id, "position");


--
-- Name: run_targets run_targets_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.run_targets
    ADD CONSTRAINT run_targets_pkey PRIMARY KEY (run_id, "position");


--
-- Name: runs runs_number_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.runs
    ADD CONSTRAINT runs_number_key UNIQUE (number);


--
-- Name: runs runs_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.runs
    ADD CONSTRAINT runs_pkey PRIMARY KEY (id);


--
-- Name: schedules schedules_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.schedules
    ADD CONSTRAINT schedules_pkey PRIMARY KEY (id);


--
-- Name: sessions sessions_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.sessions
    ADD CONSTRAINT sessions_pkey PRIMARY KEY (token_hash);


--
-- Name: task_retention task_retention_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.task_retention
    ADD CONSTRAINT task_retention_pkey PRIMARY KEY (id);


--
-- Name: test_clock test_clock_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.test_clock
    ADD CONSTRAINT test_clock_pkey PRIMARY KEY (id);


--
-- Name: user_hand_roles user_hand_roles_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_hand_roles
    ADD CONSTRAINT user_hand_roles_pkey PRIMARY KEY (user_id, role_id);


--
-- Name: user_hand_roles user_hand_roles_user_id_position_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_hand_roles
    ADD CONSTRAINT user_hand_roles_user_id_position_key UNIQUE (user_id, "position");


--
-- Name: user_identities user_identities_instance_id_external_id_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_identities
    ADD CONSTRAINT user_identities_instance_id_external_id_key UNIQUE (instance_id, external_id);


--
-- Name: user_identities user_identities_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_identities
    ADD CONSTRAINT user_identities_pkey PRIMARY KEY (user_id, instance_id, external_id);


--
-- Name: user_identities user_identities_user_id_position_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_identities
    ADD CONSTRAINT user_identities_user_id_position_key UNIQUE (user_id, "position");


--
-- Name: user_mapped_roles user_mapped_roles_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_mapped_roles
    ADD CONSTRAINT user_mapped_roles_pkey PRIMARY KEY (user_id, "position");


--
-- Name: user_settings user_settings_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_settings
    ADD CONSTRAINT user_settings_pkey PRIMARY KEY (user_id);


--
-- Name: users users_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.users
    ADD CONSTRAINT users_pkey PRIMARY KEY (id);


--
-- Name: watchlist_baselines watchlist_baselines_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.watchlist_baselines
    ADD CONSTRAINT watchlist_baselines_pkey PRIMARY KEY (user_id, watchlist_id, filter_version);


--
-- Name: watchlist_entries watchlist_entries_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.watchlist_entries
    ADD CONSTRAINT watchlist_entries_pkey PRIMARY KEY (user_id, watchlist_id, record_id, entered_at);


--
-- Name: watchlist_mail_windows watchlist_mail_windows_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.watchlist_mail_windows
    ADD CONSTRAINT watchlist_mail_windows_pkey PRIMARY KEY (id);


--
-- Name: watchlist_mail_windows watchlist_mail_windows_user_id_send_at_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.watchlist_mail_windows
    ADD CONSTRAINT watchlist_mail_windows_user_id_send_at_key UNIQUE (user_id, send_at);


--
-- Name: watchlist_memberships watchlist_memberships_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.watchlist_memberships
    ADD CONSTRAINT watchlist_memberships_pkey PRIMARY KEY (user_id, watchlist_id, record_id);


--
-- Name: watchlist_push_batches watchlist_push_batches_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.watchlist_push_batches
    ADD CONSTRAINT watchlist_push_batches_pkey PRIMARY KEY (id);


--
-- Name: watchlist_viewers watchlist_viewers_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.watchlist_viewers
    ADD CONSTRAINT watchlist_viewers_pkey PRIMARY KEY (user_id, watchlist_id);


--
-- Name: watchlists watchlists_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.watchlists
    ADD CONSTRAINT watchlists_pkey PRIMARY KEY (id);


--
-- Name: catalog_mirror_catalog_id_trgm; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX catalog_mirror_catalog_id_trgm ON public.catalog_mirror USING gin (catalog_id public.gin_trgm_ops);


--
-- Name: catalog_mirror_keys_lookup; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX catalog_mirror_keys_lookup ON public.catalog_mirror_keys USING btree (kind, normalized);


--
-- Name: catalog_mirror_position; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX catalog_mirror_position ON public.catalog_mirror USING btree (instance_id, "position");


--
-- Name: catalog_mirror_title_trgm; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX catalog_mirror_title_trgm ON public.catalog_mirror USING gin (title public.gin_trgm_ops);


--
-- Name: document_property_values_key_text; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX document_property_values_key_text ON public.document_property_values USING btree (key, text_value);


--
-- Name: documents_catalog_id_trgm; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX documents_catalog_id_trgm ON public.documents USING gin (catalog_id public.gin_trgm_ops);


--
-- Name: documents_catalog_unit_key; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX documents_catalog_unit_key ON public.documents USING btree (catalog_id, unit_value) NULLS NOT DISTINCT;


--
-- Name: documents_shelf_mark_trgm; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX documents_shelf_mark_trgm ON public.documents USING gin (shelf_mark public.gin_trgm_ops);


--
-- Name: documents_title_trgm; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX documents_title_trgm ON public.documents USING gin (title public.gin_trgm_ops);


--
-- Name: documents_unit_value_trgm; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX documents_unit_value_trgm ON public.documents USING gin (unit_value public.gin_trgm_ops);


--
-- Name: events_correlation; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX events_correlation ON public.events USING btree (correlation_id);


--
-- Name: events_subject; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX events_subject ON public.events USING btree (subject_kind, subject_id, at);


--
-- Name: hook_deliveries_hook; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX hook_deliveries_hook ON public.hook_deliveries USING btree (hook_id, state);


--
-- Name: hook_events_subject; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX hook_events_subject ON public.hook_events USING btree (subject_kind, subject_id, occurred_at);


--
-- Name: hook_events_unmatched; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX hook_events_unmatched ON public.hook_events USING btree (occurred_at, id) WHERE (matched_at IS NULL);


--
-- Name: iterations_document; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX iterations_document ON public.iterations USING btree (document_id);


--
-- Name: jobs_due; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX jobs_due ON public.jobs USING btree (state, due_at);


--
-- Name: request_custodies_one_fallback; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX request_custodies_one_fallback ON public.request_custodies USING btree (is_fallback) WHERE is_fallback;


--
-- Name: requests_batch; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX requests_batch ON public.requests USING btree (batch_id);


--
-- Name: requests_document; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX requests_document ON public.requests USING btree (document_id);


--
-- Name: requests_requester; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX requests_requester ON public.requests USING btree (requester_id);


--
-- Name: run_files_run_id_idx; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX run_files_run_id_idx ON public.run_files USING btree (run_id);


--
-- Name: run_targets_document_idx; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX run_targets_document_idx ON public.run_targets USING btree (document_id);


--
-- Name: runs_started_at_idx; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX runs_started_at_idx ON public.runs USING btree (started_at DESC);


--
-- Name: runs_state_idx; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX runs_state_idx ON public.runs USING btree (state);


--
-- Name: sessions_user; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX sessions_user ON public.sessions USING btree (user_id);


--
-- Name: watchlist_entries_unseen; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX watchlist_entries_unseen ON public.watchlist_entries USING btree (user_id, watchlist_id, entered_at) WHERE (baseline = false);


--
-- Name: watchlist_mail_windows_due; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX watchlist_mail_windows_due ON public.watchlist_mail_windows USING btree (send_at) WHERE (state = 'waiting'::text);


--
-- Name: watchlist_push_batches_due; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX watchlist_push_batches_due ON public.watchlist_push_batches USING btree (send_at) WHERE (state = 'waiting'::text);


--
-- Name: watchlists_owner; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX watchlists_owner ON public.watchlists USING btree (owner_id, "position");


--
-- Name: archived_intention_snapshots archived_intention_snapshots_intention_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.archived_intention_snapshots
    ADD CONSTRAINT archived_intention_snapshots_intention_id_fkey FOREIGN KEY (intention_id) REFERENCES public.intentions(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: batches batches_submitted_by_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.batches
    ADD CONSTRAINT batches_submitted_by_fkey FOREIGN KEY (submitted_by) REFERENCES public.users(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: catalog_mirror catalog_mirror_instance_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.catalog_mirror
    ADD CONSTRAINT catalog_mirror_instance_id_fkey FOREIGN KEY (instance_id) REFERENCES public.plugin_instances(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: catalog_mirror_keys catalog_mirror_keys_instance_id_catalog_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.catalog_mirror_keys
    ADD CONSTRAINT catalog_mirror_keys_instance_id_catalog_id_fkey FOREIGN KEY (instance_id, catalog_id) REFERENCES public.catalog_mirror(instance_id, catalog_id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: catalog_mirror_sync catalog_mirror_sync_instance_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.catalog_mirror_sync
    ADD CONSTRAINT catalog_mirror_sync_instance_id_fkey FOREIGN KEY (instance_id) REFERENCES public.plugin_instances(id) ON DELETE CASCADE;


--
-- Name: categories categories_parent_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.categories
    ADD CONSTRAINT categories_parent_id_fkey FOREIGN KEY (parent_id) REFERENCES public.categories(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: category_members category_members_category_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.category_members
    ADD CONSTRAINT category_members_category_id_fkey FOREIGN KEY (category_id) REFERENCES public.categories(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: category_members category_members_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.category_members
    ADD CONSTRAINT category_members_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: digitization_lists digitization_lists_created_by_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.digitization_lists
    ADD CONSTRAINT digitization_lists_created_by_fkey FOREIGN KEY (created_by) REFERENCES public.users(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: digitization_lists digitization_lists_done_actor_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.digitization_lists
    ADD CONSTRAINT digitization_lists_done_actor_id_fkey FOREIGN KEY (done_actor_id) REFERENCES public.users(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: document_page_sources document_page_sources_document_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.document_page_sources
    ADD CONSTRAINT document_page_sources_document_id_fkey FOREIGN KEY (document_id) REFERENCES public.documents(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: document_page_sources document_page_sources_set_by_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.document_page_sources
    ADD CONSTRAINT document_page_sources_set_by_fkey FOREIGN KEY (set_by) REFERENCES public.users(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: document_property_sources document_property_sources_document_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.document_property_sources
    ADD CONSTRAINT document_property_sources_document_id_fkey FOREIGN KEY (document_id) REFERENCES public.documents(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: document_property_sources document_property_sources_set_by_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.document_property_sources
    ADD CONSTRAINT document_property_sources_set_by_fkey FOREIGN KEY (set_by) REFERENCES public.users(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: document_property_values document_property_values_document_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.document_property_values
    ADD CONSTRAINT document_property_values_document_id_fkey FOREIGN KEY (document_id) REFERENCES public.documents(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: document_registry_records document_registry_records_document_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.document_registry_records
    ADD CONSTRAINT document_registry_records_document_id_fkey FOREIGN KEY (document_id) REFERENCES public.documents(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: document_states document_states_batch_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.document_states
    ADD CONSTRAINT document_states_batch_id_fkey FOREIGN KEY (batch_id) REFERENCES public.batches(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: document_states document_states_current_iteration_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.document_states
    ADD CONSTRAINT document_states_current_iteration_id_fkey FOREIGN KEY (current_iteration_id) REFERENCES public.iterations(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: document_states document_states_document_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.document_states
    ADD CONSTRAINT document_states_document_id_fkey FOREIGN KEY (document_id) REFERENCES public.documents(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: document_states document_states_project_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.document_states
    ADD CONSTRAINT document_states_project_id_fkey FOREIGN KEY (project_id) REFERENCES public.projects(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: group_categories group_categories_category_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.group_categories
    ADD CONSTRAINT group_categories_category_id_fkey FOREIGN KEY (category_id) REFERENCES public.categories(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: group_categories group_categories_group_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.group_categories
    ADD CONSTRAINT group_categories_group_id_fkey FOREIGN KEY (group_id) REFERENCES public.groups(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: group_members group_members_group_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.group_members
    ADD CONSTRAINT group_members_group_id_fkey FOREIGN KEY (group_id) REFERENCES public.groups(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: group_members group_members_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.group_members
    ADD CONSTRAINT group_members_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: hook_attempts hook_attempts_delivery_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.hook_attempts
    ADD CONSTRAINT hook_attempts_delivery_id_fkey FOREIGN KEY (delivery_id) REFERENCES public.hook_deliveries(id) ON DELETE CASCADE;


--
-- Name: hooks hooks_channel_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.hooks
    ADD CONSTRAINT hooks_channel_id_fkey FOREIGN KEY (channel_id) REFERENCES public.plugin_instances(id);


--
-- Name: hooks hooks_created_by_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.hooks
    ADD CONSTRAINT hooks_created_by_fkey FOREIGN KEY (created_by) REFERENCES public.users(id);


--
-- Name: hooks hooks_export_profile_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.hooks
    ADD CONSTRAINT hooks_export_profile_id_fkey FOREIGN KEY (export_profile_id) REFERENCES public.plugin_instances(id);


--
-- Name: intention_templates intention_templates_created_by_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.intention_templates
    ADD CONSTRAINT intention_templates_created_by_fkey FOREIGN KEY (created_by) REFERENCES public.users(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: intention_templates intention_templates_distribution_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.intention_templates
    ADD CONSTRAINT intention_templates_distribution_id_fkey FOREIGN KEY (distribution_id) REFERENCES public.mixes(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: intention_templates intention_templates_distribution_id_mix_revision_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.intention_templates
    ADD CONSTRAINT intention_templates_distribution_id_mix_revision_fkey FOREIGN KEY (distribution_id, mix_revision) REFERENCES public.mix_revisions(mix_id, revision) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: intention_templates intention_templates_funding_project_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.intention_templates
    ADD CONSTRAINT intention_templates_funding_project_id_fkey FOREIGN KEY (funding_project_id) REFERENCES public.projects(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: intention_templates intention_templates_scope_category_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.intention_templates
    ADD CONSTRAINT intention_templates_scope_category_id_fkey FOREIGN KEY (scope_category_id) REFERENCES public.categories(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: intentions intentions_archived_actor_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.intentions
    ADD CONSTRAINT intentions_archived_actor_user_id_fkey FOREIGN KEY (archived_actor_user_id) REFERENCES public.users(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: intentions intentions_distribution_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.intentions
    ADD CONSTRAINT intentions_distribution_id_fkey FOREIGN KEY (distribution_id) REFERENCES public.mixes(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: intentions intentions_distribution_id_mix_revision_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.intentions
    ADD CONSTRAINT intentions_distribution_id_mix_revision_fkey FOREIGN KEY (distribution_id, mix_revision) REFERENCES public.mix_revisions(mix_id, revision) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: intentions intentions_funding_project_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.intentions
    ADD CONSTRAINT intentions_funding_project_id_fkey FOREIGN KEY (funding_project_id) REFERENCES public.projects(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: intentions intentions_project_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.intentions
    ADD CONSTRAINT intentions_project_id_fkey FOREIGN KEY (project_id) REFERENCES public.projects(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: intentions intentions_scope_category_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.intentions
    ADD CONSTRAINT intentions_scope_category_id_fkey FOREIGN KEY (scope_category_id) REFERENCES public.categories(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: intentions intentions_template_fk; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.intentions
    ADD CONSTRAINT intentions_template_fk FOREIGN KEY (template_id) REFERENCES public.intention_templates(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: iteration_defects iteration_defects_iteration_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.iteration_defects
    ADD CONSTRAINT iteration_defects_iteration_id_fkey FOREIGN KEY (iteration_id) REFERENCES public.iterations(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: iteration_links iteration_links_iteration_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.iteration_links
    ADD CONSTRAINT iteration_links_iteration_id_fkey FOREIGN KEY (iteration_id) REFERENCES public.iterations(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: iteration_links iteration_links_set_by_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.iteration_links
    ADD CONSTRAINT iteration_links_set_by_fkey FOREIGN KEY (set_by) REFERENCES public.users(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: iteration_property_sources iteration_property_sources_iteration_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.iteration_property_sources
    ADD CONSTRAINT iteration_property_sources_iteration_id_fkey FOREIGN KEY (iteration_id) REFERENCES public.iterations(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: iteration_property_sources iteration_property_sources_set_by_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.iteration_property_sources
    ADD CONSTRAINT iteration_property_sources_set_by_fkey FOREIGN KEY (set_by) REFERENCES public.users(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: iteration_states iteration_states_document_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.iteration_states
    ADD CONSTRAINT iteration_states_document_id_fkey FOREIGN KEY (document_id) REFERENCES public.documents(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: iteration_states iteration_states_iteration_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.iteration_states
    ADD CONSTRAINT iteration_states_iteration_id_fkey FOREIGN KEY (iteration_id) REFERENCES public.iterations(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: iteration_verdicts iteration_verdicts_actor_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.iteration_verdicts
    ADD CONSTRAINT iteration_verdicts_actor_id_fkey FOREIGN KEY (actor_id) REFERENCES public.users(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: iteration_verdicts iteration_verdicts_iteration_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.iteration_verdicts
    ADD CONSTRAINT iteration_verdicts_iteration_id_fkey FOREIGN KEY (iteration_id) REFERENCES public.iterations(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: iterations iterations_cancellation_actor_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.iterations
    ADD CONSTRAINT iterations_cancellation_actor_id_fkey FOREIGN KEY (cancellation_actor_id) REFERENCES public.users(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: iterations iterations_category_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.iterations
    ADD CONSTRAINT iterations_category_id_fkey FOREIGN KEY (category_id) REFERENCES public.categories(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: iterations iterations_document_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.iterations
    ADD CONSTRAINT iterations_document_id_fkey FOREIGN KEY (document_id) REFERENCES public.documents(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: iterations iterations_list_fk; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.iterations
    ADD CONSTRAINT iterations_list_fk FOREIGN KEY (list_id) REFERENCES public.digitization_lists(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: iterations iterations_override_actor_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.iterations
    ADD CONSTRAINT iterations_override_actor_id_fkey FOREIGN KEY (override_actor_id) REFERENCES public.users(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: iterations iterations_project_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.iterations
    ADD CONSTRAINT iterations_project_id_fkey FOREIGN KEY (project_id) REFERENCES public.projects(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: iterations iterations_request_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.iterations
    ADD CONSTRAINT iterations_request_id_fkey FOREIGN KEY (request_id) REFERENCES public.requests(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: mix_revisions mix_revisions_mix_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.mix_revisions
    ADD CONSTRAINT mix_revisions_mix_id_fkey FOREIGN KEY (mix_id) REFERENCES public.mixes(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: notification_tokens notification_tokens_hook_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.notification_tokens
    ADD CONSTRAINT notification_tokens_hook_id_fkey FOREIGN KEY (hook_id) REFERENCES public.hooks(id) ON DELETE CASCADE;


--
-- Name: notification_tokens notification_tokens_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.notification_tokens
    ADD CONSTRAINT notification_tokens_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: notification_tokens notification_tokens_watchlist_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.notification_tokens
    ADD CONSTRAINT notification_tokens_watchlist_id_fkey FOREIGN KEY (watchlist_id) REFERENCES public.watchlists(id) ON DELETE CASCADE;


--
-- Name: password_resets password_resets_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.password_resets
    ADD CONSTRAINT password_resets_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: plugin_cursors plugin_cursors_instance_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.plugin_cursors
    ADD CONSTRAINT plugin_cursors_instance_id_fkey FOREIGN KEY (instance_id) REFERENCES public.plugin_instances(id) ON DELETE CASCADE DEFERRABLE INITIALLY DEFERRED;


--
-- Name: plugin_instances plugin_instances_created_by_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.plugin_instances
    ADD CONSTRAINT plugin_instances_created_by_fkey FOREIGN KEY (created_by) REFERENCES public.users(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: plugin_instances plugin_instances_implementation_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.plugin_instances
    ADD CONSTRAINT plugin_instances_implementation_id_fkey FOREIGN KEY (implementation_id) REFERENCES public.plugin_implementations(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: plugin_packages plugin_packages_implementation_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.plugin_packages
    ADD CONSTRAINT plugin_packages_implementation_id_fkey FOREIGN KEY (implementation_id) REFERENCES public.plugin_implementations(id);


--
-- Name: plugin_uploads plugin_uploads_uploaded_by_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.plugin_uploads
    ADD CONSTRAINT plugin_uploads_uploaded_by_fkey FOREIGN KEY (uploaded_by) REFERENCES public.users(id);


--
-- Name: project_member_groups project_member_groups_group_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.project_member_groups
    ADD CONSTRAINT project_member_groups_group_id_fkey FOREIGN KEY (group_id) REFERENCES public.groups(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: project_member_groups project_member_groups_project_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.project_member_groups
    ADD CONSTRAINT project_member_groups_project_id_fkey FOREIGN KEY (project_id) REFERENCES public.projects(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: project_members project_members_project_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.project_members
    ADD CONSTRAINT project_members_project_id_fkey FOREIGN KEY (project_id) REFERENCES public.projects(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: project_members project_members_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.project_members
    ADD CONSTRAINT project_members_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: projects projects_acted_by_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.projects
    ADD CONSTRAINT projects_acted_by_fkey FOREIGN KEY (acted_by) REFERENCES public.users(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: projects projects_manager_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.projects
    ADD CONSTRAINT projects_manager_id_fkey FOREIGN KEY (manager_id) REFERENCES public.users(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: push_devices push_devices_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.push_devices
    ADD CONSTRAINT push_devices_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: request_custody_groups request_custody_groups_custody_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.request_custody_groups
    ADD CONSTRAINT request_custody_groups_custody_id_fkey FOREIGN KEY (custody_id) REFERENCES public.request_custodies(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: request_custody_groups request_custody_groups_group_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.request_custody_groups
    ADD CONSTRAINT request_custody_groups_group_id_fkey FOREIGN KEY (group_id) REFERENCES public.groups(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: request_custody_members request_custody_members_custody_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.request_custody_members
    ADD CONSTRAINT request_custody_members_custody_id_fkey FOREIGN KEY (custody_id) REFERENCES public.request_custodies(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: request_custody_members request_custody_members_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.request_custody_members
    ADD CONSTRAINT request_custody_members_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: request_existing_copies request_existing_copies_request_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.request_existing_copies
    ADD CONSTRAINT request_existing_copies_request_id_fkey FOREIGN KEY (request_id) REFERENCES public.requests(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: request_placements request_placements_custody_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.request_placements
    ADD CONSTRAINT request_placements_custody_id_fkey FOREIGN KEY (custody_id) REFERENCES public.request_custodies(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: request_placements request_placements_request_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.request_placements
    ADD CONSTRAINT request_placements_request_id_fkey FOREIGN KEY (request_id) REFERENCES public.requests(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: request_states request_states_document_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.request_states
    ADD CONSTRAINT request_states_document_id_fkey FOREIGN KEY (document_id) REFERENCES public.documents(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: request_states request_states_request_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.request_states
    ADD CONSTRAINT request_states_request_id_fkey FOREIGN KEY (request_id) REFERENCES public.requests(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: request_suggestions request_suggestions_category_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.request_suggestions
    ADD CONSTRAINT request_suggestions_category_id_fkey FOREIGN KEY (category_id) REFERENCES public.categories(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: request_suggestions request_suggestions_classifier_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.request_suggestions
    ADD CONSTRAINT request_suggestions_classifier_id_fkey FOREIGN KEY (classifier_id) REFERENCES public.plugin_instances(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: request_suggestions request_suggestions_request_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.request_suggestions
    ADD CONSTRAINT request_suggestions_request_id_fkey FOREIGN KEY (request_id) REFERENCES public.requests(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: requests requests_batch_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.requests
    ADD CONSTRAINT requests_batch_id_fkey FOREIGN KEY (batch_id) REFERENCES public.batches(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: requests requests_decline_actor_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.requests
    ADD CONSTRAINT requests_decline_actor_id_fkey FOREIGN KEY (decline_actor_id) REFERENCES public.users(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: requests requests_document_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.requests
    ADD CONSTRAINT requests_document_id_fkey FOREIGN KEY (document_id) REFERENCES public.documents(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: requests requests_iteration_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.requests
    ADD CONSTRAINT requests_iteration_id_fkey FOREIGN KEY (iteration_id) REFERENCES public.iterations(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: requests requests_project_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.requests
    ADD CONSTRAINT requests_project_id_fkey FOREIGN KEY (project_id) REFERENCES public.projects(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: requests requests_requester_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.requests
    ADD CONSTRAINT requests_requester_id_fkey FOREIGN KEY (requester_id) REFERENCES public.users(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: requests requests_rescan_actor_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.requests
    ADD CONSTRAINT requests_rescan_actor_id_fkey FOREIGN KEY (rescan_actor_id) REFERENCES public.users(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: requests requests_tracks_iteration_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.requests
    ADD CONSTRAINT requests_tracks_iteration_id_fkey FOREIGN KEY (tracks_iteration_id) REFERENCES public.iterations(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: role_grants role_grants_role_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.role_grants
    ADD CONSTRAINT role_grants_role_id_fkey FOREIGN KEY (role_id) REFERENCES public.roles(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: run_errors run_errors_iteration_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.run_errors
    ADD CONSTRAINT run_errors_iteration_id_fkey FOREIGN KEY (iteration_id) REFERENCES public.iterations(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: run_errors run_errors_run_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.run_errors
    ADD CONSTRAINT run_errors_run_id_fkey FOREIGN KEY (run_id) REFERENCES public.runs(id) ON DELETE CASCADE DEFERRABLE INITIALLY DEFERRED;


--
-- Name: run_files run_files_run_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.run_files
    ADD CONSTRAINT run_files_run_id_fkey FOREIGN KEY (run_id) REFERENCES public.runs(id) ON DELETE CASCADE DEFERRABLE INITIALLY DEFERRED;


--
-- Name: run_items run_items_iteration_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.run_items
    ADD CONSTRAINT run_items_iteration_id_fkey FOREIGN KEY (iteration_id) REFERENCES public.iterations(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: run_items run_items_run_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.run_items
    ADD CONSTRAINT run_items_run_id_fkey FOREIGN KEY (run_id) REFERENCES public.runs(id) ON DELETE CASCADE DEFERRABLE INITIALLY DEFERRED;


--
-- Name: run_log run_log_run_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.run_log
    ADD CONSTRAINT run_log_run_id_fkey FOREIGN KEY (run_id) REFERENCES public.runs(id) ON DELETE CASCADE DEFERRABLE INITIALLY DEFERRED;


--
-- Name: run_targets run_targets_document_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.run_targets
    ADD CONSTRAINT run_targets_document_id_fkey FOREIGN KEY (document_id) REFERENCES public.documents(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: run_targets run_targets_iteration_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.run_targets
    ADD CONSTRAINT run_targets_iteration_id_fkey FOREIGN KEY (iteration_id) REFERENCES public.iterations(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: run_targets run_targets_request_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.run_targets
    ADD CONSTRAINT run_targets_request_id_fkey FOREIGN KEY (request_id) REFERENCES public.requests(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: run_targets run_targets_run_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.run_targets
    ADD CONSTRAINT run_targets_run_id_fkey FOREIGN KEY (run_id) REFERENCES public.runs(id) ON DELETE CASCADE DEFERRABLE INITIALLY DEFERRED;


--
-- Name: runs runs_cancelled_by_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.runs
    ADD CONSTRAINT runs_cancelled_by_fkey FOREIGN KEY (cancelled_by) REFERENCES public.users(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: runs runs_instance_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.runs
    ADD CONSTRAINT runs_instance_id_fkey FOREIGN KEY (instance_id) REFERENCES public.plugin_instances(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: runs runs_rerun_of_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.runs
    ADD CONSTRAINT runs_rerun_of_fkey FOREIGN KEY (rerun_of) REFERENCES public.runs(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: runs runs_started_by_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.runs
    ADD CONSTRAINT runs_started_by_fkey FOREIGN KEY (started_by) REFERENCES public.users(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: schedules schedules_created_by_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.schedules
    ADD CONSTRAINT schedules_created_by_fkey FOREIGN KEY (created_by) REFERENCES public.users(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: schedules schedules_instance_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.schedules
    ADD CONSTRAINT schedules_instance_id_fkey FOREIGN KEY (instance_id) REFERENCES public.plugin_instances(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: schedules schedules_paused_by_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.schedules
    ADD CONSTRAINT schedules_paused_by_fkey FOREIGN KEY (paused_by) REFERENCES public.users(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: sessions sessions_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.sessions
    ADD CONSTRAINT sessions_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE DEFERRABLE INITIALLY DEFERRED;


--
-- Name: user_hand_roles user_hand_roles_role_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_hand_roles
    ADD CONSTRAINT user_hand_roles_role_id_fkey FOREIGN KEY (role_id) REFERENCES public.roles(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: user_hand_roles user_hand_roles_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_hand_roles
    ADD CONSTRAINT user_hand_roles_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: user_identities user_identities_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_identities
    ADD CONSTRAINT user_identities_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: user_mapped_roles user_mapped_roles_role_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_mapped_roles
    ADD CONSTRAINT user_mapped_roles_role_id_fkey FOREIGN KEY (role_id) REFERENCES public.roles(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: user_mapped_roles user_mapped_roles_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_mapped_roles
    ADD CONSTRAINT user_mapped_roles_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) DEFERRABLE INITIALLY DEFERRED;


--
-- Name: user_settings user_settings_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_settings
    ADD CONSTRAINT user_settings_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: watchlist_baselines watchlist_baselines_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.watchlist_baselines
    ADD CONSTRAINT watchlist_baselines_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: watchlist_baselines watchlist_baselines_watchlist_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.watchlist_baselines
    ADD CONSTRAINT watchlist_baselines_watchlist_id_fkey FOREIGN KEY (watchlist_id) REFERENCES public.watchlists(id) ON DELETE CASCADE;


--
-- Name: watchlist_entries watchlist_entries_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.watchlist_entries
    ADD CONSTRAINT watchlist_entries_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id);


--
-- Name: watchlist_entries watchlist_entries_watchlist_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.watchlist_entries
    ADD CONSTRAINT watchlist_entries_watchlist_id_fkey FOREIGN KEY (watchlist_id) REFERENCES public.watchlists(id) ON DELETE CASCADE;


--
-- Name: watchlist_mail_windows watchlist_mail_windows_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.watchlist_mail_windows
    ADD CONSTRAINT watchlist_mail_windows_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: watchlist_memberships watchlist_memberships_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.watchlist_memberships
    ADD CONSTRAINT watchlist_memberships_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: watchlist_memberships watchlist_memberships_watchlist_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.watchlist_memberships
    ADD CONSTRAINT watchlist_memberships_watchlist_id_fkey FOREIGN KEY (watchlist_id) REFERENCES public.watchlists(id) ON DELETE CASCADE;


--
-- Name: watchlist_push_batches watchlist_push_batches_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.watchlist_push_batches
    ADD CONSTRAINT watchlist_push_batches_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: watchlist_push_batches watchlist_push_batches_watchlist_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.watchlist_push_batches
    ADD CONSTRAINT watchlist_push_batches_watchlist_id_fkey FOREIGN KEY (watchlist_id) REFERENCES public.watchlists(id) ON DELETE CASCADE;


--
-- Name: watchlist_viewers watchlist_viewers_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.watchlist_viewers
    ADD CONSTRAINT watchlist_viewers_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id);


--
-- Name: watchlist_viewers watchlist_viewers_watchlist_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.watchlist_viewers
    ADD CONSTRAINT watchlist_viewers_watchlist_id_fkey FOREIGN KEY (watchlist_id) REFERENCES public.watchlists(id) ON DELETE CASCADE;


--
-- Name: watchlists watchlists_copied_from_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.watchlists
    ADD CONSTRAINT watchlists_copied_from_fkey FOREIGN KEY (copied_from) REFERENCES public.watchlists(id);


--
-- Name: watchlists watchlists_owner_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.watchlists
    ADD CONSTRAINT watchlists_owner_id_fkey FOREIGN KEY (owner_id) REFERENCES public.users(id);


--
-- PostgreSQL database dump complete
--

\unrestrict iGyEj5aTSaLZB4HN7xfzGRF2XYkENsKzmv3H954G8svR2VLa5g9PvQ44dKZu1CZ

