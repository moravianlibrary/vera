# Java conventions

These conventions describe the backend at step 7. Each item points to its source.

- **Modules and packages:** `backend/settings.gradle.kts` includes `plugin-api`, `domain`, `app`
  and `testing`. `backend/app/src/main/java/cz/mzk/vera/login/` is a feature package; shared
  code lives in `session`, `events` and `web`, with test controls in `testing/control`. The
  shared list package is `listing`; features include `documents`, `requests`, `proposals`,
  `iterations`, `validations`, `ingest`, `jobs`, `lists`, `projects`, `properties` and
  `intentions`. B9 describes module roles in
  `docs/develop/backend.md`. A module's base package is
  its API: name modules plainly in `allowedDependencies`, without `@NamedInterface` on a base
  package or an `api` subpackage
  (`backend/app/src/main/java/cz/mzk/vera/login/package-info.java`,
  `backend/app/src/main/java/cz/mzk/vera/access/package-info.java`,
  `backend/app/src/main/java/cz/mzk/vera/documents/package-info.java`,
  `backend/app/src/main/java/cz/mzk/vera/requests/package-info.java`).
- **Feature files:** endpoints are declared in `contract/src/endpoints.ts`. Each act has a command
  class with one `@Transactional` method per act; reads belong in `*Queries`. Examples include
  `LoginCommands`, `SignUpCommands`, `AccessUserCommands`, `AccessRoleCommands`,
  `AccessGroupCommands`, `RequestDecisions` and `ProposalSubmit`. Controllers stay thin: no
  `DSLContext`, generated tables, clock or randomness. They call commands and map an act's
  outcome to HTTP status
  (`backend/app/src/main/java/cz/mzk/vera/login/LoginController.java`,
  `backend/app/src/main/java/cz/mzk/vera/access/AccessUsersController.java`,
  `backend/app/src/main/java/cz/mzk/vera/requests/RequestsController.java`,
  `backend/app/src/main/java/cz/mzk/vera/proposals/ProposalController.java`).
- **Transactions and events:** `EventRecorder` writes in the command's transaction and opens no
  transaction of its own. Record acts with `EventRecorder.recordAct`; build their changes with
  `EventChanges` (`backend/app/src/main/java/cz/mzk/vera/events/EventRecorder.java`,
  `backend/app/src/main/java/cz/mzk/vera/events/EventChanges.java`).
- **Reads and stored values:** reads are SQL over stored values. `DocumentStates.recompute` stores
  status and recomputes it in the act's transaction; the seed loader computes it as it loads
  (`backend/app/src/main/java/cz/mzk/vera/documents/DocumentStates.java`,
  `backend/testing/src/main/java/cz/mzk/vera/testing/seeds/RecordsSeedLoader.java`). Property
  values in use are stored in `document_property_values`
  (`backend/app/src/main/java/cz/mzk/vera/documents/DocumentStates.java`). A plugin's answer at
  write time is stored, including custody placements and a classifier's suggestion. Runs ask
  again when those values need refreshing; reads do not call the plugins
  (`backend/app/src/main/java/cz/mzk/vera/requests/RequestPlacements.java`,
  `backend/app/src/main/java/cz/mzk/vera/requests/RequestSuggestions.java`).
- **Reads across features:** a query may join another feature's tables read-only; writes go through
  the owning feature's commands. Dependencies point from `proposals` to `requests` to `documents`,
  never back. When a lower module must react to a higher one, it publishes an event for the higher
  module to handle with `@TransactionalEventListener(BEFORE_COMMIT)` instead of depending on it.
  `BatchQueries` lives in `documents` to keep that direction; `access.CustodyDeleted` is handled by
  `tasks.CustodyDeletedListener`
  (`backend/app/src/main/java/cz/mzk/vera/documents/package-info.java`,
  `backend/app/src/main/java/cz/mzk/vera/requests/package-info.java`,
  `backend/app/src/main/java/cz/mzk/vera/proposals/package-info.java`,
  `backend/app/src/main/java/cz/mzk/vera/documents/BatchQueries.java`).
