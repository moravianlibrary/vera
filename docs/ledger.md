# Ledger

The places where the reference and the code disagree, the rules the code does not follow yet,
and the questions only the user can answer. Every open question in the reference links here.

Each entry says:
- the rules it touches;
- what the code does now;
- who has to move: a **decision** from the user, the **frontend**, the **backend** or
  **deployment**.

When the change is made and checked, the entry moves to *Done*.

## Open questions

Each of these waits for a decision first.

None.

## Not built yet

## After 1.0.0

What remains is outside the code.

### L70: Entry links

Rules: [ACT-entry-link](reference/access/acts.md#act-entry-link),
[ENT-batch](reference/model/entities.md#ent-batch),
[ACCESS-login-return](reference/access/people.md#access-login-return).

Decided on 2026-10-29 ([DEC-0015](decisions/DEC-0015-public-requests-by-entry-link.md)). VERA
takes over Tlačítko digitalizovat. Built: `/ask`, the return after logging in, and the real
`EntryLink` plugin (1.1.0, `record_parameter`, `allowed_origins`). Remains, after 1.0.0 and outside
the code: MZK registers VERA with Google and Seznam (two OIDC Identity instances, default role
*reader*), an `EntryLink` instance for the portal in `seeds/installation-mzk.json`, and the
portal's button linking to `/ask`.

## Done

### Built, 2026-12-10

- **L157:** the signed `RdczRegistry` checks the public RDCZ Solr API, preserves raw states and
  record links, maps its three known states as existing-copy evidence, and is enabled in MZK's
  installation seed.

- **L158:** MarcComparator thresholds use quality bands, service validator codes match the
  descriptor, AdditionalInfo stays informational, and validator defects can link to the
  comparator while administrators select which validator results to include.

- **L159:** Documents can be rechecked in bulk as a task; each item uses the single recheck path and reads a held catalog mirror record when available.

- **L169:** the catalog ID in a document opens its record in the catalog; links to the catalog
  follow the catalog's own address.
- **L161:** the proposal dialog opens the MZK catalog home; the Aleph adapter reads VuFind record
  links with their source prefix, and the MZK seed configures each catalog's record base.

- **L162c:** plugin run batches are separate root traces linked to one short run span.

### Built, 2026-12-10

- **L168:** a watchlist baseline stores every current match before evaluating an event, so a change
  to a document already in the watchlist is not announced as new; old baselines are completed on
  startup ([WATCH-new](reference/integrations/watchlists.md#watch-new),
  [WATCH-delivery](reference/integrations/watchlists.md#watch-delivery)).
- **L162:** watchlist matching resolves audiences in bulk and writes membership transitions in
  batches.

### Built, 2026-12-10

- **L163:** task run items show linked catalog IDs and units, and download as a streamed CSV for
  all items or errors only, with the same task-read permission as the run.

- **L165:** Kramerius links canonicalize through Link instances, and the publication detector
  finds digitized unpublished documents by ČNB or barcode; MZK's enabled instances ship with a
  paused daily schedule.

- **L170:** the held catalog check reads every held record, including gone records without a mirror
  row; only genuine not-found outcomes mark a record gone. Documents have a *Catalog record* filter,
  and gone or replaced records are validation defects until the catalog state clears.

- **L166:** catalog mirrors retain source records; the Aleph adapter can reparse its stored MARCXML
  through a resumable Plugins run without contacting the catalog, and installations can measure
  the extra per-record storage.
- **L167:** successful live catalog reads refresh the mirror from the answer already received,
  preserving the sync cursor.

### Built, 2026-12-10

- **L155a:** run titles store their kind and bilingual names, sources store navigation entry ids
  and paths, and Tasks renders both in the viewer's language while retaining old run compatibility.

### Built, 2026-12-10

- **L156:** User management names identity instances in the viewer's language, says when claim
  mappings are empty, and explores the people and roles attached to ways in and watchlist audiences.
- **L155c:** paused schedule notes read as sentences in Czech and English, and MZK's shipped
  catalog schedules give their pause reason in Czech; the deployment wizard keeps a generic
  English reason.
- **L146, L148, L150–L154:** code comments in the backend, contract, domain and frontend cite
  reference rules by ID; no comment points at the removed drafting documents.

### Built, 2026-12-09

- **L144:** the plugin API is published as a Maven artifact on GitHub Pages, and released charts
  are available from the `charts/` Helm repository.
- **L147:** the *For scanning* export carries a unit barcode and volume; English role names are
  capitalized, and the page is *Validations*.
- **L142:** the reference now keeps the built model's relationships and values; drafting materials
  have been removed.
- **L143:** developers can follow a Java guide from the plugin contract through a working webhook
  delivery channel, tests, and a signed package.
- **L141:** the deployment wizard writes sign-up, bilingual OpenID Connect labels and Observability
  chart values in the forms VERA 1.0.0 reads.
- **L140:** Access is every web request as logs, kept 90 days with its own HyperDX source; sampled
  traces retain work, continue browser requests into the backend, and drop idle polls and probes.
- **L139:** catalog search requires three characters and returns at most 50 results, with an exact
  catalog ID first.
- **L138:** administrators can publish a Czech or English system announcement above signed-in
  pages and on login; it expires on its optional end date and is recorded in the audit trail.
- **L137:** fresh installations have the four predefined document properties; the Aleph adapter
  reads page counts in the catalogued extent forms.
- **L135:** *Started by* can match *Me*, including in shared watchlists; new installations notify
  task starters when their runs finish, and administrators can follow hand-started completions.
- **L134:** browser notification delivery can be tested from Preferences, and a task run
  notification and watchlist email link to the run's first file.

- **L133:** fresh installations have an Overall intention; watchlist viewer creation is safe under
  concurrent reads; browser push subscriptions follow the current VAPID key; plugin editor messages
  and required-field errors are clearer; identity instance drawers show their callback address.
- **L127:** VERA 1.0.0 now installs from one final schema file, with a release-candidate database
  refusal and a matching schema comparison. Plugin descriptors and recordings use contract 1.0;
  packages requiring a newer minor are refused.

### Built, 2026-12-08

- **L126:** plugin fields now describe their choices, references, jq inputs and typed tables; saves
  validate those values. Export profiles use a field catalog and sorting, custody expressions can be
  tried against a document, and material types are suggested from observed documents.
- **L132:** new installations now include role-specific system watchlists for available documents,
  requests, validations, digitization work, projects, tasks and categories. Each watchlist's
  audience and page filters are checked by the installation tests; people control notifications
  in Preferences, and the installation guide documents the VAPID keys needed for browser push.

- **L128:** intake, the list pool, exports and document watchlist matching checked access and
  filters once per document. They now batch document matching, intake state and takeability
  queries; the watchlist jobs process one record per event, so no multi-record loop needed
  conversion.
- **L129:** requests and background work are sampled at a configurable ratio (10% by default),
  while client usage traces and the audit trail remain complete. ClickHouse no longer writes
  profiler samples to `system.trace_log`.
- **L130:** exports sit in each list's toolbar, and adding picked documents searches for a list
  and assesses only that chosen list.
- **L131:** digitization lists show open lists first, newest first; Documents and Requests have
  addressable sort choices that exports follow and watchlists do not save.

- **L125c:** people loaded by the 0.x migration could keep their old username and no email after
  their first login. Identity provider logins now update a person's nonblank name and update
  email when verified or still empty, with an audit event for actual changes.

- **L125a:** the 1.0.0 guide review found that administrator-created local accounts had no
  password link, document-event hooks could not reach askers, VERA's mails omitted records or
  used English, and production jobs named a seeded user. Local accounts now get reset links,
  hooks address requesters and iteration askers, account and watchlist mail is localized with
  records, and catalog rechecks and detected links use real actors. Hook previews, test outcomes,
  and package signature refusals now describe what happened.

- **L125b:** the administrator guide found plugin settings whose help, seed values or behavior disagreed, plus two names for the access page and outdated installation instructions. Sign-up and Copy sender are switches, SMTP TLS is checked on save, JqCustody describes its condition, PriorityThenMix always orders by priority then oldest ask, and the page is called User management.

### Built, 2026-12-07

- **L124:** Roles and request custodies had single-language descriptions, so VERA's own English
  seed text appeared on Czech screens. Descriptions are now stored, edited and shown in each
  language; existing text remains English, and new installations ship Czech and English text.

- **L123:** the ClickStack chart could not configure ClickHouse's system log tables or console-only
  logging, set MongoDB resources, or support the chart's storage and volume needs. Helm now runs
  ClickHouse, MongoDB, HyperDX and the collector from VERA's own templates, with shared Compose
  configuration and a Secret for the ClickHouse password.

- **L122:** every notification link now opens the same limited preferences page. Hook delivery
  stores its token only after a successful send; watchlist mail, chat and notices use hashed tokens
  with the same expiry. The SMTP mailer prints the absolute link, and deployment no longer needs
  a separate signing key.

- **L121:** the first signed release build (`make release-signed`) stopped at its own check: the
  plugin build never emptied its output, so six older packages, still signed with the test key,
  sat beside the current ones and went into every image and tarball. It now keeps only this
  build's versions. Every shipped plugin is 1.0.0, the first released version; a jq-custody
  1.9.0 test package (built from the real plugin) keeps the test that moves an instance onto a
  newer version.

### Built, 2026-12-06

- **L120:** plugin packages could keep stale signatures after the signing key changed, production
  trust existed only in configuration, and the test key was trusted without warning. The package
  build now re-signs when its key inputs change and exports the signer certificate for the
  application to embed; configured signers extend that trust, while the test key requires an
  explicit opt-in. Helm, Compose and bare-metal settings, release targets and the MZK release guide
  are in place.

### Built, 2026-12-02

- **L7, L72 in k3d** (`make deploy-local OBS=1`): the retention Job, the web server's Access spans
  (no path, query, user agent or address; one trace from the browser through the web server to the
  API) and the three audit dashboards, imported by HyperDX's own import page, work. Found on the
  way, none of which the suites could see: the worker sent its telemetry and the Audit stream to
  the collector's gRPC port; the audit sender sent no ingestion key, so the collector refused it
  once HyperDX had its first user; it read OTLP's `{"partialSuccess":{}}` as a refusal and sent
  every record again every 5 s; an upgrade with a new ingestion key restarted no pod (a checksum
  of the secret now does); `make images` and `make journeys` named the jars by glob, which broke
  when Gradle took its version from `VERSION`. `make deploy-local` passes `OTEL_KEY` from
  `.deploy-local.env`.
- **L117:** XlsxExport failed every run with `NoClassDefFoundError: XSSFWorkbook`: a plugin's class
  loader sees only its own JAR, and this one was built against Apache POI without carrying it. It
  now writes the workbook with the JDK alone (12 kB instead of a 25 MB POI bundle); POI only reads
  it back in the tests, and a test refuses any library class in the plugin.
- **L118 (EXPORT-records):** VERA's settings on an export profile name the views it is offered on,
  among the records its package declares; none means all. The shipped *For scanning* profile is
  offered only on Digitization Lists, so curators build a list before anything goes to scanning.
  Exports, hooks and the instance list all read the same narrowing.
- **L119:** Documents' selection is one line: *✕ · N picked · Pick all N · Actions*. Actions holds
  a new list, *Add to list*, *Enter a property* and *Export*, with their reasons beside what they
  disable; before, picking spread eight controls and two notes across the toolbar, which clipped.

#### L7: Access and planning changes are not logged

Rules: [ACCESS-provenance](reference/access/people.md#access-provenance),
[LOG-subjects](reference/model/log.md#log-subjects),
[OBS-audit](reference/integrations/observability.md#obs-audit),
[OBS-audit-delivery](reference/integrations/observability.md#obs-audit-delivery).

User management, first login, the mappings at login and sign-up record their configuration codes
in the engine (built 2026-11-03), and the engine sends them to the collector. Categories, intentions, repeats and mixes record theirs in the backend (built
2026-11-09); the mock records none. The backend sends its ordered `audit_outbox` to the collector
and deletes rows only after acceptance (built 2026-11-13).

Decided on 2026-10-30 ([DEC-0018](decisions/DEC-0018-one-event-catalogue.md)): they go to the
Audit stream in ClickStack, not to the log, with the configuration codes of the
[catalogue](reference/model/events.md#configuration); no History card on the admin pages. The
backend's durable outbox and worker sender are built, and the audit table with no expiry
(2026-12-01, `vera_audit`, see L72). Ready-made dashboards built 2026-12-01: access changes,
plugin instances, and projects with their requests, in `deploy/observability/dashboards/`,
checked against HyperDX 2.8's dashboard schema; HyperDX keeps dashboards in its own database and
its API cannot point a tile at a source, so an admin imports them (INSTALLATION.md §10). The mock
records nothing. Plugins, Hooks and Schedules record theirs in the backend (built 2026-11-12).

#### L72: Observability

Rules: [OBS-pipeline](reference/integrations/observability.md#obs-pipeline) and the rules after
it.

Decided on 2026-10-29 ([DEC-0017](decisions/DEC-0017-observability.md)). Needs:
- the client: an OpenTelemetry web module, a no-op without `VITE_OTEL_ENDPOINT`, recording page
  views by route template, acts, errors with the crash reference, slow answers and web vitals,
  and sending the trace context with each API call; the user id only for a role beyond reader
  (built 2026-10-29: `frontend/src/lib/telemetry/`; each API call is a span with its duration).
  Deployed 2026-11-26: the image reads its endpoint from `/telemetry.json` when the page loads,
  and its web server passes `/otel/v1/traces` to the collector when `VERA_OTEL_UPSTREAM` is set
  (Helm sets it with `observability.enabled`, Compose with its `observability` profile). The
  collector asks for HyperDX's ingestion key: `VERA_OTEL_KEY` (Helm `observability.ingestionKey`)
  goes to the backend's OTLP headers and is added by the web server, never sent to the browser;
- the engine: the same streams from its HTTP boundary, jobs and fake plugins, behind an endpoint
  setting, so the simulation fills HyperDX. Built for the engine on 2026-10-30: API calls, jobs
  and Identity plugin calls; the fake plugins of later steps call `withPluginSpan`;
- a local stack for development (collector, ClickHouse, HyperDX), and its production counterpart
  beside the deployment (local stack built: `make obs-up`, a k3d cluster; Compose's
  `observability` profile built 2026-11-26, tables kept 30 days);
- the Java application and its workers: OpenTelemetry agent, structured logs, allow-listed spans
  and the Audit sender (built 2026-11-13); only the deployment remains;
- the Audit stream ([DEC-0018](decisions/DEC-0018-one-event-catalogue.md),
  [OBS-audit](reference/integrations/observability.md#obs-audit)): see
  [L7](#l7-access-and-planning-changes-are-not-logged).

Built 2026-12-01 ([OBS-retention](reference/integrations/observability.md#obs-retention)): the
collector's tables keep 30 days; `files/retention.sql` (a Job per Helm revision, a
`clickhouse-retention` service in Compose) copies audit records into `vera_audit` with no expiry
and the client's page views and acts into `vera_client_usage` for 13 months, with daily counts per
route and act kept for ever; HyperDX lists both as sources (*Audit*, *Client usage*). The web
server's Access stream is built the same day: the image is nginx's `-otel` variant, and with
`VERA_OTEL_ACCESS` it records a span per request (named by its location, in the client's trace,
passed on to the API) through an access collector (`files/web-otel.yaml`: a Helm sidecar, the
`web-otel` Compose service) that drops the filled path, query, user agent and caller's address
before the collector (OBS-who); bare metal has the same, commented, in its nginx.conf.

### Built, 2026-12-01

- VERA never creates a harvester's agent user; only seeds do, so a real harvester's run fails with
  "The harvester's agent is not configured." No harvester ships in 1.0.0.

- **L112:** a plugin may check its own configuration when an instance is saved (contract 1.8,
  [PLG-config-check](reference/integrations/plugin-api.md#plg-config-check)): saving refuses 422
  `plugin.config_invalid` with an error per field, and the instance editor shows the plugin's
  words beside it. JqCustody (an expression that does not compile), ShelfMarkToSize (an entry
  without an arrow, a tier that is not a whole number), Aleph OAI and Kramerius (addresses that
  are not http(s) URLs) check theirs; their packages move to 1.2.0 (Kramerius 1.1.0). Found
  while testing it: a package over 1 MB could not be uploaded (Spring's and nginx's default
  limits); the API and both nginx configurations now take 32 MB.
- **L110:** decided: a list has no tolerance. Whole documents never hit a goal exactly, so the
  generator gets as close as they allow, leaning over or under by the instance's `overfill`
  ([PLAN-generate-fit](reference/planning/generation.md#plan-generate-fit)); a share is short only
  when its category runs out. `PriorityThenMix` 2.0.0 (contract 1.8), the test fakes and the mock
  follow it; `tolerance` is gone from the generator listing and the generation report. Properties:
  with overfill 0 no list exceeds the pages asked, and no item left out would still fit. Found on
  the way: the client sent a watchlist's names to its reach preview, which the API refuses since
  the fuzz fixes; the replay gives a scenario 30 s.
- **L107 (second fuzz run):** integers in request bodies are bounded to 32 bits, request bodies
  refuse unknown keys in the contract as the backend does, uuid filters match nothing on a
  malformed value, the session filter answers 503 `unavailable` like the controllers, an
  unreadable multipart body answers 400, and plugin packages load before the port opens.
- **L96:** ids are UUIDv7 everywhere ([DEC-0024](decisions/DEC-0024-ids-are-uuidv7.md)); built
  2026-11-26 (L96a–d) and 2026-11-27 (L96g, typed configuration fields with pickers); the
  reference's examples carry no old ids.
- **L104:** the deployment wizard, `deploy/bare-metal/`, `make dist`, the chart's schema and seed
  file (L104a, 2026-11-26), and the start-up secret check (L104b, 2026-11-27).
- **L105:** `make chaos` (Toxiproxy, eighteen scenarios) and `make load` (k6 at 1×–100× generated
  data, budgets, plots in `docs/develop/performance.md`), built 2026-11-26/27; what they found is
  L108, L109, L114 and L115. CloudNativePG failover waits for a k3d run. → deployment.
- **L106:** `make fuzz` (Schemathesis), `make mutation` (PIT, Stryker) and the jqwik plugin
  properties, built 2026-11-26/27; what they found is L107, L110 and L111.

### Built, 2026-11-27

- **L116:** the journey "cancel an item on a running list" clicked *More* while the drawer still
  showed the item opened before, so the menu it opened vanished when the chosen item arrived; the
  journey now waits for the drawer to show its item (5 of 5 runs, then 117 of 117). The trace also
  showed the reclassify history line reading `[object Object] → [object Object]`: it names the
  categories now.
- **L114:** found by `make load`: approvals of one proposal at once take turns (the document's row
  is locked), so one wins and the rest are refused 409 `proposal.decided` instead of failing on
  the next attempt's key; an approved proposal asked again answers 409 to those who decide.
- **L115:** found by `make load`: one document per catalog record and unit
  (`documents_catalog_unit_key`); simultaneous proposals of one new record meet on one document.
  The volume generator no longer writes duplicates, and the legacy migration merges its 44
  duplicate rows into asks on the first document.
- **L113:** a seed may carry each request's placements and classifier suggestion, and the loader
  writes them instead of asking the paced custody and classifier plugins; the volume generator
  computes them by the fakes' rules and the base seed carries them (a test keeps them agreeing).
  First reset to the generated seed: scale 0.1 from 31 min to 31 s, scale 1 (18 071 documents)
  4 min 23 s instead of about five hours; a repeat 70 s. The backend suite runs in half the time.
- **L103:** Export profiles and the field catalog feed audience-scoped document, request, validation, task and list exports into downloadable task result files, with per-role limits and CSV/XLSX profiles. Hooks attach profile output for document or list events through file-capable delivery channels, including SMTP attachments; saving a hook refuses a channel that cannot carry files.
- **L98:** on Documents, with `list.create`, *Create list from selection* and *Add to list…*
  take the picked rows or all matching the filter, each with what it can take (*7 of 10*) and why
  not (`POST /api/digitization-lists/intake`); the editor shows what it could not take and starts
  its pool with the Documents filter; a role's `listItemLimit` bounds a list (422
  `list.too_large`; `dig-curator` 500). The intake reads documents one by one: fine for a
  selection, slow for a filter over thousands (batch it when the load runs show it).
- **L108:** database connection failures answer 503 `unavailable` with `Retry-After`, and the
  client names the outage.
- **L109:** PostgreSQL lock and statement timeouts answer 503 `unavailable` within their bounds.
- **L111:** JqCustody answers a broken jq expression with the plugin API's *refused* outcome
  (`plugin.config_invalid`) instead of throwing; refusing it on save waits for L112.
- **L107:** what the first fuzz run found: every error answer is a problem (`/error` answers
  through it, 401 carries `unauthenticated`), `GET /api/access/roles/{id}/impact` exists, a NUL
  character, an empty query parameter name, a number beyond 64 bits and unknown keys in the
  request bodies Schemathesis broke are refused before a controller.
- **L99:** `GET /api/projects` keeps to its reach (in full what the person reads, id, name and
  state of the projects they are on, nothing else); My Documents filters by and names the
  person's projects; the member editor and list say who may propose but not open the project.
- **L97:** a plugin writes each text as a map of language to text, English always among them
  (a package without it is refused); configuration fields have a label and a help with an
  example; VERA shows the viewer's language, else English, else the first it has
  ([DEC-0025](decisions/DEC-0025-texts-fall-back-to-english.md)); the shipped plugins and the
  seeds give Czech and English.

### Built, 2026-11-26

- **L100:** a plugin instance has no linked category: gone from the client, the contract, the
  database, the seeds and the local instances script (with the refusal `plugin.no_such_category`
  only it gave).
- **L101:** an Identity instance's login label is held per language like its name; the login
  page shows it in the viewer's language; the seeds give Czech and English.
- **L102:** a descriptor may declare `instances.max`; VERA refuses one more
  (`plugin.instance_limit`) and Plugins offers none; Local accounts allows one
  ([PLG-instance-limit](reference/integrations/plugins.md#plg-instance-limit)).
- **L95:** VERA runs with Docker Compose too (`deploy/compose/`): PostgreSQL, a one-off
  `migrate`, the API, the worker and the web server from the Helm chart's images, the
  installation from `VERA_INSTALLATION_SEED`, and a guide for another library's administrator
  (configure, start, first login, upgrade, back up). The `observability` profile runs ClickHouse,
  the collector, HyperDX and its MongoDB; the `local` profile runs Keycloak, Mailpit and the
  local instances. Helm and Compose share the Keycloak realm (Keycloak's own `${...}`
  placeholders) and the local instances script (`deploy/helm/vera/files/`). `make compose-up`
  (`OBS=1`), `compose-down`, `compose-delete`
  ([OBS-pipeline](reference/integrations/observability.md#obs-pipeline)).

### Built, 2026-11-25

- **L94:** `seeds/installation-mzk.json` extends the shipped installation with MZK01 and MZK03
  `AlephOaiCatalogAdapter` instances on `https://aleph.mzk.cz/OAI` (sets `MZK01-VDK`, `MZK03-VDK`),
  enabled, each with an hourly mirror schedule that ships paused, so an administrator starts the
  first fetch. The installation now follows a seed's `extends` (a child's shipped plugin adds
  instances to the parent's package) and makes a shipped instance's schedules on the first
  administrator's behalf. The Helm value `vera.installationSeed` sets `VERA_INSTALLATION_SEED`;
  `values-local.yaml` picks the MZK seed
  ([PLG-api-mirror](reference/integrations/plugin-api.md#plg-api-mirror)).
- **L93:** `AlephOaiCatalogAdapter` 1.1.0 keeps a mirror through `sync`: OAI `ListRecords` over its
  `set` (by default the base's `-VDK` set), the whole set on the first pass and what changed from
  the newest datestamp after; deleted headers drop their records. A record dropped while a
  document names it stays in the mirror, as last fetched, out of catalog search and lookups;
  after each pass VERA reads the held records again, 30 a call, and one not found marks its
  document *No longer in the catalog*. Mirrored records keep their type, barcodes and shelf
  marks, a new row's position comes from an index, and catalog search uses `ILIKE`, so a whole
  catalog stays fast. A catalog adapter no longer needs the testing seeds' `catalog_base` to be
  offered in the propose dialog ([PLG-api-mirror](reference/integrations/plugin-api.md#plg-api-mirror)).
- **L92:** each plugin instance talks to the outside world as one session: its own cookies and
  kept-open connections, a request limit set on Plugins (300 requests in 5 minutes by default)
  that makes a call wait for room instead of failing, back-off on 429 and 503 after `Retry-After`,
  and the instance's `timeout` on each request
  ([PLG-api-session](reference/integrations/plugin-api.md#plg-api-session)). All instances used to
  share one client with a fixed 10-second timeout.

### Built, 2026-11-23

- **L87:** a watchlist's count is what its page matches now on every page, not only Documents,
  My Documents and Requests; Categories, Category mixes and Intentions apply their page filters
  in the backend, so their entries, badges and notices follow the filter too
  ([WATCH-model](reference/integrations/watchlists.md#watch-model),
  [UI-filters](reference/ui/pages.md#ui-filters)).
- **L88:** the browser keeps the language and the appearance last picked or used in it; the
  login page shows them, the first login moves them to the person, and a pick on the login page
  replaces theirs ([UI-language](reference/ui/navigation.md#ui-language),
  [UI-appearance](reference/ui/navigation.md#ui-appearance),
  [UI-preferences](reference/ui/navigation.md#ui-preferences)).
- **L89:** with several enabled Input plugins that read photos, the photo way lets the person pick
  the reader, the first in the order of Plugins until they do; the pick is kept with their
  preferences ([ACT-ways-in](reference/access/acts.md#act-ways-in)).
- **L90:** a Property source, Validation, Restriction, Classifier or Custody instance may be
  limited to some catalog bases, set on Plugins; VERA calls it only for records from them, and a
  run of it covers only their documents ([PLG-bases](reference/integrations/plugins.md#plg-bases)).
  The mock stores and shows the bases but answers from its fixtures whatever they are.
- **L91:** a requester reads a restriction as *Not available*, badge and reason alike, and the
  reason in their language: a Restriction finding may give askers' text per language (contract
  1.4), else VERA says *Not available for digitization*. A restriction found by a plugin used to
  store no public text at all ([STAT-public](reference/model/status.md#stat-public)).

### Built, 2026-11-21

- **L86:** account mail is recorded in the outbox and delivered by a job through the Local
  accounts instance's configured mail channel ([ACCESS-sign-up](reference/access/people.md#access-sign-up),
  [ACCESS-local-account](reference/access/people.md#access-local-account)).

### Built, 2026-11-20

- **L85:** document and validation category facets use empty tables when no categories exist.
  The first installation also writes its task retention row, so its sidebar lists return 200
  ([VIEW-documents-audience](reference/access/views.md#view-documents-audience)).
- **L81:** after its first occurrence in one submission, a repeated catalog item is skipped as
  *mine* and does not count again against the daily proposal limit
  ([LC-REQ-check](reference/lifecycles/request.md#lc-req-check)).
- **L84:** intention answers include only the fields set on each scope condition, so a scoped
  intention passes the contract response check ([PLAN-scope](reference/planning/intentions.md#plan-scope)).
- **L79:** the ingest job and restriction Check runs record `iteration.restricted` when they find a
  forbidding restriction the iteration did not have, with the plugin instance as the rule. Finding
  the same one again records nothing. The mock writes no restriction findings, so it has none to
  fire ([HOOK-event-sources](reference/integrations/hooks.md#hook-event-sources)).
- **L83:** each watchlist's new count appears on the navigation entry for its own view; the
  reader journey verifies My Documents' badge ([WATCH-new](reference/integrations/watchlists.md#watch-new)).
- **L82:** every proposer can name a batch; the Propose dialog refuses submission at a zero daily
  limit and shows the `proposal.daily_limit` wording ([ENT-batch](reference/model/entities.md#ent-batch),
  [ACT-refusal](reference/access/acts.md#act-refusal)).
- **L80:** approve-now requests with an existing copy no longer produce a held event; `request.held`
  records only a running check ([LC-REQ-approve-now](reference/lifecycles/request.md#lc-req-approve-now)).

### Built, 2026-11-19

- **L33:** every hookable event is fired by the act or job that causes it; each act's row names
  its events and [HOOK-event-sources](reference/integrations/hooks.md#hook-event-sources) reads
  the matrix by event. Wrong codes in the acts (`list.dates_changed`, `list.done`, the link acts)
  corrected.

### Built, 2026-11-18

- **L26:** Schedules lists each repeat after the plugin schedules, with its next occurrence and
  a link to its definition on Intentions, in the mock as from the backend
  ([LC-INT-repeat](reference/lifecycles/intention.md#lc-int-repeat)). Only the backend makes
  occurrences; the mock's are fixtures.
- **L75:** every editor of a named record (roles, custodies, watchlists, categories, mixes,
  plugin instances, schedules, repeats) shows the name in the language in use and offers the
  other through *Add language*; a blank name is left out, at least one stays
  ([UI-names](reference/ui/navigation.md#ui-names)). Properties keep asking for both names.
- **L73:** the Plugins drawer says when an instance's mirror was last synced and how many records
  it holds, and offers *Reset…* to those with `plugin.configure`
  ([PLG-api-mirror](reference/integrations/plugin-api.md#plg-api-mirror),
  [ACT-plugin-reset](reference/access/acts.md)).
- **L77:** each installed version, and an upload's reading, names who signed it
  ([PLG-upload](reference/integrations/plugins.md#plg-upload)).

### Built, 2026-11-13

- **L70:** `/ask` asks an enabled EntryLink instance to read its portal parameters before Propose
  opens; its item lands, an allowed return origin is kept, and anything it cannot read falls back
  to VERA's parameters. Source remains on the batch and filterable on Requests
  ([ACT-entry-link](reference/access/acts.md#act-entry-link)). The real `EntryLink` and
  `OidcIdentity` plugins against real portals/providers remain for step 5.

- **L67:** a recheck reads the title, material type and shelf mark from their catalog adapter,
  names each earlier value and reruns the enabled Property sources with `OnRecordChange`;
  ingest calls only those with `OnIngest`. The act records `by: act`
  ([DOC-property-predefined](reference/model/documents.md#doc-property-predefined),
  [PLG-api-record-change](reference/integrations/plugin-api.md#plg-api-record-change)).

### Confirmed as built, 2026-11-13

- **L69:** the backend holds the link set with the iteration acts (step 4 of
  [the order of work](develop/backend.md#order-of-work)), primary first, as the frontend and the
  mock do ([LC-ITER-links](reference/lifecycles/iteration.md#lc-iter-links)).

### Built, 2026-11-12

- **L78:** a proposal's restriction and copy checks run as a job after the submit, approve now
  holds the item as checking and approves it once no copy is found, and Propose previews each
  item's copies (for everyone) and restriction findings (staff only) live with a short timeout. A
  catalog adapter's `changes` and `sync` name replaced records (plugin API 1.1) and the catalog run
  relinks the document, or marks it when the replacement is another document or lacks its unit; a
  dropped record marks it gone, and staff relink by hand. The mock and the engine do the same,
  without ingest ([LC-REQ-checks-job](reference/lifecycles/request.md#lc-req-checks-job),
  [DOC-relink](reference/model/documents.md#doc-relink)).
- **L8:** deleting a custody or changing a Custody instance places its open proposals again in a
  `custody.place` run on Tasks, in the mock and the backend alike
  ([ACCESS-custody-delete](reference/access/custody.md#access-custody-delete)).
- **L49:** every hook gets the full payload: the subject, the documents (a list event every member
  as a whole document), what changed from what, why, and who caused it
  ([HOOK-payload](reference/integrations/hooks.md#hook-payload)).
- **L35:** the backend matches watchlist entries and sends them as jobs, entries and mail windows
  stored as rows, access checked again at send, manage links signed with HMAC under a key from the
  environment, browser push as real Web Push; email and chat go through the Delivery fakes until
  the real plugins ([WATCH-delivery](reference/integrations/watchlists.md#watch-delivery)).

### Built, 2026-11-07

- **L25:** the backend runs ingest: approving a proposal into a category creates its iteration
  and queues an `ingest` job, which reads the record and the registry, takes the property
  sources, runs the restriction and validation checks and moves progress by the gates, keeping
  the error when it fails. Approving a project creates no iteration; its proposals wait on
  Requests for a curator ([LC-PROJ-decide](reference/lifecycles/project.md#lc-proj-decide)).
  The mock runs no ingest and creates the iteration at once, with no defects
  ([LC-ITER-ingest](reference/lifecycles/iteration.md#lc-iter-ingest)).

### Built, 2026-11-03

- **L76:** an approval records the classifier's suggestion as data, its category and instance
  and whether the decider kept it; the staff History words it, the public one does not
  ([events](reference/model/events.md)).
- **L10:** the daily proposal limit counts the requests stored on the library's day (Prague),
  in the mock and the engine alike, against the server's clock
  ([ROLE-library-day](reference/access/roles.md#role-library-day)).
- **L23:** the engine writes event codes from its first entry, through one function that sends
  each to History and the Audit stream as the [catalogue](reference/model/events.md) says; the
  client words them, and the mock and the seeds hold codes
  ([DEC-0018](decisions/DEC-0018-one-event-catalogue.md)).

### Built, 2026-11-02

- **L37:** the review's gaps are closed: no message key or English word is left on screen, a
  test fails on a key missing from the messages (in the source and at render time), the Czech
  pages unit is *s.*, the rail marks follow the language, and a *hook* is *hook* in Czech
  ([UI-language](reference/ui/navigation.md#ui-language), the [glossary](glossary.md)). To be
  checked on a real phone before release.
- **L74:** every refusal carries a code from one list in the contract (`refusal-codes.ts`),
  apart from the event codes; the interface words it by its code alone, in English and Czech,
  and never shows the server's `detail`; a 422 names its fields by JSON Pointer, each with a
  code ([ACT-refusal](reference/access/acts.md#act-refusal),
  [ACT-refusal-code](reference/access/acts.md#act-refusal-code)). Showing those field errors
  beside their fields is not built yet.

### Decided, 2026-11-02

- **Forbidden, not a redirect:** a page the person cannot open shows *Forbidden* in the shell,
  naming the page, as the client already does
  ([VIEW-gate](reference/access/views.md#view-gate)).
- **Hook in Czech** is *hook* (*hooku*, *hooky*), as Czech developers say it; *oznámení* stays
  Preferences' notifications ([glossary](glossary.md)). Built with L37.

### Built, 2026-10-29

- **L4:** login is built: the login page with its language pick in the client, and in the
  engine sessions, the Identity plugins with fake providers, first login, match by email and
  the mappings at each login ([ACCESS-login-page](reference/access/people.md#access-login-page),
  [ACCESS-first-login](reference/access/people.md#access-first-login)).
- **L71:** local sign-up, email verification and password reset, in the client with the mock and
  in the engine ([ACCESS-sign-up](reference/access/people.md#access-sign-up)).
- **L11:** the shipped roles and the fallback custody are the engine's installation seed
  (`seeds/installation.json`), which `base.json` extends; `docs/tools/docs.ts` reads the
  roles there, and a frontend test keeps the mock's fixture equal to it
  ([ROLE-shipped](reference/access/roles.md#role-shipped)).

### Decided, 2026-10-16

- **L64:** a definition's type, list flag, subject and unit stay as they are once any record
  holds a value, as does an enum value in use; names, visibility, hand entry and new enum values
  change at any time ([DOC-property-fixed](reference/model/documents.md#doc-property-fixed)).
  Session F's choices stand too: bulk entry picks rows with *Select* on Documents
  ([DOC-property-hand](reference/model/documents.md#doc-property-hand)); a page does not offer a
  property its own field covers
  ([DOC-property-filter](reference/model/documents.md#doc-property-filter)); and *No hook email*
  replaces turning off every current hook
  ([WATCH-hook-preferences](reference/integrations/watchlists.md#watch-hook-preferences)).
- **L63:** what the properties model left open
  ([DOC-property](reference/model/documents.md#doc-property)): defining needs
  `property.define@any`, admin only, on a *Properties* page; the page count, material type,
  shelf mark and title are predefined and cannot be deleted
  ([DOC-property-predefined](reference/model/documents.md#doc-property-predefined)); a fact the
  catalog holds cannot be entered by hand, the page count apart; values are entered on the
  record pane or in bulk on Documents, rerun the checks when a rule reads the property, and an
  attempt's value is fixed once scanned
  ([DOC-property-hand](reference/model/documents.md#doc-property-hand));
  `property.<key>.edit` needs `iteration.read@any`
  ([PERM-property-edit](reference/access/permissions.md#perm-property-edit)); text filters by
  *contains*, *no value* is always offered, the record pane shows every readable property and a
  column only where a view declares it
  ([DOC-property-filter](reference/model/documents.md#doc-property-filter)); a system watchlist
  losing a condition pauses, and a deleted key is never reused
  ([DOC-property-delete](reference/model/documents.md#doc-property-delete)); a scope condition
  reads the value on the digitized date
  ([PLAN-scope](reference/planning/intentions.md#plan-scope)); a change is logged and fires
  `document.property_changed` or `iteration.property_changed`
  ([DOC-property-values](reference/model/documents.md#doc-property-values)).

### Confirmed as built, 2026-10-15

- **L3:** a list is within reach at `custody` or `project` when one of its members is
  ([SCOPE-list](reference/access/scopes.md#scope-list)).
- **L9:** a self-grant is an ordinary grant; a view may highlight it, since it can be worked out
  ([LOG-cause](reference/model/log.md#log-cause)).
- **L13:** no Home page; `/` opens the first entry
  ([VIEW-landing](reference/access/views.md#view-landing)).
- **L15:** a curator's cancel covers an item already on a list
  ([ACT-cancel](reference/access/acts.md#iterations)).
- **L16:** the delete refusal over a tracked mix stayed until tracking went (L28).
- **L17:** a new or moved category gets no share, and a category with intentions scoped to it is
  not deleted ([PLAN-new-category-share](reference/planning/categories.md#plan-new-category-share)).
- **L19:** whoever started a run may cancel and rerun it; the mock starts no runs from other pages
  ([ACT-run-cancel](reference/access/acts.md#tasks-and-schedules)).
- **L26:** a new intention's counting start is not prefilled
  ([LC-INT-repeat](reference/lifecycles/intention.md#lc-int-repeat)).
- **L31:** *Move to v…* stays on the instance drawer
  ([PLG-upgrade](reference/integrations/plugins.md#plg-upgrade)).
- **L24:** approving a project leaves a proposal whose copy check has not answered for review;
  it rarely happens, and proposals made after the approval are decided as usual
  ([LC-PROJ-decide](reference/lifecycles/project.md#lc-proj-decide)).
- **L39:** the engine's shape: a shared `contract/` package with OpenAPI, a shared `domain/`
  package, plain `Bun.serve`, the MSW mock retired once every journey passes, event codes and log
  subjects settled before step 3, and a large seed, later shaped by production data
  ([engine plan](develop/engine.md#settled)).
- **Start now's refusal** is `list.already_started`, so refusal codes and event names never share
  a spelling ([ACT-list-start](reference/access/acts.md#digitization-lists)).

### Built, 2026-10-16

- **L68:** the interface speaks the browser's language on first access, or English; the
  person's language is saved at their first login, the same in any browser, and changed in the
  Display preferences ([UI-language](reference/ui/navigation.md#ui-language)). A pick on the login page
  replaces it once the login page exists ([L4](#built-2026-10-29)).
- **L12:** the permission lines are i18n messages, one file per language in
  `frontend/src/i18n/locales/`, read through i18next; the catalog table is generated from the
  English one ([the catalog](reference/access/permissions.md#the-catalog)). The Czech file is a
  copy of the English until the Czech terms are settled ([L37](#built-2026-11-02)).
- **L67, in the mock:** a recheck records the title, material type and shelf mark again as
  the catalog adapter's reading, with the recheck's time
  ([DOC-property-predefined](reference/model/documents.md#doc-property-predefined)); reading the
  adapter itself stays with the engine.
- **L36:** the pages reference names each list's columns, generated from the code per tier
  ([UI-columns](reference/ui/pages.md#ui-columns)), the cards of each record pane in order
  ([UI-record-pane](reference/ui/pages.md#ui-record-pane)), and what each page leaves to
  another ([UI-not-here](reference/ui/pages.md#ui-not-here)).
- **L66:** the title, material type and shelf mark hold the catalog adapter's values as sourced
  values, *MZK Aleph* at tier 50, beside the document's own fields; the record pane's *Catalog
  record* card names each one's source, tier and when it was observed, in one row when they were
  read together ([DOC-property-predefined](reference/model/documents.md#doc-property-predefined)).
- **L65:** a text property's filter and scope condition choose *Contains*, *Starts with* or
  *Ends with*, written `p.<key>`, `p.<key>.starts` and `p.<key>.ends` in a page's URL
  ([DOC-property-filter](reference/model/documents.md#doc-property-filter),
  [PLAN-scope](reference/planning/intentions.md#plan-scope)).
- **L62:** a watchlist's channels are browser push and every enabled Delivery channel instance
  whose version declares how it reaches a person, by the account's email or by a handle from an
  identity claim (*MZK SMTP*, *Mailgun — requesters*, *MZK Slack* by `slack_id`, *MZK Teams* by
  `teams_upn`), each named by its instance and off until switched on; one that cannot reach the
  person says why beside its switch. Preferences → Notifications has, beside *Do not send
  notifications*, *No …* for browser push and each channel, and *No hook email* in place of
  turning off every current hook; a watchlist or hook switched on says when its kind is off for
  all. The Plugins drawer shows the declaration, and the mock's outboxes send per instance
  ([WATCH-delivery](reference/integrations/watchlists.md#watch-delivery),
  [WATCH-channel-off](reference/integrations/watchlists.md#watch-channel-off),
  [PLG-declares](reference/integrations/plugins.md#plg-declares),
  [WATCH-hook-preferences](reference/integrations/watchlists.md#watch-hook-preferences)).
- **L22:** properties in the frontend. A *Properties* page under Administration, with
  `property.define@any`, admin only, defines them: key, names in each UI language, what they are
  about, type and list, visibility, hand entry and its tier. The predefined page count, material
  type, shelf mark and title are edited, never deleted, and a deleted key is never defined again
  ([DOC-property](reference/model/documents.md#doc-property),
  [DOC-property-predefined](reference/model/documents.md#doc-property-predefined)). Each property
  brings `property.<key>.edit`, at `any` only and needing `iteration.read@any`, under its own
  heading in the role editor ([PERM-property-edit](reference/access/permissions.md#perm-property-edit)).
  The record pane on Documents, My Documents, Requests and Validations shows each
  readable property with every source, its tier, when it was observed and who set it, public
  ones only in public detail; holders enter a value there or, after *Select* on Documents, on
  every picked document, refused once an attempt is scanned, rerunning the checks when a rule
  reads it, logged, and firing `document.property_changed` or `iteration.property_changed`
  ([DOC-property-values](reference/model/documents.md#doc-property-values),
  [DOC-property-hand](reference/model/documents.md#doc-property-hand),
  [DOC-property-visibility](reference/model/documents.md#doc-property-visibility)). Those pages
  and the list editor's pool filter on each property by its type, with *no value* and facet
  counts, saved in watchlists as `p.<key>`
  ([DOC-property-filter](reference/model/documents.md#doc-property-filter)). An intention or a
  repeat adds conditions on properties to its scope, read on the digitized date for a digitized
  item, and generating draws only from the whole scope
  ([PLAN-scope](reference/planning/intentions.md#plan-scope)). Deleting a definition removes its
  values, grants, filters and conditions, and a system watchlist that loses one pauses
  ([DOC-property-delete](reference/model/documents.md#doc-property-delete)). The mock keeps the
  predefined four's values on the document itself.
- **L60:** the browser's permission is asked on Preferences → Watchlists after the person's
  watchlists moved there. A person added to a system
  watchlist's audience starts with push on, email and chat off
  ([WATCH-delivery](reference/integrations/watchlists.md#watch-delivery),
  [WATCH-system-change](reference/integrations/watchlists.md#watch-system-change)).
- **L21:** decided on 2026-10-16 that an Identifier instance recognises one of the six document
  identifier types and no other ([DOC-identifiers](reference/model/documents.md#doc-identifiers)).
- **L60, in part:** browser push as a third watchlist channel, a *Browser* switch on each
  watchlist, on by default. A browser is registered with the server once the person allows the
  site's notifications there, and again on each visit while allowed; nothing is pushed before
  that. Each push names the watchlist and the first three records that entered, the rest as
  *+N more*, batched per person and watchlist after 5 quiet seconds and at most 30 seconds after
  the first, without what was opened, and never under *Do not send notifications*. The mock shows
  the pushes from the open tab; `public/push-worker.js` shows them from a real push
  ([WATCH-delivery](reference/integrations/watchlists.md#watch-delivery),
  [WATCH-push](reference/integrations/watchlists.md#watch-push),
  [WATCH-do-not-send](reference/integrations/watchlists.md#watch-do-not-send)).
- **L21:** the Identifier plugin kind, with the built-in Pattern implementation (type, a label
  in each language, a regular expression, normalisation, an optional ISBN-10, ISBN-13 or ISSN
  checksum) and MZK's five predefined instances, editable but not deletable, their order deciding
  detection. The propose settings carry each type's recogniser and labels, which the dialog reads
  in place of the types fixed in the code; a type without a recogniser is taken when chosen and
  checked with the catalog lookup. The mock's ISBN and ISSN now pass their checksums
  ([DOC-identifiers](reference/model/documents.md#doc-identifiers),
  [DOC-lines](reference/model/documents.md#doc-lines),
  [PLG-kinds](reference/integrations/plugins.md#plg-kinds)).
- **L61:** the camera reads barcodes where the browser cannot: one photo per book, its code read
  by the barcode-reading Input plugin on the server and added like a scan, counted the same; a
  photo with no code says so. The browser's continuous reader stays where it exists
  ([ACT-ways-in](reference/access/acts.md#act-ways-in)).
- **L31:** each Custody instance is one rule, its condition the configuration and one request
  custody picked in its editor from those on User management, bound by id: a rename keeps it
  placing, and a deleted custody's rule places nothing until another is picked, which Plugins
  shows on the instance's row and drawer. The mock's *House rules* became one rule per custody
  ([ACCESS-custody-by-plugins](reference/access/custody.md#access-custody-by-plugins),
  [ACCESS-custody-rename](reference/access/custody.md#access-custody-rename),
  [ACCESS-custody-delete](reference/access/custody.md#access-custody-delete)).
- **Run history in tests:** the 80 generated runs that fill Tasks for scrolling are set apart
  from the hand-written runs in the tests, which no longer fail on them.
- **L58:** the propose dialog's ways in beside typing, pasting and a file: catalog search over
  the enabled Catalog adapters that search, with a record link or ID for those that cannot;
  continuous barcode scanning, a hardware scanner always and the camera while a camera Input
  instance is enabled (read with the browser's barcode reader); photo capture with candidates
  and why each matched. Each way, auto-detect included, follows its enabled plugin
  ([ACT-ways-in](reference/access/acts.md#act-ways-in)).
- **L31, in part:** each instance sets its property tiers, which registry states count as an
  existing copy, and a harvester's agent (name, entry point), in its editor and drawer; the
  implementation's declarations are the defaults, and *Move to v…* carries the instance's
  choices over. The Custody rule's custody stays open
  ([PLG-upgrade](reference/integrations/plugins.md#plg-upgrade),
  [REG-copy-not-gate](reference/integrations/registries.md#reg-copy-not-gate)).
- **L50:** the Link and Publication detector plugin kinds. *Set link…* takes a web address or a
  PID; an enabled Link instance (Kramerius, in the mock) turns a PID or its viewer's address into
  the canonical link, and without one only a web address is kept. A Publication detector run
  sets the links of digitized items as its agent, logged *Published* as *Set link…* is
  ([PLG-kinds](reference/integrations/plugins.md#plg-kinds),
  [ACT-publish](reference/access/acts.md#iterations)).
- **L32:** disabling a delivery channel counts the active hooks it stops and names them to anyone
  with `hook.read` ([PLG-delivery-hooks](reference/integrations/plugins.md#plg-delivery-hooks)).
  The "says what stops first" test still fails on the plug-in's run count (22, not 2), the same
  run fixture drift as the tasks baseline, untouched here.
- **L51:** Plugins lists the kinds in the order a document meets them, with no group headings
  ([PLG-kinds](reference/integrations/plugins.md#plg-kinds)).
- **L34:** message acts named for who they reach: *Message askers…* on a proposal and on a
  forbidden item, *Ask to overrule…* on a forbidden item for anyone who cannot overrule it,
  *Message manager…* on a project's page and *Message list author…* on Documents' Digitization
  card for a listed item. Neither the manager nor the list's author is offered a message to
  themselves ([MSG-recipients](reference/integrations/messaging.md#msg-recipients),
  [ACT-message](reference/access/acts.md#act-message)).
- **L6:** *Unlink* on each of a person's identities but the last, on User management; the person,
  their roles and history stay
  ([ACCESS-link-identity](reference/access/people.md#access-link-identity),
  [ACT-identity-unlink](reference/access/acts.md#user-management)).
- **L5:** *Suspend…* and *Restore* on a person on User management: login refused and roles kept
  but giving nothing while suspended; groups, history and open asks stay. Refused for an agent
  and when nobody could manage access after
  ([ACCESS-suspend](reference/access/people.md#access-suspend),
  [ACT-user-suspend](reference/access/acts.md#user-management)).
- **L14:** *Withdraw…* on the caller's own waiting ask, on Documents and My Documents; *Resume…*,
  *Cancel…* and *Overrule restriction…* in Documents' More ▾. Resume takes a held item off its
  list and back to the pool; an overrule keeps the rule's finding beside it
  ([ACT-withdraw](reference/access/acts.md#proposing),
  [ACT-resume](reference/access/acts.md#iterations),
  [ACT-overrule](reference/access/acts.md#iterations),
  [LC-ITER-resume](reference/lifecycles/iteration.md#lc-iter-resume)).
- **L40:** *Start now…* on a Planned list's page: its start date becomes today, logged *Started
  early* with the date it replaced. Its hooks wait for L33
  ([ACT-list-start](reference/access/acts.md#digitization-lists),
  [LC-LIST-start-now](reference/lifecycles/list.md#lc-list-start-now)).

### Built, 2026-10-15

- **L28:** decided on 2026-10-15. Intentions choose a mix directly: no tracking another
  intention's mix and no *Detach*, and the project and intention delete refusals over a tracked
  mix (`intention.tracked`) are gone. An intention's Mix page reads the mix it chose and links to
  Mixes to edit it ([PLAN-mix](reference/planning/mixes.md#plan-mix),
  [ACT-project-delete](reference/access/acts.md#projects),
  [LC-INT-delete](reference/lifecycles/intention.md#lc-int-delete)).
- **L41:** `intention.edit_overall` is gone, and with L28 the older path of editing an
  intention's own mix in place (*Edit mix…*, `intention.not_owner`); which mix Overall uses stays
  under `intention.edit@any` ([LC-INT-overall](reference/lifecycles/intention.md#lc-int-overall)).
- **L29:** an item's digitized date is the day its list was marked Done; the fallback to the
  list's last day is gone, so an item without a date counts as having none
  ([PLAN-digitized-date](reference/planning/intentions.md#plan-digitized-date)).
- **L30:** `mix.read` alone shows the house mix on Categories; whether curators get `mix.read` is
  a role choice ([PLAN-house-mix](reference/planning/intentions.md#plan-house-mix),
  [VIEW-categories-mix](reference/access/views.md#view-categories-mix)).

- **L59:** decided on 2026-10-15. When the catalog gives several records for an identifier, the
  propose dialog lists them, none picked, and each one picked becomes its own item
  ([DOC-records](reference/model/documents.md#doc-records)).

- **L48:** the document's field is `shelfMark`, shown as *Shelf mark*, and a shelf mark is an
  identifier type to propose by, which the catalog adapter resolves; it names a unit when the
  catalog puts it on one ([DOC-identifiers](reference/model/documents.md#doc-identifiers),
  [DOC-units](reference/model/documents.md#doc-units)).
- **L42:** the identifier type is `nbn`, labelled *NBN*; the Czech labels are to name it *ČNB*
  ([DOC-identifiers](reference/model/documents.md#doc-identifiers)).

- **L57:** decided on 2026-10-15. A batch is the submitter's, named by them, and has no source:
  an Input plugin only adds items, and one batch mixes the ways in. This replaces L55's typed
  batch; the header names who submitted it. The name is optional: the dialog shows the default,
  when it was submitted in the library's time, and the server gives it
  ([ENT-batch](reference/model/entities.md#ent-batch)).

- **L56:** decided on 2026-10-15. The shipped `curator` reads requests at `custody`, not `any`,
  so Requests shows them what their request custodies hold; `dig-curator` keeps `any`, as it plans
  every project ([ROLE-shipped](reference/access/roles.md#role-shipped)).

- **L44:** Proposals is *Requests* at `/requests`, proposal custody is *request custody*
  ([ACCESS-request-custody](reference/access/custody.md#access-request-custody)), and the code
  follows (`features/requests`, `api/requests`, `RequestRow`, `RequestCustody`); a proposal stays
  the word for an undecided request, so submitting keeps its names. The act is *Add…* for a
  holder of `request.decide` and *Propose…* for anyone else
  ([ACT-propose](reference/access/acts.md#proposing)).
- **L1:** `request.read` opens Requests within its scope, read-only; the server says per proposal
  whether `request.decide` reaches it, and a batch counts only what the caller may approve
  ([VIEW-requests](reference/access/views.md#view-requests)).

- **L54:** decided on 2026-10-15. An approved ask stops counting as the asker's own once its
  attempt is published or cancelled, so its asker can ask again; the ask is a new proposal
  ([LC-REQ-check](reference/lifecycles/request.md#lc-req-check)).
- **L55:** decided on 2026-10-15. Typed items alone make a *typed* batch; a file wins over the
  rest, and anything pasted makes a pasted list ([ENT-batch](reference/model/entities.md#ent-batch)).

- **L52:** *approve now* stores no mark: what has a copy, or is not yet checked, stays Pending
  like any other proposal, with no *held* status or note
  ([LC-REQ-approve-now](reference/lifecycles/request.md#lc-req-approve-now)).
- **L27:** an ask after a published or cancelled attempt is a new proposal, shown with the
  existing copy and approved as a rescan; the asker's own earlier ask still skips it
  ([LC-REQ-join](reference/lifecycles/request.md#lc-req-join)).
- **L20:** every submission is a batch, one item included; a batch is sent with its size and
  shown as one only from two items. The fixtures' single asks got batches of their own, and a
  single failed item is retried from its Adding card
  ([ENT-batch](reference/model/entities.md#ent-batch)).

- **L53:** reach and detail are separate. `request.read_own` became `request.read_mine` (`own` ·
  `project`) and opens My Documents in public detail; `iteration.read` opens Documents, which
  holds approved work only, every scope also reaching one's own asks. Each page has its own
  entry, the switch went, and `project-user` is public-only
  ([VIEW-documents-audience](reference/access/views.md#view-documents-audience)). Documents is
  still to be named for its stage in part 5 ([L37](#built-2026-11-02)).

- **L2:** Documents narrows to the scope of `iteration.read`: category custody at `custody`, the
  person's projects at `project`, everything at `any`
  ([VIEW-documents-audience](reference/access/views.md#view-documents-audience)).
- **L47:** the sixth shipped role, `project-user`, with the staff limits; the mock's `project-user`
  profile is u9 ([ROLE-shipped](reference/access/roles.md#role-shipped)).

- **L46:** a role must grant what its permissions need; the role editor ticks it, the server
  refuses a role without it (422 `role.requires`), and `project.decide` no longer reads by
  itself, so `curator` holds `project.read@any`
  ([PERM-requires](reference/access/permissions.md#perm-requires)).
- **L18:** saving a personal watchlist needs `watch`
  ([ACT-watchlist-save](reference/access/acts.md#watchlists)).
- **L45:** `watchlist.manage_shared` became `watchlist.manage_system`; it needs
  `iteration.read@any`, opens both Documents views and is offered every filter value
  ([WATCH-personal-system](reference/integrations/watchlists.md#watch-personal-system)).

- **L43:** `addition.*` became `request.read_ingest`, `request.retry` (`custody` · `any`, held
  by `curator` and `dig-curator` at `custody`) and `request.read_payload`; the `project.*`
  permissions moved to Requests; *Lists and planning* became *Planning*
  ([the catalog](reference/access/permissions.md#the-catalog),
  [ACT-retry-batch](reference/access/acts.md#request-review)).
- **L38:** the Validations entry shows with any of `validation.approve`,
  `validation.deny` or `validation.revoke`
  ([VIEW-validations](reference/access/views.md#view-validations)).

- **L164:** Aleph reads holding notes from 996 $p; MZK forbids digitization when a note says *nelze digi*, through the shipped `JqRestriction` implementation.
