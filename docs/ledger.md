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

### L96: Ids are UUIDv7

Rules: [DEC-0024](decisions/DEC-0024-ids-are-uuidv7.md).

Decided on 2026-11-26. Ids are `text`: counters made from the highest existing number (they collide
under concurrent creation and are reused after a delete), and prefixed or plain random UUIDs.
DEC-0024 makes every id a `uuid` v7 made by the application, with keys for roles, properties and
plugin implementations, numbers for lists, batches, runs and requests, and pickers wherever
configuration names a record. Its order of work lists the steps.

Built 2026-11-26 (L96a–d on `feat/uuid-ids`): `uuid` columns read as `String` through a jOOQ
converter; `Ids.next()` / `newId()` UUIDv7; numbers for lists, batches, runs and requests; seeds,
fixtures, tests and recordings converted by `seeds/tools/legacy-ids.ts`; a malformed id answers
404 (a filter value matches nothing). Remains: the category picker for configuration fields
(L96g, with [L97](#l97-plugin-texts-are-in-one-language)), and the reference's id examples
(hook payloads). → frontend.

### L98: Lists from Documents, and the pool filtered like Documents

Rules: [LC-LIST-pool](reference/lifecycles/list.md#lc-list-pool),
[ACT-list-create](reference/access/acts.md#digitization-lists), [ACT-list-save](reference/access/acts.md#digitization-lists),
[ROLE-limits](reference/access/roles.md#role-limits).

Decided on 2026-11-26. A planner who narrowed things down on Documents builds the list again in
the editor, whose pool has its own small filter (category, search, properties). To build:
- **The pool is Documents restricted to what a list can take**: the same query, filter bar,
  facets and watchlists; the pool's backend query becomes the documents query plus the pool
  condition ([LC-LIST-pool](reference/lifecycles/list.md#lc-list-pool)).
- **On Documents, with `list.create`**, beside *Set property* behind a divider: *Create list from
  selection* and *Add to list…* (a list that is not Done), each counting what it can take
  (*7 of 10*). The selection is the rows picked, or **all matching the filter**. An action that
  can take nothing is shown disabled with the reason. A list holds each document's current
  attempt.
- **The handover** to `/lists/new` (or the chosen list's editor) carries the items in the page
  transition and the browser session, never in the URL. The editor shows the items it could not
  take and why (not Ready, on another list, stopped by a gate), and its pool starts with the
  filter the planner had on Documents.
- **A list's size is limited per role**: `listItemLimit` beside the proposal limits, `null` for
  none; among the person's roles with `list.create`, the highest applies, or none if any sets
  `null`. Shipped: `dig-curator` 500, `admin` none. Creating, saving, adding and generating
  refuse a list over the limit (422 `list.too_large`); the generator stops at it. *All matching
  the filter* over the limit is disabled with the count and the limit.
→ frontend, backend, after L96.

### L99: A project's members see its name, and the project list keeps to its reach

Rules: [ACCESS-project-members](reference/access/custody.md#access-project-members),
[ACCESS-project-propose](reference/access/custody.md#access-project-propose),
[ACCESS-membership-not-capability](reference/access/custody.md#access-membership-not-capability),
[VIEW-projects](reference/access/views.md#view-projects),
[VIEW-gate](reference/access/views.md#view-gate),
[PERM-requires](reference/access/permissions.md#perm-requires).

Found on 2026-11-26: `GET /api/projects` answers every project, in full, to anyone signed in, a
reader included; it is how the propose dialog names the projects a member may propose into.
Meanwhile a member without `project.read` (the shipped `reader` and `staff`) can propose into a
project but cannot filter their own documents by it or see which of their asks belong to it.

Decided on 2026-11-26. Membership grants no reading of the project, but a member sees the
**name** of each project they are on:
- **The project list keeps to its reach**: in full the projects the person reads
  (`project.read` at its scope); as id, name and state only the projects they are on without
  it; nothing else. A reader on no project gets an empty list.
- **My Documents** offers a *Project* filter over the projects the person is on, and names the
  project of each ask made for one, in the row and in the detail.
- **The propose dialog** offers the projects the person is on, as now.
- **The member editor** says, for a member without `project.read`, that they may propose into
  the project and see it on their own documents, but not open it, and which role would let them;
  the member list marks them the same way (as
  [ACCESS-membership-not-capability](reference/access/custody.md#access-membership-not-capability)
  does for custodies).
- Opening the project, its numbers and other members' asks still need `project.read`.
→ frontend, backend, after L96.

### L103: Export profiles, and files from tasks

Rules: [PLG-kinds](reference/integrations/plugins.md#plg-kinds),
[VIEW-tasks](reference/access/views.md#view-tasks),
[VIEW-gate](reference/access/views.md#view-gate),
[HOOK-model](reference/integrations/hooks.md#hook-model),
[DEC-0021](decisions/DEC-0021-names-in-each-language.md),
[DEC-0024](decisions/DEC-0024-ids-are-uuidv7.md).

Decided on 2026-11-26. VERA exports nothing. To build:
- **A plugin kind, Export profile**: the implementation is a file format and what can be set in
  it; each instance is one named profile (names in each language), made by an administrator on
  Plugins only. Its configuration picks fields from the field catalog, their order and headings,
  and the format's options; a fixed format (a scanner work order) picks its own fields. A
  profile declares which records it takes (documents, a list's members, tasks).
- **The field catalog**: the fields an export can take, each with a stable name
  (`document.title`, `document.catalogId`, `iteration.shelfMark`, `iteration.pages`,
  `iteration.category`, `iteration.priority`, `list.number`, `request.number`,
  `request.askerCount`, `property.<key>`…) and an audience (public or staff), versioned in the
  plugin API. Fields are chosen with a picker (a typed configuration field, DEC-0024) labelled in
  each language ([L97](#l97-plugin-texts-are-in-one-language)).
- **Exporting is reading**: no permission of its own; a person exports what the view shows them,
  at their scope and in their audience. A field outside their audience stays empty and the export
  says it was left out. A size limit per role, as
  [L98](#l98-lists-from-documents-and-the-pool-filtered-like-documents)'s list limit.
- **Where**: *Export…* on Documents, Requests, Documents Validations and Tasks (the selection or
  all matching the filter, as L98), and on a digitization list (its members); only the profiles
  that take those records are offered.
- **Always a task**: an export is a run on Tasks, whose result is the file. **A run may keep
  result files** in general: listed on the run with a download, kept as long as the run (90 days,
  failed 365), and the person is told when it is ready.
- **Hooks attach a profile's file**: a hook may name an export profile; its delivery carries the
  file made from the event's subject (a list's members when the list is created), through any
  Delivery channel that takes files (mail, SFTP).
- **Shipped**: `CsvExport` (UTF-8 with a BOM, so spreadsheet programs read Czech) and
  `XlsxExport`, with ready-made profiles in the installation seed (*For scanning*: shelf mark,
  barcode, title, unit, pages, sorted by shelf mark; *Overview*: title, category, priority,
  project, status, pages, list). An MZK scanner work order as its own implementation waits for
  what MZK's scanner operators expect.
→ backend, frontend, after L98 and L97.

### L97: Plugin texts are in one language

Rules: [DEC-0025](decisions/DEC-0025-texts-fall-back-to-english.md), [DEC-0021](decisions/DEC-0021-names-in-each-language.md),
[UI-language](reference/ui/navigation.md#ui-language),
[PLG-api-kinds](reference/integrations/plugin-api.md#plg-api-kinds).

Found on 2026-11-26: a Czech reader sees *Kontroluje se: The extent recorded does not match what
was scanned.* The texts a plugin supplies reach people in the one language the plugin wrote them
in: a validation defect's public and internal text, the labels of the rules a descriptor declares,
the `why` of a restriction finding, a classifier suggestion and a list generator's pick, and what
a photo reading says. A plugin's configuration fields have no text at all: the descriptor gives
each only `key`, `isSecret` and `isRequired`, so the instance editor labels them with the raw key
(`oai_url`, `password_min`) and explains nothing; each wants a label and a short help with an
example, in each language, written in the descriptor by the plugin's author (typed fields with
pickers are [DEC-0024](decisions/DEC-0024-ids-are-uuidv7.md)'s). DEC-0021 gives names a text per
language, but not these. (An Identity instance's login label is a name an administrator gives,
not a plugin text: see L101, built.)

Decided on 2026-11-26 ([DEC-0025](decisions/DEC-0025-texts-fall-back-to-english.md)): plugins
write each text as a map of language to text, English always among them (a package without it
is refused on upload); VERA shows the viewer's language, else English, else the first it has.
Names an administrator gives take the same fallback. The rules to change:
[UI-names](reference/ui/navigation.md#ui-names) (the fallback),
[PLG-api-kinds](reference/integrations/plugin-api.md#plg-api-kinds) and the descriptor (texts as
maps). → backend, frontend, after L96.

### L104: A deployment wizard

Rules: [OBS-pipeline](reference/integrations/observability.md#obs-pipeline) (and
[INSTALLATION.md](../INSTALLATION.md), which it follows).

Decided on 2026-11-26. A first deployment means writing a seed and a stack's configuration by
hand. To build:
- **One self-contained page**, `deploy-wizard.html` (its scripts and styles inside, no server
  and no network needed), built for each release with the seed schema and the plugin
  descriptors of that release (`make deploy-wizard`).
- **A shared profile, asked once**: the library, the address people open, the first
  administrator's email, what it connects (Aleph bases, Kramerius, mail, the login provider with
  group mappings: this becomes the seed, extending `installation`), observability. **Save** and
  **Load** keep the profile as one JSON file.
- **Paths with numbered steps**: bare metal, Docker Compose and Helm, each with its files to download
  (`.env` or `values.yaml` and the secret command, the seed) and its commands to copy, then the
  first start, the checks, the first login and what follows it (plugin secrets on Plugins,
  resuming the catalog mirror, the observability ingestion key).
- **The wizard never handles a secret**: the files leave each one empty, and a step lists each
  with its file and how to fill it (`openssl rand -base64 32`, a password of 12 characters or
  more). Plugin secrets are set on Plugins after the first login.
- **Empty or weak secrets are refused before VERA runs**: Compose already stops on an empty one
  (`${…:?}`); the chart uses `required` and gains a `values.schema.json` that Helm checks on every
  install and upgrade (the first administrator's password at least 12 characters, the watchlist
  link key at least 32, an email, a public URL with `https://` or `http://localhost`). With
  `vera.existingSecret` Helm cannot see them, so **the backend checks at start-up** that each
  required secret is present and long enough, and refuses to start naming the variable.
- **Checked before download**: the seed against the seed schema, required fields from the plugin
  descriptors.
- **Helm takes a custom seed file**: `vera.installationSeedFile`, mounted from a ConfigMap; Compose
  mounts the file. INSTALLATION.md points to the wizard as the easy way.
- **Bare metal** is documented: a chapter in INSTALLATION.md and its path in the wizard, which
  generates `vera.env`, systemd units for the API and the worker, and an nginx configuration
  doing what the frontend image's does (`/api`, `/otel`, `/telemetry.json`, the client's
  routes). Each release attaches a **tarball** (`make dist`): the backend jar, the plugin
  packages, the contract files, the built client and the seeds.
- **Where the page lives**: in the repository (built by `make deploy-wizard`) and on each
  release's page, beside the tarball. VERA does not serve it.

Built 2026-11-26 (L104a): the wizard, `deploy/bare-metal/`, `make dist`, the chart's
`values.schema.json`, `required` secrets and `vera.installationSeedFile`, INSTALLATION.md's
quick way and bare-metal chapter. Built 2026-11-27 (L104b): with the installation enabled, the
backend refuses to start when a required secret is missing or too weak, naming each variable.

### L105: Chaos and load tests

Rules: [INSTALLATION.md](../INSTALLATION.md),
[ACCESS-one-decision](reference/access/custody.md#access-one-decision),
[OBS-pipeline](reference/integrations/observability.md#obs-pipeline).

Decided on 2026-11-26. Nothing tests how VERA behaves when a dependency fails or under load. To
build, beside the Compose project, run before releases or nightly (not in `make test`):
- **`make chaos`**: a `chaos` profile in `deploy/compose` puts **Toxiproxy** between the API and
  the worker and PostgreSQL, and between VERA and a stand-in catalog serving the recorded Aleph
  answers (`backend/plugins/recorded`). A Bun runner starts the stack, acts through the API, injects
  a fault, removes it and checks what VERA did during and after. Scenarios, all of them: the
  database down 5–10 s and slow (2 s); the catalog down during a mirror sync, down while
  proposing, and flaky; the worker killed mid-job (the job runs again, no effect twice); the API
  restarted (sessions hold); the collector down (VERA unaffected); the mail server down
  (deliveries retried). Added 2026-11-26: the login provider down (local accounts and existing
  sessions unaffected), Kramerius down or slow during registry checks (*check failed*, retried,
  blocking nothing), two workers at once (each job exactly once), a worker away for 10 minutes
  (the backlog drained, schedules not fired many times over), a plugin that hangs (its call times
  out by the instance's `timeout`), the database out of connections, a long lock on a busy table,
  two APIs starting at once on an empty database (one migrates, the other waits), and, nice to
  have, the database's disk full. The expected behaviour is learned from the first runs; each
  failing scenario becomes its own entry.
- **Later, in k3d**: CloudNativePG failover (the primary lost), which Compose cannot show.
- **`make load`**: **k6** against the Compose stack with the production images and observability
  on, on generated data only (`seeds/tools/seed-volume.ts`) at **1×, 10×, 50× and 100×**.
  Scenarios: browsing (staff moving through Documents, Requests and Validations with filters,
  facets, search and details), proposing in bursts, deciding the same proposals at once (exactly
  one decision wins), planning (generating and saving large lists), background work during
  browsing (a full mirror sync and thousands of checks), a spike (0 to 200 users in a minute) and
  an hour's soak.
- **Budgets**, failing a run: at 50 concurrent staff, list pages p95 < 500 ms, details
  p95 < 300 ms, errors < 0.1 %, no growth of memory or database connections over the soak.
- **Plots for the documentation**: each load run writes its results as data and as charts
  (latency percentiles and throughput per scenario against the data size 1× to 100×, and over
  time for the spike and the soak), kept in `docs/develop/performance.md` with the date, the
  version and the machine they were measured on.
→ deployment, backend.

### L106: API fuzzing, mutation testing and plugin properties

Rules: [PLG-api-outcome](reference/integrations/plugin-api.md#plg-api-outcome),
[PLAN-generate](reference/planning/generation.md#plan-generate), and the contract
(`contract/openapi.json`).

Decided on 2026-11-26. Beside [L105](#l105-chaos-and-load-tests):
- **`make fuzz`: Schemathesis** against the testing backend with the base seed, driven by
  `contract/openapi.json`, logged in as reader, curator and admin in turn: no 5xx, every answer
  matching its schema, every status among the documented ones. A short run in the release checks,
  a long one nightly. Each finding becomes its own entry.
- **Mutation testing**, run before a release, not in `make test`: **PIT** on the backend's pure
  logic (`domain`: status, permissions, planning, generation; the pure parts of access and
  custody) and on **the shipped plugins** (Aleph OAI parsing, MARC reading, Kramerius state
  mapping, `PriorityThenMix`, `JqCustody`, the `MaterialType` and `ShelfMarkToSize` tables, the
  SMTP message); **Stryker** on `domain/` and `contract/src/queries/`. The surviving mutants become
  test tasks.
- **Plugin properties (jqwik)**: `PriorityThenMix` never exceeds a share by more than its
  tolerance and slack, never lists a document twice, reports a shortfall when a share cannot be
  filled; a table either parses or is refused cleanly. **Malformed answers** (broken, truncated,
  not XML or JSON) fed to every parser end in the plugin API's outcomes (*unavailable*,
  *refused*), never an unexpected exception.
- Locust is not used: k6 (L105) covers load.
Built 2026-11-26 (L106a): `make fuzz`. Built 2026-11-27 (L106c): `make mutation` (PIT on the domain
and the shipped plugins, Stryker on `domain/` and `contract/src/queries/`, a dated summary). First
scores: PIT domain 84 %, Stryker contract queries 31 % (the queries are mostly exercised by client
tests, which Stryker does not run). → backend, deployment.

### L108: The API answers 500 while the database is away

Found on 2026-11-27 by `make chaos` (`db-down`): with PostgreSQL unreachable for a few seconds,
`/api/…` answers 500 `contract.response`; once it is back VERA recovers without a restart. A
person should read that VERA is briefly unavailable: 503 with a problem saying so (and a
`Retry-After`), the client showing it as a passing outage, not an error. → backend, frontend.

### L109: A long lock on a busy table makes requests hang

Found on 2026-11-27 by `make chaos` (`table-lock`): while a session holds
`LOCK TABLE requests IN ACCESS EXCLUSIVE MODE` for 30 s, a request touching requests does not
answer within 10 s; unrelated pages keep working. Requests should end within a bound: a
`lock_timeout` and a `statement_timeout` on the application's connections (a few seconds for
reads), answering 503 like L108 when one is hit. → backend.

### L110: PriorityThenMix fills a share beyond what the reference allows

Found on 2026-11-27 by the plugin properties (L106b): `PriorityThenMix` adds a fixed slack of 50
pages (`PAGE_SLACK`) on top of a share's tolerance, so 132 pages asked can give 139 with a 5 %
tolerance. [PLAN-generate-mix](reference/planning/generation.md#plan-generate-mix) names only the
tolerance. Decide: the reference names the slack (and why: a document is never split), or the
plugin drops it. The property waits `@Disabled` in `PriorityThenMixTests`. → backend.

### L111: A broken jq expression throws in JqCustody

Found on 2026-11-27 by the plugin properties (L106b): an expression that does not parse
(`.document.type ==`) throws `IllegalArgumentException` from `JqCustody` instead of answering
the plugin API's *refused* outcome; saving the instance should refuse it too. The property waits
`@Disabled`. → backend.

### L112: A plugin checks its own configuration when an instance is saved

Found on 2026-11-27 while building L111: VERA checks an instance's configuration only against the
descriptor's fields (present, required, secret), so a JqCustody expression that does not parse,
an unreachable URL or a malformed table is saved and fails at its first call. The plugin API
should let an implementation check a configuration (an optional `check(configuration)` answering
field errors), and saving an instance refuse it 422 `plugin.config_invalid` with those errors;
the shipped plugins implement it where they parse something (JqCustody, MaterialType,
ShelfMarkToSize, the URLs of Aleph and Kramerius). → backend, frontend.

## For the frontend, the backend and deployment

The engine these entries once waited on is retired
([DEC-0023](decisions/DEC-0023-the-engine-is-retired.md)); what it was left, the backend does.

### L7: Access and planning changes are not logged

Rules: [ACCESS-provenance](reference/access/people.md#access-provenance),
[LOG-subjects](reference/model/log.md#log-subjects),
[OBS-audit](reference/integrations/observability.md#obs-audit),
[OBS-audit-delivery](reference/integrations/observability.md#obs-audit-delivery).

Changes on Plugins, Hooks and Schedules are recorded nowhere (`TODO(rrandiak)` in
`mocks/access.ts`). Users & Groups, first login, the mappings at login and sign-up record their
configuration codes in the engine (built 2026-11-03), and the engine sends them to the
collector. Categories, intentions, repeats and mixes record theirs in the backend (built
2026-11-09); the mock records none. The backend sends its ordered `audit_outbox` to the collector
and deletes rows only after acceptance (built 2026-11-13).

Decided on 2026-10-30 ([DEC-0018](decisions/DEC-0018-one-event-catalogue.md)): they go to the
Audit stream in ClickStack, not to the log, with the configuration codes of the
[catalogue](reference/model/events.md#configuration); no History card on the admin pages. The
backend's durable outbox and worker sender are built; the collector's
audit table with no expiry, and ready-made HyperDX dashboards remain. The mock records nothing.
The collector's table and dashboards come with deployment. Plugins, Hooks and Schedules record theirs in the backend (built 2026-11-12). →
deployment.

### L70: Entry links

Rules: [ACT-entry-link](reference/access/acts.md#act-entry-link),
[ENT-batch](reference/model/entities.md#ent-batch),
[ACCESS-login-return](reference/access/people.md#access-login-return).

Decided on 2026-10-29 ([DEC-0015](decisions/DEC-0015-public-requests-by-entry-link.md)). VERA
takes over Tlačítko digitalizovat. The real `EntryLink` plugin against the portal remains in step 5
of [the order of work](develop/backend.md#order-of-work).

### L72: Observability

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

Remains: the reverse proxy's own Access stream (the web server has no OpenTelemetry module), and
client usage kept 13 months ([OBS-retention](reference/integrations/observability.md#obs-retention)):
the collector keeps every table 30 days. → deployment.

## Done

### Built, 2026-11-27

- **L108:** database connection failures answer 503 `unavailable` with `Retry-After`, and the
  client names the outage.
- **L109:** PostgreSQL lock and statement timeouts answer 503 `unavailable` within their bounds.
- **L111:** JqCustody answers a broken jq expression with the plugin API's *refused* outcome
  (`plugin.config_invalid`) instead of throwing; refusing it on save waits for L112.
- **L107:** what the first fuzz run found: every error answer is a problem (`/error` answers
  through it, 401 carries `unauthenticated`), `GET /api/access/roles/{id}/impact` exists, a NUL
  character, an empty query parameter name, a number beyond 64 bits and unknown keys in the
  request bodies Schemathesis broke are refused before a controller.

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
  The record pane on Documents, My Documents, Requests and Documents Validations shows each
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
  custody picked in its editor from those on Users & Groups, bound by id: a rename keeps it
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
- **L6:** *Unlink* on each of a person's identities but the last, on Users & Groups; the person,
  their roles and history stay
  ([ACCESS-link-identity](reference/access/people.md#access-link-identity),
  [ACT-identity-unlink](reference/access/acts.md#users--groups)).
- **L5:** *Suspend…* and *Restore* on a person on Users & Groups: login refused and roles kept
  but giving nothing while suspended; groups, history and open asks stay. Refused for an agent
  and when nobody could manage access after
  ([ACCESS-suspend](reference/access/people.md#access-suspend),
  [ACT-user-suspend](reference/access/acts.md#users--groups)).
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
- **L38:** the Documents Validations entry shows with any of `validation.approve`,
  `validation.deny` or `validation.revoke`
  ([VIEW-validations](reference/access/views.md#view-validations)).