- **The list layer:** `ListFilter`, `Filters.allBut`, `FacetSource`, `Facets` and `ListQuery` are
  shared by Documents and Requests; `domain/listing/Listing` supplies slices, first-appearance
  facet value order and group headers. A page uses one ordered-ids query, one grouped query per
  facet, then reads records for the slice only. Facet values follow first appearance in
  `documents.position` order. `localeCompare` ordering uses PostgreSQL's ICU collation
  (`backend/app/src/main/java/cz/mzk/vera/listing/ListFilter.java`,
  `backend/app/src/main/java/cz/mzk/vera/listing/Filters.java`,
  `backend/app/src/main/java/cz/mzk/vera/listing/FacetSource.java`,
  `backend/app/src/main/java/cz/mzk/vera/listing/Facets.java`,
  `backend/app/src/main/java/cz/mzk/vera/listing/ListQuery.java`,
  `backend/domain/src/main/java/cz/mzk/vera/domain/listing/Listing.java`,
  `backend/app/src/main/java/cz/mzk/vera/documents/DocumentQueries.java`,
  `backend/app/src/main/java/cz/mzk/vera/requests/RequestQueries.java`,
  `backend/app/src/main/java/cz/mzk/vera/requests/RequestGrouping.java`).
- **One of each:** hash session tokens with `SessionFilter.hashOf`; read Identity instances through
  `IdentityInstances`; held roles and grants through `HeldAccessQueries`; allocate IDs through
  `RecordIds` and `UserIds`; represent an act with `ActResult`; use `Passwords` for password
  operations. `DocumentRecords.recordsOf` reads records; `DocumentRedaction` redacts them;
  `DocumentHistory` reads their events. `RequestRows` defines a row and its asks and custodies;
  `RequestReach` defines its reach; `RequestPluginInput` builds plugin inputs. `ProposalCheck`
  checks proposed items. `RequestDecisions.insertIteration` and `approveRow` share iteration
  insertion and approval. `BatchQueries` reads batches; `Categories` provides category lineage.
  Permission and refusal names live in `DocumentCodes` and `ProposalCodes`
  (`backend/app/src/main/java/cz/mzk/vera/session/SessionFilter.java`,
  `backend/app/src/main/java/cz/mzk/vera/login/IdentityInstances.java`,
  `backend/app/src/main/java/cz/mzk/vera/session/HeldAccessQueries.java`,
  `backend/app/src/main/java/cz/mzk/vera/session/RecordIds.java`,
  `backend/app/src/main/java/cz/mzk/vera/session/UserIds.java`,
  `backend/app/src/main/java/cz/mzk/vera/access/ActResult.java`,
  `backend/app/src/main/java/cz/mzk/vera/login/Passwords.java`,
  `backend/app/src/main/java/cz/mzk/vera/documents/DocumentRecords.java`,
  `backend/app/src/main/java/cz/mzk/vera/documents/DocumentRedaction.java`,
  `backend/app/src/main/java/cz/mzk/vera/documents/DocumentHistory.java`,
  `backend/app/src/main/java/cz/mzk/vera/requests/RequestRows.java`,
  `backend/app/src/main/java/cz/mzk/vera/requests/RequestReach.java`,
  `backend/app/src/main/java/cz/mzk/vera/requests/RequestPluginInput.java`,
  `backend/app/src/main/java/cz/mzk/vera/proposals/ProposalCheck.java`,
  `backend/app/src/main/java/cz/mzk/vera/requests/RequestDecisions.java`,
  `backend/app/src/main/java/cz/mzk/vera/documents/BatchQueries.java`,
  `backend/domain/src/main/java/cz/mzk/vera/domain/categories/Categories.java`,
  `backend/app/src/main/java/cz/mzk/vera/documents/DocumentCodes.java`,
  `backend/app/src/main/java/cz/mzk/vera/proposals/ProposalCodes.java`).
- **Step 4's shared operations:** `HeldScopes.reachesIteration` is the iteration reach;
  `IterationAccess.actionableIteration` checks the current attempt and reach. `IterationCheckRun`
  calls Validation and Restriction for ingest and recheck alike. `IngestQueue.queue` writes the
  ingest job, and `RequestDecisions.insertIteration` queues it in the creating transaction
  (`backend/app/src/main/java/cz/mzk/vera/session/HeldAccessQueries.java`,
  `backend/app/src/main/java/cz/mzk/vera/iterations/IterationAccess.java`,
  `backend/app/src/main/java/cz/mzk/vera/iterations/IterationCheckRun.java`,
  `backend/app/src/main/java/cz/mzk/vera/ingest/IngestQueue.java`,
  `backend/app/src/main/java/cz/mzk/vera/requests/RequestDecisions.java`).
- **Date-driven moves:** the act that sets a list's start day queues a `list.start` job due that
  day; the job does nothing if the list is gone, Done or its start day moved, and its derived
  `list.started` event is never logged. Creating or saving a repeat queues `intention.repeat` for
  its next period start; a stale job does nothing, and a late run makes only the current period's
  occurrence (`backend/app/src/main/java/cz/mzk/vera/lists/ListCommands.java`,
  `backend/app/src/main/java/cz/mzk/vera/lists/ListStartJob.java`,
  `backend/app/src/main/java/cz/mzk/vera/intentions/IntentionCommands.java`,
  `backend/app/src/main/java/cz/mzk/vera/intentions/RepeatQueue.java`,
  `backend/app/src/main/java/cz/mzk/vera/intentions/IntentionRepeatJob.java`).
- **Matching through a page's own query:** test a record against a saved filter with that page's
  own conditions narrowed to its id. Documents, requests and validations expose `matches` for
  this; small pages may be read whole
  (`backend/app/src/main/java/cz/mzk/vera/documents/DocumentQueries.java`,
  `backend/app/src/main/java/cz/mzk/vera/requests/RequestQueries.java`,
  `backend/app/src/main/java/cz/mzk/vera/validations/ValidationQueries.java`,
  `backend/app/src/main/java/cz/mzk/vera/watchlists/WatchlistQueries.java`).
- **Plugin calls on a read:** generation calls the List generator with no transaction open; an
  unavailable, timed-out or unfit answer returns 503 (`backend/app/src/main/java/cz/mzk/vera/lists/ListPlanningQueries.java`,
  `backend/app/src/main/java/cz/mzk/vera/pluginhost/PluginCalls.java`).
- **Step 5's single owners:** `intentions.CountingReads` loads the counting data once;
  `ProjectIntentionWrites` owns writes to a project's intention; `documents.PropertyDefinitions`
  is the one property definitions reader; and `HeldScopes.reachesProject` is the one project
  reach rule. Project rejection settles its proposals through
  `RequestDecisions.declineProjectAsks`. Domain states and verdicts are enums, and counting
  keeps intention scope conditions over stored property values
  (`backend/app/src/main/java/cz/mzk/vera/intentions/CountingReads.java`,
  `backend/app/src/main/java/cz/mzk/vera/intentions/ProjectIntentionWrites.java`,
  `backend/app/src/main/java/cz/mzk/vera/documents/PropertyDefinitions.java`,
  `backend/app/src/main/java/cz/mzk/vera/session/HeldAccessQueries.java`,
  `backend/app/src/main/java/cz/mzk/vera/requests/RequestDecisions.java`,
  `backend/domain/src/main/java/cz/mzk/vera/domain/lists/Lists.java`,
  `backend/domain/src/main/java/cz/mzk/vera/domain/intentions/Intentions.java`).
- **Step 6's single owners:** `ProjectIntentionWrites` is the one intention writer shared by
  intention and project acts; `mixes.MixRefinements` writes mix revisions for refine and drop;
  `categories.CategoryReads` reads the category tree
  (`backend/app/src/main/java/cz/mzk/vera/intentions/ProjectIntentionWrites.java`,
  `backend/app/src/main/java/cz/mzk/vera/mixes/MixRefinements.java`,
  `backend/app/src/main/java/cz/mzk/vera/categories/CategoryReads.java`).
- **Response shape:** omit a nullable field the mock leaves out; in particular, omit `mixRevision`
  when it is unpinned instead of answering `null`. Build response maps as `LinkedHashMap` in
  contract key order (`backend/app/src/main/java/cz/mzk/vera/intentions/IntentionReads.java`,
  `backend/app/src/main/java/cz/mzk/vera/intentions/IntentionTemplatesController.java`,
  `backend/app/src/main/java/cz/mzk/vera/categories/CategoryReads.java`).
- **Jobs:** `Jobs.enqueue` uses the caller's transaction. A kind is a typed `JobKind<T>`; its
  `call` runs outside a transaction and its `apply` inside. Chunked plugin runs queue their next
  chunk from the `Clock`; reset queues no job, as `list.start`, `intention.repeat` and
  `schedule.fire` show. Every recorded hookable event queues `hook.match` and `watchlist.match`.
  A stale job writes nothing. The worker polls under `vera.jobs.poll` and reads the role once as
  `VeraRole`; tests run jobs through the controls
  (`backend/app/src/main/java/cz/mzk/vera/jobs/Jobs.java`,
  `backend/app/src/main/java/cz/mzk/vera/jobs/JobKind.java`,
  `backend/app/src/main/java/cz/mzk/vera/jobs/JobRunner.java`,
  `backend/app/src/main/java/cz/mzk/vera/jobs/JobWorker.java`,
  `backend/app/src/main/java/cz/mzk/vera/jobs/VeraRole.java`,
  `backend/app/src/main/java/cz/mzk/vera/ingest/IngestJob.java`,
  `backend/app/src/main/java/cz/mzk/vera/tasks/PluginRunJob.java`,
  `backend/app/src/main/java/cz/mzk/vera/tasks/RunKind.java`,
  `backend/app/src/main/java/cz/mzk/vera/tasks/CatalogRunKind.java`,
  `backend/app/src/main/java/cz/mzk/vera/tasks/CheckRunKind.java`,
  `backend/app/src/main/java/cz/mzk/vera/tasks/HarvestRunKind.java`,
  `backend/app/src/main/java/cz/mzk/vera/tasks/PublicationDetectorRunKind.java`,
  `backend/app/src/main/java/cz/mzk/vera/tasks/PlacingRunKind.java`,
  `backend/app/src/main/java/cz/mzk/vera/events/EventRecorder.java`,
  `backend/testing/src/main/java/cz/mzk/vera/testing/control/ControlController.java`).
- **Deployment settings:** values whose wrong default would be unsafe come from the environment
  with no default. Empty signing keys and trusted certificates refuse the operation that needs
  them; the test profile supplies them. Public links use `web.PublicUrl`; secrets are never logged
  (`backend/app/src/main/java/cz/mzk/vera/pluginhost/PluginSignatures.java`,
  `backend/app/src/main/java/cz/mzk/vera/watchlists/RealPushSender.java`,
  `backend/app/src/main/java/cz/mzk/vera/web/PublicUrl.java`,
  `backend/testing/src/main/resources/application-test.yaml`).
- **Test delivery doubles:** under the test profile, the capturing push sender and fake delivery
  channels write to the outbox lists at `/_engine/outbox`
  (`backend/testing/src/main/java/cz/mzk/vera/testing/watchlists/CapturingPushSender.java`,
  `backend/testing/src/main/java/cz/mzk/vera/testing/fakes/FakeRecords.java`,
  `backend/app/src/main/java/cz/mzk/vera/events/Outbox.java`,
  `backend/testing/src/main/java/cz/mzk/vera/testing/control/ControlController.java`).
- **The reference without an engine:** the mock's functions are held to the pure rules by the
  shared case files in `domain/cases/iterations/` and `domain/cases/validations/`
  (`frontend/src/mocks/iterations.ts`, `frontend/src/mocks/validations.ts`,
  `domain/src/iterations.ts`, `domain/src/validations.ts`,
  `domain/cases/iterations/`, `domain/cases/validations/`).
- **Fakes:** they answer from the seed as `fakes.md` says. Tests arrange a case through seed data
  (a seed patch in test resources), never by editing a row a plugin would answer again. A patch's
  rows replace whole rows, so include every field; its `faults` names only the kinds the test makes
  fail. Production code never names the test profile or carries a test-only header
  (`docs/develop/fakes.md`, `backend/testing/src/main/java/cz/mzk/vera/testing/seeds/SeedReader.java`,
  `backend/testing/src/main/java/cz/mzk/vera/testing/fakes/FakeIngest.java`,
  `backend/testing/src/test/resources/`).
- **Problems:** `ProblemShapeAdvice` writes the problem shape without an `instance`, as the
  engine does (`backend/app/src/main/java/cz/mzk/vera/web/ProblemShapeAdvice.java`).
- **Style:** use imports, never inline qualified names; put one statement on each line; every `if`
  has braces and its body on its own line. Do not write `if (...) return ...;` or put several
  fields or assignments on one line. Wrap jOOQ chains with one `.set` or `.and` per line when they
  do not fit. Put a short `//` rule comment at the top of a class, not Javadoc, when it cites a
  rule. Keep lines to about 110 characters. Use two-space indentation in `domain` and four spaces
  in `app` and `testing`
  (`backend/app/src/main/java/cz/mzk/vera/access/AccessUserCommands.java`,
  `backend/domain/src/main/java/cz/mzk/vera/domain/access/Access.java`,
  `backend/app/src/main/java/cz/mzk/vera/login/SignUpQueries.java`,
  `backend/app/src/main/java/cz/mzk/vera/requests/RequestDecisions.java`,
  `backend/testing/src/test/java/cz/mzk/vera/requests/RequestDecisionTests.java`).
- **Shared rule cases:** register each ported rule's cases in both Java and TypeScript.
  `SharedCasesTests` reads files in `domain/cases/`; `domain/src/cases.test.ts` runs them on the
  TypeScript side. Add a case file when a ported rule has none
  (`backend/domain/src/test/java/cz/mzk/vera/domain/cases/SharedCasesTests.java`,
  `domain/src/cases.test.ts`).
- **Migrations:** each migration applies to the persistent development database and its rows;
  do not add `NOT NULL` to a column the loader fills later. VERA 1.0.0 starts at
  `0001-schema.sql`; the next migration is `0002-…`. Once released, a changelog is never edited.
  Sessions running side by side use disjoint migration number ranges
  (`backend/app/src/main/resources/db/changelog/db.changelog-master.yaml`,
  `backend/testing/src/main/java/cz/mzk/vera/testing/seeds/RecordsSeedLoader.java`).
- **Tests:** compare a recorded call list as whole bodies in one parameterized test. A refused act
  writes nothing: no row and no event; refusal text matches the mock exactly. Do not supply a fake
  value when an argument is missing. The library day is `Europe/Prague`. HTTP tests use
  `@SpringBootTest(webEnvironment = RANDOM_PORT)` and `@AutoConfigureRestTestClient`;
  `TestRestTemplate` is not registered by itself. Move the test clock between steps when testing a
  time window. Add `.limit(1)` before `fetchOne` when a query can match several rows. Test and boot
  tasks receive `VERA_CONTRACT_DIR` and `VERA_SEEDS_DIR`
  (`backend/testing/src/test/java/cz/mzk/vera/requests/RequestReadTests.java`,
  `backend/testing/src/test/java/cz/mzk/vera/requests/RequestDecisionTests.java`,
  `backend/app/src/main/java/cz/mzk/vera/proposals/ProposalSettings.java`,
  `backend/testing/src/test/java/cz/mzk/vera/testing/control/ControlEndpointTests.java`,
  `backend/testing/src/test/java/cz/mzk/vera/login/SignUpTests.java`,
  `backend/app/src/main/java/cz/mzk/vera/login/SignUpQueries.java`,
  `backend/build.gradle.kts`). `SharedCasesTests` also runs the shared rule cases
  (`backend/domain/src/test/java/cz/mzk/vera/domain/cases/SharedCasesTests.java`).
- **Rule comments:** cite rule IDs in short `//` comments when they explain implementation;
  `docs/tools/docs.ts` checks them
  (`backend/app/src/main/java/cz/mzk/vera/access/AccessUserCommands.java`).
- **Libraries and compilation:** `backend/gradle/libs.versions.toml` sets Spring Boot 4.1.2,
  Spring Modulith 2.1.2 and jOOQ 3.21.9. Boot 4 uses `spring-boot-starter-webmvc` and
  `tools.jackson.*`; `RestTestClient` needs `@AutoConfigureRestTestClient`. Testcontainers 2 uses
  `testcontainers-postgresql` and `org.testcontainers.postgresql.PostgreSQLContainer`; Gradle 9
  tests need the JUnit platform launcher. jOOQ compilation needs `jakarta.xml.bind-api` as
  `compileOnly` (`backend/app/build.gradle.kts`, `backend/testing/build.gradle.kts`,
  `backend/domain/build.gradle.kts`). Dependencies belong in the version catalog.
- **Compiler and generated SQL:** `backend/build.gradle.kts` sets Java 25, `-Xlint:all` and
  `-Werror`. Avoid deprecated APIs. `backend/app/build.gradle.kts` generates jOOQ classes from
  Liquibase during compilation; queries use generated tables, not SQL strings
  (`backend/app/src/main/java/cz/mzk/vera/documents/DocumentQueries.java`).
- **API boundaries:** `ContractFilter` validates request and response bodies; `RouteCheck`
  verifies routes at startup. Keep hand-written Java types aligned with `contract/openapi.json`,
  generated from `contract/tools/openapi.ts`
  (`backend/app/src/main/java/cz/mzk/vera/web/ContractFilter.java`,
  `backend/app/src/main/java/cz/mzk/vera/web/RouteCheck.java`).
- **Jackson and JSON Schema:** Boot 4 manages Jackson 3 (`tools.jackson.*`): use `asString()` for
  `asText()`, `stringValue()` for `textValue()`, and `properties()` for `fields()`. The networknt
  3 API uses `SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)`, `Schema`,
  and `List<Error> validate(JsonNode)`
  (`backend/app/src/main/java/cz/mzk/vera/web/ContractFilter.java`,
  `backend/app/src/main/java/cz/mzk/vera/events/EventRecorder.java`).
- **Liquibase:** formatted SQL starts with `--liquibase formatted sql`. Use Liquibase's
  `CommandScope` command API, not deprecated `Liquibase` methods
  (`backend/app/src/main/resources/db/changelog/0001-schema.sql`,
  `backend/testing/src/main/java/cz/mzk/vera/testing/seeds/TemplateResetService.java`).
- **Resources and time:** read packaged resources from the classpath; use configured
  `VERA_CONTRACT_DIR` and `VERA_SEEDS_DIR` for external `contract/` and `seeds/` resources.
  Inject `Clock` for time and scheduling; never call `Instant.now()` or `System.nanoTime()` for
  them. Only a limit on elapsed real time, such as a plugin call's timeout or the preview's deadline,
  reads `System.nanoTime()`, since the test clock stands still
  (`backend/app/src/main/java/cz/mzk/vera/proposals/ProposalPluginRuns.java`). Format wire instants
  with milliseconds and `Z`
  (`backend/build.gradle.kts`,
  `backend/testing/src/main/java/cz/mzk/vera/testing/seeds/SeedReader.java`,
  `backend/app/src/main/java/cz/mzk/vera/clock/SystemClockConfiguration.java`,
  `backend/app/src/main/java/cz/mzk/vera/web/Instants.java`).
- **Framework boundaries:** feature modules use only `spring-modulith-api`; `domain` and
  `plugin-api` stay framework-free. A replaceable bean is an auto-configuration with
  `@ConditionalOnMissingBean`, never a scanned `@Configuration`; the system clock follows this
  rule (`backend/app/build.gradle.kts`, `backend/domain/build.gradle.kts`,
  `backend/plugin-api/build.gradle.kts`,
  `backend/app/src/main/java/cz/mzk/vera/clock/SystemClockConfiguration.java`).
- **Spring proxies:** a class annotated `@Transactional` is not `final`, because Spring proxies
  it with CGLIB (`backend/app/src/main/java/cz/mzk/vera/requests/BatchRetry.java`).
- **Builds:** run one Gradle build at a time per worktree. A `NoSuchFileException` or
  `EOFException` on `test-results/.../binary` means an earlier run was interrupted; delete that
  directory and rerun (`backend/build.gradle.kts`).
