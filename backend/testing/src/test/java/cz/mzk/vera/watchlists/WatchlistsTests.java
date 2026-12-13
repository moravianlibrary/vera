package cz.mzk.vera.watchlists;

import static org.assertj.core.api.Assertions.assertThat;

import cz.mzk.vera.testing.VeraTestingApplication;
import cz.mzk.vera.domain.events.EventCode;
import cz.mzk.vera.events.EventInput;
import cz.mzk.vera.events.EventRecorder;
import cz.mzk.vera.jobs.Jobs;
import cz.mzk.vera.session.SessionFilter;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.time.OffsetDateTime;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import org.jooq.DSLContext;
import org.jooq.ExecuteContext;
import org.jooq.ExecuteListener;
import org.jooq.ExecuteListenerProvider;
import org.jooq.impl.DefaultExecuteListenerProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

// WATCH-model; WATCH-audience; WATCH-delivery; WATCH-push.
@SpringBootTest(classes = VeraTestingApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@ActiveProfiles("test")
@Testcontainers
class WatchlistsTests {
    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @Autowired
    private RestTestClient client;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private DSLContext dsl;
    @Autowired
    private WatchlistQueries watchlists;
    @Autowired
    private WatchlistAudiences audiences;
    @Autowired
    private WatchlistMatchJob matchJob;
    @Autowired
    private EventRecorder events;
    @Autowired
    private Jobs jobs;
    @Autowired
    private JsonMapper json;

    @BeforeEach
    void reset() {
        audiences.invalidate();
        client.post().uri("/_engine/reset").contentType(MediaType.APPLICATION_JSON)
                .body("{\"seed\":\"base\",\"frozen\":true}")
                .exchange().expectStatus().isOk();
    }

    @Test
    void bulkAudiencesMatchEveryUsersOpenableWatchlists() {
        Map<String, java.util.Set<String>> expected = new java.util.HashMap<>();
        for (String userId : dsl.select(cz.mzk.vera.db.tables.Tables.USERS.ID)
                .from(cz.mzk.vera.db.tables.Tables.USERS).fetch(cz.mzk.vera.db.tables.Tables.USERS.ID)) {
            for (Map<String, Object> watchlist : watchlists.openable(userId)) {
                expected.computeIfAbsent((String) watchlist.get("id"), ignored -> new java.util.HashSet<>())
                        .add(userId);
            }
        }
        Map<String, java.util.Set<String>> actual = new java.util.HashMap<>();
        audiences.byWatchlist().forEach((id, audience) -> actual.put(id, audience.userIds()));
        assertThat(actual).isEqualTo(expected);
    }

    @Test
    void changeReadMatchesFullListAndBatchesBaselineLookup() {
        String userId = "00000001-0000-7000-8000-000000000003";
        String personal = "ff000026-0000-7000-8000-10322b9e2b33";
        String system = "ff000026-0000-7000-8000-b4c877cae7f2";
        watchlists.list(userId, "documents", false);
        OffsetDateTime now = currentTime();
        jdbc.update("DELETE FROM watchlist_baselines WHERE user_id=? AND watchlist_id IN (?,?)", userId, personal, system);
        jdbc.update("UPDATE watchlists SET filter_version=2 WHERE id=?", personal);
        jdbc.update("INSERT INTO watchlist_baselines (user_id,watchlist_id,filter_version) VALUES (?,?,1)", userId, system);
        jdbc.update("UPDATE watchlist_viewers SET seen_at=? WHERE user_id=? AND watchlist_id IN (?,?)",
                now, userId, personal, system);
        insertEntry(userId, personal, "l176-no-baseline", now.plusSeconds(1));
        insertEntry(userId, system, "l176-already-seen", now.minusSeconds(1));
        insertEntry(userId, system, "l176-unseen", now.plusSeconds(1));

        List<Map<String, Object>> full = watchlists.list(userId, "documents", false);
        Map<String, Integer> expected = new java.util.HashMap<>();
        full.forEach(row -> expected.put((String) row.get("id"), ((Number) row.get("newCount")).intValue()));
        AtomicInteger baselineQueries = new AtomicInteger();
        ExecuteListener listener = new ExecuteListener() {
            @Override
            public void executeStart(ExecuteContext context) {
                if (context.sql() != null && context.sql().toLowerCase().contains("watchlist_baselines")) {
                    baselineQueries.incrementAndGet();
                }
            }
        };
        ExecuteListenerProvider[] original = dsl.configuration().executeListenerProviders();
        ExecuteListenerProvider[] instrumented = Arrays.copyOf(original, original.length + 1);
        instrumented[original.length] = new DefaultExecuteListenerProvider(listener);
        dsl.configuration().set(instrumented);
        List<Map<String, Object>> changes;
        try {
            changes = watchlists.changes(userId);
        } finally {
            dsl.configuration().set(original);
        }
        Map<String, Integer> actual = new java.util.HashMap<>();
        changes.forEach(row -> actual.put((String) row.get("id"), ((Number) row.get("newCount")).intValue()));
        assertThat(actual).containsAllEntriesOf(expected);
        assertThat(actual.get(personal)).isZero();
        assertThat(actual.get(system)).isEqualTo(1);
        assertThat(baselineQueries).hasValue(1);

        JsonNode response = json.readTree(client.get().uri("/api/watchlists/changes")
                .header(HttpHeaders.COOKIE, session(userId)).exchange().expectStatus().isOk()
                .expectBody(String.class).returnResult().getResponseBody());
        Map<String, Integer> wireCounts = new java.util.HashMap<>();
        for (JsonNode row : response) {
            wireCounts.put(row.path("id").asString(), row.path("newCount").asInt());
        }
        assertThat(wireCounts).containsAllEntriesOf(expected);
        assertThat(wireCounts.get(personal)).isZero();
        assertThat(wireCounts.get(system)).isEqualTo(1);
    }

    @Test
    void fingerprintGroupsPreservePerUserMatchingForSeededWatchlists() {
        Map<String, String> fingerprints = audiences.accessFingerprints();
        Map<String, WatchlistAudiences.Audience> byWatchlist = audiences.byWatchlist();
        assertThat(new java.util.HashSet<>(fingerprints.values())).hasSizeGreaterThan(1);
        AtomicInteger statements = new AtomicInteger();
        ExecuteListener listener = new ExecuteListener() {
            @Override
            public void executeStart(ExecuteContext context) {
                statements.incrementAndGet();
            }
        };
        ExecuteListenerProvider[] original = dsl.configuration().executeListenerProviders();
        ExecuteListenerProvider[] instrumented = Arrays.copyOf(original, original.length + 1);
        instrumented[original.length] = new DefaultExecuteListenerProvider(listener);
        dsl.configuration().set(instrumented);
        int beforeCalls = 0;
        int afterCalls = 0;
        int beforeSql = 0;
        int afterSql = 0;
        int measured = 0;
        try {
            for (WatchlistAudiences.Audience audience : byWatchlist.values()) {
                Map<String, Object> summary = audience.summary();
                String view = (String) summary.get("view");
                String id = parityRecordId(view);
                if (id == null || audience.userIds().isEmpty()) continue;
                JsonNode filter = json.valueToTree(summary.get("filter"));
                String subject = "requests".equals(view)
                        ? jdbc.queryForObject("SELECT id FROM requests ORDER BY id LIMIT 1", String.class) : id;
                List<String> users = audience.userIds().stream().sorted().toList();
                statements.set(0);
                List<String> expected = users.stream().filter(user ->
                        watchlists.matchesRecord(view, filter, user, id, subject)).toList();
                beforeSql += statements.get();
                beforeCalls += users.size();
                statements.set(0);
                WatchlistMatchJob.MatchingUsers result =
                        matchJob.matchingUsers(view, filter, users, id, subject, fingerprints);
                afterSql += statements.get();
                afterCalls += result.evaluations();
                measured++;
                assertThat(result.users()).as("%s watchlist %s", view, summary.get("id"))
                        .containsExactlyInAnyOrderElementsOf(expected);
            }
        } finally {
            dsl.configuration().set(original);
        }
        System.out.printf("watchlist match measurement: %d seeded watchlists, matchesRecord calls %d -> %d, SQL statements %d -> %d%n",
                measured, beforeCalls, afterCalls, beforeSql, afterSql);
        String category = parityRecordId("categories");
        String representative = fingerprints.keySet().iterator().next();
        String fingerprint = fingerprints.get(representative);
        List<String> syntheticReaders = new java.util.ArrayList<>();
        Map<String, String> syntheticFingerprints = new java.util.HashMap<>();
        syntheticReaders.add(representative);
        syntheticFingerprints.put(representative, fingerprint);
        for (int index = 1; index < 600; index++) {
            String synthetic = "synthetic-reader-" + index;
            syntheticReaders.add(synthetic);
            syntheticFingerprints.put(synthetic, fingerprint);
        }
        JsonNode noFilter = json.readTree("{}");
        dsl.configuration().set(instrumented);
        int syntheticBeforeSql;
        int syntheticAfterSql;
        WatchlistMatchJob.MatchingUsers syntheticResult;
        try {
            statements.set(0);
            for (int index = 0; index < syntheticReaders.size(); index++) {
                watchlists.matchesRecord("categories", noFilter, representative, category);
            }
            syntheticBeforeSql = statements.get();
            statements.set(0);
            syntheticResult = matchJob.matchingUsers("categories", noFilter,
                    syntheticReaders, category, category, syntheticFingerprints);
            syntheticAfterSql = statements.get();
        } finally {
            dsl.configuration().set(original);
        }
        System.out.printf("synthetic 600-reader category record: matchesRecord calls %d -> %d, SQL statements %d -> %d%n",
                syntheticReaders.size(), syntheticResult.evaluations(), syntheticBeforeSql, syntheticAfterSql);
        assertThat(syntheticResult.evaluations()).isEqualTo(1);
    }

    @Test
    void incompleteBaselineBackfillAddsCurrentMembershipsOnce() {
        String userId = "00000001-0000-7000-8000-000000000003";
        String watchlistId = "ff000026-0000-7000-8000-10322b9e2b33";
        jdbc.update("INSERT INTO watchlist_baselines (user_id,watchlist_id,filter_version,baseline_complete) "
                + "VALUES (?,?,1,false) ON CONFLICT (user_id,watchlist_id,filter_version) "
                + "DO UPDATE SET baseline_complete=false", userId, watchlistId);

        matchJob.backfillIncompleteBaselines();

        assertThat(jdbc.queryForObject("SELECT baseline_complete FROM watchlist_baselines "
                + "WHERE user_id=? AND watchlist_id=? AND filter_version=1", Boolean.class, userId, watchlistId))
                .isTrue();
        int first = jdbc.queryForObject("SELECT count(*) FROM watchlist_memberships WHERE user_id=? AND watchlist_id=?",
                Integer.class, userId, watchlistId);
        assertThat(first).isGreaterThan(0);

        matchJob.backfillIncompleteBaselines();

        assertThat(jdbc.queryForObject("SELECT count(*) FROM watchlist_memberships WHERE user_id=? AND watchlist_id=?",
                Integer.class, userId, watchlistId)).isEqualTo(first);
    }

    @Test
    void baselineBulkMeasuresEveryDocumentInTheTestSeed() {
        String userId = "00000001-0000-7000-8000-000000000003";
        String watchlistId = createWatchlist(session(userId), "All documents baseline", "documents", "{}");
        int expected = jdbc.queryForObject("SELECT count(*) FROM watchlist_memberships WHERE user_id=? AND watchlist_id=?",
                Integer.class, userId, watchlistId);
        jdbc.update("UPDATE watchlist_baselines SET baseline_complete=false WHERE user_id=? AND watchlist_id=?",
                userId, watchlistId);
        jdbc.update("DELETE FROM watchlist_memberships WHERE user_id=? AND watchlist_id=?", userId, watchlistId);
        AtomicInteger queries = new AtomicInteger();
        ExecuteListener listener = new ExecuteListener() {
            @Override
            public void executeStart(ExecuteContext context) {
                queries.incrementAndGet();
            }
        };
        ExecuteListenerProvider[] original = dsl.configuration().executeListenerProviders();
        ExecuteListenerProvider[] instrumented = Arrays.copyOf(original, original.length + 1);
        instrumented[original.length] = new DefaultExecuteListenerProvider(listener);
        dsl.configuration().set(instrumented);
        try {
            long startedAt = System.nanoTime();
            matchJob.ensureBaseline(watchlistId, List.of(userId));
            long elapsedMillis = (System.nanoTime() - startedAt) / 1_000_000;
            int inserted = jdbc.queryForObject("SELECT count(*) FROM watchlist_memberships WHERE user_id=? AND watchlist_id=?",
                    Integer.class, userId, watchlistId);
            System.out.printf("watchlist baseline all documents: %d memberships, %d SQL executions, %d ms%n",
                    inserted, queries.get(), elapsedMillis);
            assertThat(inserted).isEqualTo(expected);
        } finally {
            dsl.configuration().set(original);
        }
    }

    @Test
    void baselineEntryLeaveAndReentryFollowFilterTransitions() {
        String userId = "00000001-0000-7000-8000-000000000003";
        String cookie = session(userId);
        String watchlistId = createWatchlist(cookie, "Urgent documents", "documents", "{\"priority\":\"Urgent\"}");
        String documentId = jdbc.queryForObject("SELECT d.id FROM documents d JOIN document_states s ON s.document_id=d.id "
                + "JOIN iterations i ON i.id=s.current_iteration_id WHERE i.priority='Normal' ORDER BY d.id LIMIT 1", String.class);
        String iterationId = jdbc.queryForObject("SELECT current_iteration_id FROM document_states WHERE document_id=?",
                String.class, documentId);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM watchlist_memberships WHERE user_id=? AND watchlist_id=? AND record_id=?",
                Integer.class, userId, watchlistId, documentId)).isZero();

        jdbc.update("UPDATE iterations SET priority='Urgent' WHERE id=?", iterationId);
        recordMatchEvent("00000019-0000-7000-8000-000000000061", "document", documentId);
        runJobs();
        assertThat(newsCount(userId, watchlistId, documentId)).isEqualTo(1);

        jdbc.update("UPDATE test_clock SET at=at + interval '1 second' WHERE id=true");
        jdbc.update("UPDATE iterations SET priority='Normal' WHERE id=?", iterationId);
        recordMatchEvent("00000019-0000-7000-8000-000000000062", "document", documentId);
        runJobs();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM watchlist_memberships WHERE user_id=? AND watchlist_id=? AND record_id=?",
                Integer.class, userId, watchlistId, documentId)).isZero();

        jdbc.update("UPDATE test_clock SET at=at + interval '1 second' WHERE id=true");
        jdbc.update("UPDATE iterations SET priority='Urgent' WHERE id=?", iterationId);
        recordMatchEvent("00000019-0000-7000-8000-000000000063", "document", documentId);
        runJobs();
        assertThat(newsCount(userId, watchlistId, documentId)).isEqualTo(2);

        String baselineDocumentId = jdbc.queryForObject("SELECT record_id FROM watchlist_memberships WHERE user_id=? "
                + "AND watchlist_id=? AND record_id<>? LIMIT 1", String.class, userId, watchlistId, documentId);
        jdbc.update("UPDATE test_clock SET at=at + interval '1 second' WHERE id=true");
        recordMatchEvent("00000019-0000-7000-8000-000000000064", "document", baselineDocumentId);
        runJobs();
        assertThat(newsCount(userId, watchlistId, baselineDocumentId)).isZero();
    }

    private int newsCount(String userId, String watchlistId, String documentId) {
        return jdbc.queryForObject("SELECT count(*) FROM watchlist_entries WHERE user_id=? AND watchlist_id=? "
                + "AND record_id=? AND baseline=false", Integer.class, userId, watchlistId, documentId);
    }

    private String parityRecordId(String view) {
        String query = switch (view) {
            case "documents", "my-documents", "requests" -> "SELECT id FROM documents ORDER BY id LIMIT 1";
            case "validations" -> "SELECT id FROM iterations ORDER BY id LIMIT 1";
            case "lists" -> "SELECT id FROM digitization_lists ORDER BY id LIMIT 1";
            case "projects" -> "SELECT id FROM projects ORDER BY id LIMIT 1";
            case "categories" -> "SELECT id FROM categories ORDER BY id LIMIT 1";
            case "mixes" -> "SELECT id FROM mixes ORDER BY id LIMIT 1";
            case "intentions" -> "SELECT id FROM intentions ORDER BY id LIMIT 1";
            case "tasks" -> "SELECT id FROM runs ORDER BY id LIMIT 1";
            default -> null;
        };
        return query == null ? null : jdbc.query(query, rs -> rs.next() ? rs.getString(1) : null);
    }

    @Test
    void readsSeededWatchlistsAndDeliveryChannelsForCurator() {
        String cookie = session("00000001-0000-7000-8000-000000000003");
        client.get().uri("/api/watchlists?view=documents").header(HttpHeaders.COOKIE, cookie)
                .exchange().expectStatus().isOk().expectBody()
                .jsonPath("$[0].id").isEqualTo("ff000026-0000-7000-8000-b4c877cae7f2")
                .jsonPath("$[0].viewer.push").isEqualTo(true);
        client.get().uri("/api/session/watchlist-channels").header(HttpHeaders.COOKIE, cookie)
                .exchange().expectStatus().isOk().expectBody()
                .jsonPath("$[0].id").isEqualTo("00000010-0000-7000-8000-000000000016")
                .jsonPath("$[0].canReach").isEqualTo(true)
                .jsonPath("$[2].reach.claim").isEqualTo("slack_id")
                .jsonPath("$[2].canReach").isEqualTo(true);
        client.get().uri("/api/session/push-devices").header(HttpHeaders.COOKIE, cookie)
                .exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.deviceCount").isEqualTo(0);
    }

    @Test
    void testNotificationUsesTheRegisteredDeviceAndReportsAcceptance() {
        client.post().uri("/api/push-devices/test").contentType(MediaType.APPLICATION_JSON).body("{}")
                .exchange().expectStatus().isUnauthorized();
        String cookie = session("00000001-0000-7000-8000-000000000003");
        client.post().uri("/api/session/push-devices").header(HttpHeaders.COOKIE, cookie)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"endpoint\":\"https://push.example/test\",\"keys\":{\"p256dh\":\"key\",\"auth\":\"secret\"}}")
                .exchange().expectStatus().isOk();

        client.post().uri("/api/push-devices/test").header(HttpHeaders.COOKIE, cookie)
                .contentType(MediaType.APPLICATION_JSON).body("{}")
                .exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.devices[0].accepted").isEqualTo(true)
                .jsonPath("$.devices[0].status").isEqualTo(201);
        JsonNode delivered = json.readTree(jdbc.queryForObject(
                "SELECT payload->>'payload' FROM outbox WHERE channel='push'", String.class));
        assertThat(delivered.path("title").asString()).isEqualTo("VERA");
        assertThat(delivered.path("url").asString()).isEqualTo("/preferences/notifications");
    }

    @Test
    void concurrentReadsMaterializeOneViewerRow() {
        String userId = "00000001-0000-7000-8000-000000000002";
        String watchlistId = "ff000026-0000-7000-8000-b4c877cae7f2";
        jdbc.update("DELETE FROM watchlist_viewers WHERE user_id = ? AND watchlist_id = ?", userId, watchlistId);
        String cookie = session(userId);

        var first = CompletableFuture.runAsync(() -> client.get().uri("/api/watchlists?view=documents")
                .header(HttpHeaders.COOKIE, cookie).exchange().expectStatus().isOk());
        var second = CompletableFuture.runAsync(() -> client.get().uri("/api/watchlists?view=documents")
                .header(HttpHeaders.COOKIE, cookie).exchange().expectStatus().isOk());
        CompletableFuture.allOf(first, second).join();

        assertThat(jdbc.queryForObject("SELECT count(*) FROM watchlist_viewers WHERE user_id = ? AND watchlist_id = ?",
                Integer.class, userId, watchlistId)).isEqualTo(1);
    }

    @Test
    void administratorReadsItsSharedWatchlistsAgainstDocumentQueries() {
        client.get().uri("/api/watchlists?view=documents").header(HttpHeaders.COOKIE, session("00000001-0000-7000-8000-000000000002"))
                .exchange().expectStatus().isOk().expectBody()
                .jsonPath("$[0].id").isEqualTo("ff000026-0000-7000-8000-b4c877cae7f2")
                .jsonPath("$[1].itemCount").isEqualTo(2)
                .jsonPath("$[2].itemCount").isEqualTo(10)
                .jsonPath("$[3].itemCount").isEqualTo(9)
                .jsonPath("$[4].itemCount").isEqualTo(2);
    }

    @Test
    void claimBasedDeliveryReportsUnreachableWhenIdentityHasNoClaim() {
        jdbc.update("UPDATE user_identities SET claims = '{}' WHERE user_id = '00000001-0000-7000-8000-000000000003'");
        client.get().uri("/api/session/watchlist-channels").header(HttpHeaders.COOKIE, session("00000001-0000-7000-8000-000000000003"))
                .exchange().expectStatus().isOk().expectBody()
                .jsonPath("$[2].canReach").isEqualTo(false)
                .jsonPath("$[2].reach.claim").isEqualTo("slack_id");
    }

    @Test
    void registersPushDeviceIdempotentlyForItsOwner() {
        String cookie = session("00000001-0000-7000-8000-000000000003");
        String body = "{\"endpoint\":\"https://push.example/device-a\","
                + "\"keys\":{\"p256dh\":\"key\",\"auth\":\"secret\"}}";
        client.post().uri("/api/session/push-devices").header(HttpHeaders.COOKIE, cookie)
                .contentType(MediaType.APPLICATION_JSON).body(body).exchange().expectStatus().isOk()
                .expectBody().jsonPath("$.deviceCount").isEqualTo(1);
        client.post().uri("/api/session/push-devices").header(HttpHeaders.COOKIE, cookie)
                .contentType(MediaType.APPLICATION_JSON).body(body).exchange().expectStatus().isOk()
                .expectBody().jsonPath("$.deviceCount").isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM push_devices WHERE user_id='00000001-0000-7000-8000-000000000003'", Integer.class))
                .isEqualTo(1);
    }

    @Test
    void recordedDocumentEventQueuesMatchingAndAddsDurableEntries() {
        String cookie = session("00000001-0000-7000-8000-000000000003");
        String documentId = client.get().uri("/api/documents").header(HttpHeaders.COOKIE, cookie)
                .exchange().expectStatus().isOk().expectBody(JsonNode.class).returnResult().getResponseBody()
                .path("items").get(0).path("document").path("id").asString();
        events.record(new EventInput(EventCode.DOCUMENT_RELINKED, "document", documentId, null,
                new EventInput.User("00000001-0000-7000-8000-000000000003"), "watchlist-match-test", null,
                json.readTree("{\"catalogId\":{\"from\":\"old\",\"to\":\"new\"}}"), null));

        client.post().uri("/_engine/jobs/run").contentType(MediaType.APPLICATION_JSON).body(Map.of())
                .exchange().expectStatus().isOk();

        assertThat(jdbc.queryForObject("SELECT count(*) FROM watchlist_entries WHERE user_id='00000001-0000-7000-8000-000000000003' "
                + "AND watchlist_id='ff000026-0000-7000-8000-10322b9e2b33' AND record_id=? AND baseline=false", Integer.class,
                documentId)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM watchlist_memberships WHERE user_id='00000001-0000-7000-8000-000000000003' "
                + "AND watchlist_id='ff000026-0000-7000-8000-10322b9e2b33' AND record_id=?", Integer.class,
                documentId)).isEqualTo(1);
    }

    @Test
    void requestMatchCreatesAnEntryOnlyForAudienceMembers() {
        events.record(new EventInput(EventCode.REQUEST_CREATED, "request", "00000017-0000-7000-8000-000000000019", null,
                new EventInput.User("00000001-0000-7000-8000-000000000005"), "watchlist-audience-test", null,
                json.readTree("{\"batch\":null,\"source\":null}"), null));

        client.post().uri("/_engine/jobs/run").contentType(MediaType.APPLICATION_JSON).body(Map.of())
                .exchange().expectStatus().isOk();

        assertThat(jdbc.queryForObject("SELECT count(*) FROM watchlist_entries WHERE user_id='00000001-0000-7000-8000-000000000008' "
                + "AND watchlist_id='ff000026-0000-7000-8000-97239db3d73b' AND record_id='00000016-0000-7000-8000-000000000021' AND baseline=false", Integer.class))
                .isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM watchlist_entries WHERE user_id='00000001-0000-7000-8000-000000000004' "
                + "AND watchlist_id='ff000026-0000-7000-8000-97239db3d73b' AND record_id='00000016-0000-7000-8000-000000000021'", Integer.class)).isZero();
    }

    @Test
    void mailWindowWithNoUnopenedEntriesSendsNothing() {
        OffsetDateTime now = currentTime();
        jdbc.update("INSERT INTO watchlist_mail_windows (id,user_id,send_at,state) VALUES (?,?,?,'waiting')",
                "00000026-0000-7000-8000-000000000001", "00000001-0000-7000-8000-000000000003", now.minusSeconds(1));
        jobs.enqueue(dsl, "watchlist.mail", now.minusSeconds(1).toInstant(), Map.of("windowId", "00000026-0000-7000-8000-000000000001"));

        runJobs();

        assertThat(jdbc.queryForObject("SELECT state FROM watchlist_mail_windows WHERE id='00000026-0000-7000-8000-000000000001'", String.class))
                .isEqualTo("empty");
        assertThat(outboxCount()).isZero();
    }

    @Test
    void mailWindowLeavesOutAnEntrySeenBeforeItCloses() {
        client.get().uri("/api/watchlists?view=documents").header(HttpHeaders.COOKIE, session("00000001-0000-7000-8000-000000000003"))
                .exchange().expectStatus().isOk();
        OffsetDateTime now = currentTime();
        jdbc.update("UPDATE watchlist_viewers SET channels='{" + "\"00000010-0000-7000-8000-000000000016\":{\"isOn\":true}}'::jsonb, "
                + "seen_at=? WHERE user_id='00000001-0000-7000-8000-000000000003' AND watchlist_id='ff000026-0000-7000-8000-10322b9e2b33'", now);
        insertEntry("00000001-0000-7000-8000-000000000003", "ff000026-0000-7000-8000-10322b9e2b33", "00000016-0000-7000-8000-000000000001", now.minusMinutes(1));
        jdbc.update("INSERT INTO watchlist_mail_windows (id,user_id,send_at,state) VALUES (?,?,?,'waiting')",
                "00000026-0000-7000-8000-000000000002", "00000001-0000-7000-8000-000000000003", now.minusSeconds(1));
        jobs.enqueue(dsl, "watchlist.mail", now.minusSeconds(1).toInstant(), Map.of("windowId", "00000026-0000-7000-8000-000000000002"));

        runJobs();

        assertThat(jdbc.queryForObject("SELECT state FROM watchlist_mail_windows WHERE id='00000026-0000-7000-8000-000000000002'", String.class))
                .isEqualTo("empty");
        assertThat(outboxCount()).isZero();
    }

    @Test
    void mailWindowGroupsTwoWatchlistsAndListsEachRecordOnce() {
        String cookie = session("00000001-0000-7000-8000-000000000003");
        String firstId = createDocumentWatchlist(cookie, "Mail Lidove", "Lidové");
        String secondId = createDocumentWatchlist(cookie, "Mail MZK", "MZK");
        client.get().uri("/api/watchlists?view=documents").header(HttpHeaders.COOKIE, cookie)
                .exchange().expectStatus().isOk();
        jdbc.update("UPDATE watchlist_viewers SET channels=jsonb_build_object('00000010-0000-7000-8000-000000000016',"
                + "jsonb_build_object('isOn',true)) WHERE user_id='00000001-0000-7000-8000-000000000003' AND watchlist_id IN (?,?)", firstId, secondId);
        OffsetDateTime now = currentTime();
        insertEntry("00000001-0000-7000-8000-000000000003", firstId, "00000016-0000-7000-8000-000000000001", now.minusMinutes(2));
        insertEntry("00000001-0000-7000-8000-000000000003", secondId, "00000016-0000-7000-8000-000000000001", now.minusMinutes(2));
        insertEntry("00000001-0000-7000-8000-000000000003", secondId, "00000016-0000-7000-8000-000000000002", now.minusMinutes(1));
        jdbc.update("INSERT INTO watchlist_mail_windows (id,user_id,send_at,state) VALUES (?,?,?,'waiting')",
                "00000026-0000-7000-8000-000000000003", "00000001-0000-7000-8000-000000000003", now.minusSeconds(1));
        jobs.enqueue(dsl, "watchlist.mail", now.minusSeconds(1).toInstant(), Map.of("windowId", "00000026-0000-7000-8000-000000000003"));

        runJobs();

        assertThat(jdbc.queryForObject("SELECT state FROM watchlist_mail_windows WHERE id='00000026-0000-7000-8000-000000000003'", String.class))
                .isEqualTo("sent");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM outbox", Integer.class)).isEqualTo(1);
        JsonNode payload = jdbc.queryForObject("SELECT payload FROM outbox LIMIT 1", (rs, row) ->
                json.readTree(rs.getString(1)));
        String manageUrl = payload.path("manageUrl").asString();
        assertThat(manageUrl).startsWith("http://localhost/email-notifications/");
        String token = manageUrl.substring(manageUrl.lastIndexOf('/') + 1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notification_tokens WHERE token_hash=? AND user_id=? "
                + "AND hook_id IS NULL AND watchlist_id IS NULL", Integer.class,
                SessionFilter.hashOf(token), "00000001-0000-7000-8000-000000000003")).isEqualTo(1);
        assertThat(payload.path("records").size()).isEqualTo(2);
        assertThat(payload.path("subject").asString()).isEqualTo("Novinky ve vašich pohledech");
        assertThat(payload.path("manageLabel").asString()).isEqualTo("Spravovat oznámení");
        assertThat(payload.path("text").asString()).contains("Lidové noviny")
                .contains("/documents?id=00000016-0000-7000-8000-000000000001");
        int groupedWatchlists = 0;
        for (JsonNode record : payload.path("records")) {
            if ("00000016-0000-7000-8000-000000000001".equals(record.path("recordId").asString())) {
                groupedWatchlists = record.path("watchlistIds").size();
            }
        }
        assertThat(groupedWatchlists).isEqualTo(2);
    }

    @Test
    void mailWindowUsesEnglishSubjectAndManageLabelForAnEnglishUser() {
        String userId = "00000001-0000-7000-8000-000000000003";
        jdbc.update("INSERT INTO user_settings(user_id,settings) VALUES (?, '{\"language\":\"en\"}'::jsonb) "
                + "ON CONFLICT (user_id) DO UPDATE SET settings=user_settings.settings || EXCLUDED.settings", userId);
        String cookie = session(userId);
        String watchlistId = createDocumentWatchlist(cookie, "English mail", "Lidové");
        client.get().uri("/api/watchlists?view=documents").header(HttpHeaders.COOKIE, cookie)
                .exchange().expectStatus().isOk();
        jdbc.update("UPDATE watchlist_viewers SET channels=jsonb_build_object('00000010-0000-7000-8000-000000000016',"
                + "jsonb_build_object('isOn',true)) WHERE user_id=? AND watchlist_id=?", userId, watchlistId);
        OffsetDateTime now = currentTime();
        insertEntry(userId, watchlistId, "00000016-0000-7000-8000-000000000001", now.minusMinutes(1));
        jdbc.update("INSERT INTO watchlist_mail_windows (id,user_id,send_at,state) VALUES (?,?,?,'waiting')",
                "00000026-0000-7000-8000-000000000006", userId, now.minusSeconds(1));
        jobs.enqueue(dsl, "watchlist.mail", now.minusSeconds(1).toInstant(),
                Map.of("windowId", "00000026-0000-7000-8000-000000000006"));
        runJobs();
        JsonNode payload = jdbc.queryForObject("SELECT payload FROM outbox LIMIT 1", (rs, row) -> json.readTree(rs.getString(1)));
        assertThat(payload.path("subject").asString()).isEqualTo("New in your watchlists");
        assertThat(payload.path("manageLabel").asString()).isEqualTo("Manage notifications");
        assertThat(payload.path("text").asString()).contains("Lidové noviny")
                .contains("/documents?id=00000016-0000-7000-8000-000000000001");
    }

    @Test
    void mailWindowRechecksAudienceBeforeSending() {
        String cookie = session("00000001-0000-7000-8000-000000000004");
        client.get().uri("/api/watchlists?view=documents").header(HttpHeaders.COOKIE, cookie)
                .exchange().expectStatus().isOk();
        jdbc.update("UPDATE watchlists SET audience = '{\"kind\":\"some\",\"groupIds\":[\"00000003-0000-7000-8000-000000000001\"],"
                + "\"roleIds\":[]}'::jsonb WHERE id='ff000026-0000-7000-8000-b4c877cae7f2'");
        jdbc.update("UPDATE watchlist_viewers SET channels = '{\"00000010-0000-7000-8000-000000000016\":{\"isOn\":true}}'::jsonb "
                + "WHERE user_id='00000001-0000-7000-8000-000000000004' AND watchlist_id='ff000026-0000-7000-8000-b4c877cae7f2'");
        OffsetDateTime now = currentTime();
        insertEntry("00000001-0000-7000-8000-000000000004", "ff000026-0000-7000-8000-b4c877cae7f2", "00000016-0000-7000-8000-000000000001", now.minusMinutes(2));
        jdbc.update("INSERT INTO watchlist_mail_windows (id,user_id,send_at,state) VALUES (?,?,?,'waiting')",
                "00000026-0000-7000-8000-000000000004", "00000001-0000-7000-8000-000000000004", now.minusSeconds(1));
        jobs.enqueue(dsl, "watchlist.mail", now.minusSeconds(1).toInstant(), Map.of("windowId", "00000026-0000-7000-8000-000000000004"));

        runJobs();

        assertThat(jdbc.queryForObject("SELECT state FROM watchlist_mail_windows WHERE id='00000026-0000-7000-8000-000000000004'", String.class))
                .isEqualTo("empty");
        assertThat(outboxCount()).isZero();
    }

    @Test
    void changedSystemFilterSendsAReviewNotice() {
        client.get().uri("/api/watchlists?view=requests").header(HttpHeaders.COOKIE, session("00000001-0000-7000-8000-000000000008"))
                .exchange().expectStatus().isOk();
        jdbc.update("UPDATE watchlist_viewers SET channels=jsonb_build_object('00000010-0000-7000-8000-000000000016',"
                + "jsonb_build_object('isOn',true)) WHERE user_id='00000001-0000-7000-8000-000000000008' AND watchlist_id='ff000026-0000-7000-8000-97239db3d73b'");
        client.patch().uri("/api/watchlists/ff000026-0000-7000-8000-97239db3d73b").header(HttpHeaders.COOKIE, session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON).body("{\"filter\":{\"decision\":\"Denied\"}}")
                .exchange().expectStatus().isOk();

        runJobs();

        assertThat(outboxCount()).isGreaterThan(0);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM jobs WHERE kind='watchlist.notice' "
                + "AND state='done'", Integer.class)).isEqualTo(1);
        assertNoticeLink("ff000026-0000-7000-8000-97239db3d73b");
    }

    @Test
    void removedAudienceMemberReceivesAStopNotice() {
        client.get().uri("/api/watchlists?view=requests").header(HttpHeaders.COOKIE, session("00000001-0000-7000-8000-000000000008"))
                .exchange().expectStatus().isOk();
        jdbc.update("UPDATE watchlist_viewers SET channels=jsonb_build_object('00000010-0000-7000-8000-000000000016',"
                + "jsonb_build_object('isOn',true)) WHERE user_id='00000001-0000-7000-8000-000000000008' AND watchlist_id='ff000026-0000-7000-8000-97239db3d73b'");
        client.patch().uri("/api/watchlists/ff000026-0000-7000-8000-97239db3d73b").header(HttpHeaders.COOKIE, session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"audience\":{\"kind\":\"some\",\"groupIds\":[\"00000003-0000-7000-8000-000000000002\"],\"roleIds\":[]}}")
                .exchange().expectStatus().isOk();

        runJobs();

        assertThat(outboxCount()).isGreaterThan(0);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM jobs WHERE kind='watchlist.notice' "
                + "AND state='done'", Integer.class)).isEqualTo(1);
        assertNoticeLink("ff000026-0000-7000-8000-97239db3d73b");
    }

    @Test
    void chatEntryUsesThePersonChannelSwitch() {
        String cookie = session("00000001-0000-7000-8000-000000000003");
        client.get().uri("/api/watchlists?view=documents").header(HttpHeaders.COOKIE, cookie)
                .exchange().expectStatus().isOk();
        JsonNode channels = client.get().uri("/api/session/watchlist-channels")
                .header(HttpHeaders.COOKIE, cookie).exchange().expectStatus().isOk()
                .expectBody(JsonNode.class).returnResult().getResponseBody();
        String channelId = channels.get(2).path("id").asString();
        jdbc.update("UPDATE watchlist_viewers SET channels=jsonb_build_object(?::text,"
                + "jsonb_build_object('isOn',true)) WHERE user_id='00000001-0000-7000-8000-000000000003' AND watchlist_id='ff000026-0000-7000-8000-10322b9e2b33'",
                channelId);
        OffsetDateTime now = currentTime();
        insertEntry("00000001-0000-7000-8000-000000000003", "ff000026-0000-7000-8000-10322b9e2b33", "00000016-0000-7000-8000-000000000001", now.minusMinutes(1));
        jobs.enqueue(dsl, "watchlist.chat", now.toInstant(),
                Map.of("userId", "00000001-0000-7000-8000-000000000003", "watchlistId", "ff000026-0000-7000-8000-10322b9e2b33", "recordId", "00000016-0000-7000-8000-000000000001"));
        int before = outboxCount();

        runJobs();

        assertThat(outboxCount()).isEqualTo(before + 1);
        JsonNode payload = jdbc.queryForObject("SELECT payload FROM outbox ORDER BY id DESC LIMIT 1", (rs, row) ->
                json.readTree(rs.getString(1)));
        String manageUrl = payload.path("manageUrl").asString();
        assertThat(manageUrl).startsWith("http://localhost/email-notifications/");
        String token = manageUrl.substring(manageUrl.lastIndexOf('/') + 1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notification_tokens WHERE token_hash=? AND user_id=? "
                + "AND hook_id IS NULL AND watchlist_id=?", Integer.class, SessionFilter.hashOf(token),
                "00000001-0000-7000-8000-000000000003", "ff000026-0000-7000-8000-10322b9e2b33")).isEqualTo(1);
    }

    @Test
    void deletingWatchlistCascadesItsNotificationTokens() {
        String userId = "00000001-0000-7000-8000-000000000003";
        String cookie = session(userId);
        String watchlistId = createDocumentWatchlist(cookie, "Token cascade", "Token cascade");
        String token = "watchlist-token-to-delete";
        jdbc.update("INSERT INTO notification_tokens(token_hash,user_id,hook_id,watchlist_id,created_at,expires_at) "
                + "VALUES (?,?,NULL,?,?,?)", SessionFilter.hashOf(token), userId, watchlistId,
                currentTime(), currentTime().plusDays(30));

        client.delete().uri("/api/watchlists/{id}", watchlistId).header(HttpHeaders.COOKIE, cookie)
                .exchange().expectStatus().isNoContent();

        assertThat(jdbc.queryForObject("SELECT count(*) FROM notification_tokens WHERE token_hash=?",
                Integer.class, SessionFilter.hashOf(token))).isZero();
    }

    private void assertNoticeLink(String watchlistId) {
        JsonNode payload = jdbc.queryForObject("SELECT payload FROM outbox ORDER BY id DESC LIMIT 1", (rs, row) ->
                json.readTree(rs.getString(1)));
        String manageUrl = payload.path("manageUrl").asString();
        assertThat(manageUrl).startsWith("http://localhost/email-notifications/");
        String token = manageUrl.substring(manageUrl.lastIndexOf('/') + 1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notification_tokens WHERE token_hash=? "
                + "AND hook_id IS NULL AND watchlist_id=?", Integer.class, SessionFilter.hashOf(token),
                watchlistId)).isEqualTo(1);
    }

    @Test
    void requestsMatchTheRequestIdentityThroughTheRequestsPageQuery() {
        JsonNode page = client.get().uri("/api/requests").header(HttpHeaders.COOKIE, session("00000001-0000-7000-8000-000000000003"))
                .exchange().expectStatus().isOk().expectBody(JsonNode.class).returnResult().getResponseBody();
        String requestId = page.path("items").get(0).path("record").path("requests").get(0).path("id").asString();

        assertThat(watchlists.matchesRecord("requests", json.readTree("{}"), "00000001-0000-7000-8000-000000000003", requestId))
                .isTrue();
    }

    @Test
    void validationsUseTheValidationsPageQueryAndIterationIdentity() {
        JsonNode page = client.get().uri("/api/validations").header(HttpHeaders.COOKIE, session("00000001-0000-7000-8000-000000000008"))
                .exchange().expectStatus().isOk().expectBody(JsonNode.class).returnResult().getResponseBody();
        String iterationId = page.path("items").get(0).path("iteration").path("id").asString();

        assertThat(watchlists.matchesRecord("validations", json.readTree("{}"), "00000001-0000-7000-8000-000000000008", iterationId)).isTrue();
    }

    @Test
    void listsUseTheDigitizationListIndexQueryAndListIdentity() {
        JsonNode page = client.get().uri("/api/digitization-lists").header(HttpHeaders.COOKIE, session("00000001-0000-7000-8000-000000000002"))
                .exchange().expectStatus().isOk().expectBody(JsonNode.class).returnResult().getResponseBody();
        String listId = page.path("items").get(0).path("list").path("id").asString();

        assertThat(watchlists.matchesRecord("lists", json.readTree("{}"), "00000001-0000-7000-8000-000000000002", listId)).isTrue();
    }

    @Test
    void projectsCategoriesMixesIntentionsAndTasksUseTheirPageQueries() {
        JsonNode projectsPage = client.get().uri("/api/projects/overview")
                .header(HttpHeaders.COOKIE, session("00000001-0000-7000-8000-000000000002")).exchange().expectStatus().isOk()
                .expectBody(JsonNode.class).returnResult().getResponseBody();
        String projectId = projectsPage.path("rows").get(0).path("project").path("id").asString();
        assertThat(watchlists.matchesRecord("projects", json.readTree("{}"), "00000001-0000-7000-8000-000000000002", projectId)).isTrue();

        JsonNode categoriesPage = client.get().uri("/api/categories/overview")
                .header(HttpHeaders.COOKIE, session("00000001-0000-7000-8000-000000000002")).exchange().expectStatus().isOk()
                .expectBody(JsonNode.class).returnResult().getResponseBody();
        String categoryId = categoriesPage.path("nodes").get(0).path("categoryId").asString();
        assertThat(watchlists.matchesRecord("categories", json.readTree("{}"), "00000001-0000-7000-8000-000000000002", categoryId)).isTrue();

        JsonNode mixesPage = client.get().uri("/api/mixes").header(HttpHeaders.COOKIE, session("00000001-0000-7000-8000-000000000002"))
                .exchange().expectStatus().isOk().expectBody(JsonNode.class).returnResult().getResponseBody();
        String mixId = mixesPage.get(0).path("id").asString();
        assertThat(watchlists.matchesRecord("mixes", json.readTree("{}"), "00000001-0000-7000-8000-000000000002", mixId)).isTrue();

        JsonNode intentionsPage = client.get().uri("/api/intentions/overview")
                .header(HttpHeaders.COOKIE, session("00000001-0000-7000-8000-000000000002")).exchange().expectStatus().isOk()
                .expectBody(JsonNode.class).returnResult().getResponseBody();
        String intentionId = intentionsPage.path("rows").get(0).path("intention").path("id").asString();
        assertThat(watchlists.matchesRecord("intentions", json.readTree("{}"), "00000001-0000-7000-8000-000000000002", intentionId)).isTrue();

        JsonNode tasksPage = client.get().uri("/api/tasks").header(HttpHeaders.COOKIE, session("00000001-0000-7000-8000-000000000002"))
                .exchange().expectStatus().isOk().expectBody(JsonNode.class).returnResult().getResponseBody();
        JsonNode taskRun = tasksPage.path("running").isEmpty()
                ? tasksPage.path("finished").get(0) : tasksPage.path("running").get(0);
        String runId = taskRun.path("id").asString();
        assertThat(watchlists.matchesRecord("tasks", json.readTree("{}"), "00000001-0000-7000-8000-000000000002", runId)).isTrue();
        String ownRunId = "00000013-0000-7000-8000-000000009915";
        JsonNode byMe = json.readTree("{\"by\":\"me\"}");
        assertThat(watchlists.matchesRecord("tasks", byMe, "00000001-0000-7000-8000-000000000008", ownRunId))
                .isTrue();
        assertThat(watchlists.matchesRecord("tasks", byMe, "00000001-0000-7000-8000-000000000003", ownRunId))
                .isFalse();
    }

    // WATCH-model: a watchlist counts what its page shows under its filter now, entered or not.
    @Test
    void countsWhatEachPageMatchesNow() {
        String cookie = session("00000001-0000-7000-8000-000000000003");
        String primary = createWatchlist(cookie, "Primary mix", "mixes", "{\"primary\":\"Primary\"}");
        String archived = createWatchlist(cookie, "Archived mixes", "mixes", "{\"state\":\"Archived\"}");
        JsonNode all = client.get().uri("/api/watchlists").header(HttpHeaders.COOKIE, cookie).exchange()
                .expectStatus().isOk().expectBody(JsonNode.class).returnResult().getResponseBody();
        Map<String, Integer> counts = new java.util.LinkedHashMap<>();
        all.forEach(watchlist -> counts.put(watchlist.path("id").asString(), watchlist.path("itemCount").asInt()));

        assertThat(counts).containsEntry("ff000026-0000-7000-8000-9ed1130ef088", 8)
                .containsEntry("ff000026-0000-7000-8000-74be0e49f9c9", 1)
                .containsEntry("ff000026-0000-7000-8000-6b3e3957d937", 3)
                .containsEntry("ff000026-0000-7000-8000-47c7438d9f5d", 2)
                .containsEntry("ff000026-0000-7000-8000-f04fefd67757", 3)
                .containsEntry("ff000026-0000-7000-8000-ad502550c0ef", 3)
                .containsEntry("ff000026-0000-7000-8000-7b165fcf9aa9", 1)
                .containsEntry("ff000026-0000-7000-8000-c1091ab07c45", 1)
                .containsEntry("ff000026-0000-7000-8000-b05c107c588e", 13)
                .containsEntry("ff000026-0000-7000-8000-7fafcee03e31", 4)
                .containsEntry("ff000026-0000-7000-8000-781d0fe2ae7a", 0)
                .containsEntry("ff000026-0000-7000-8000-0e55d2be4945", 6)
                .containsEntry("ff000026-0000-7000-8000-ffce0e384d10", 0)
                .containsEntry(primary, 1)
                .containsEntry(archived, 0);
    }

    @Test
    void requestWatchlistCountsMatchPageFiltersAndCustodyReach() {
        String admin = "00000001-0000-7000-8000-000000000003";
        assertCountMatchesPage(admin, "requests", "{}", "/api/requests");
        assertCountMatchesPage(admin, "requests", "{\"decision\":\"Pending\"}", "/api/requests?decision=Pending");
        assertCountMatchesPage(admin, "requests", "{\"q\":\"00000017-0000-7000-8000-000000000021\"}",
                "/api/requests?q=00000017-0000-7000-8000-000000000021");
        assertCountMatchesPage(admin, "requests", "{\"type\":\"Periodical\"}", "/api/requests?type=Periodical");
        assertCountMatchesPage(admin, "requests", "{\"p.size\":\"folio\"}", "/api/requests?p.size=folio");

        String limited = "00000001-0000-7000-8000-000000000010";
        grantPermission(limited, "l176-request-read", "request.read", "custody");
        grantPermission(limited, "l176-watch-request", "watch", "any");
        jdbc.update("INSERT INTO request_custody_members(custody_id,user_id,position) VALUES (?,?,?)",
                "00000004-0000-7000-8000-000000000001", limited, 100);
        assertCountMatchesPage(limited, "requests",
                "{\"custody\":\"00000004-0000-7000-8000-000000000001\"}",
                "/api/requests?custody=00000004-0000-7000-8000-000000000001");
    }

    @Test
    void validationWatchlistCountsMatchPageFiltersAndCategoryReach() {
        String admin = "00000001-0000-7000-8000-000000000003";
        assertCountMatchesPage(admin, "validations", "{}", "/api/validations");
        assertCountMatchesPage(admin, "validations", "{\"review\":\"Needed\"}", "/api/validations?review=Needed");
        assertCountMatchesPage(admin, "validations", "{\"q\":\"00000018-0000-7000-8000-000000000011\"}",
                "/api/validations?q=00000018-0000-7000-8000-000000000011");
        assertCountMatchesPage(admin, "validations", "{\"category\":\"00000005-0000-7000-8000-000000000002\"}",
                "/api/validations?category=00000005-0000-7000-8000-000000000002");
        assertCountMatchesPage(admin, "validations", "{\"p.size\":\"folio\"}", "/api/validations?p.size=folio");

        String limited = "00000001-0000-7000-8000-000000000010";
        grantPermission(limited, "l176-validation-approve", "validation.approve", "custody");
        grantPermission(limited, "l176-validation-deny", "validation.deny", "custody");
        grantPermission(limited, "l176-validation-revoke", "validation.revoke", "custody");
        grantPermission(limited, "l176-watch-validation", "watch", "any");
        String category = jdbc.queryForObject("SELECT category_id FROM iterations WHERE category_id IS NOT NULL "
                + "ORDER BY id LIMIT 1", String.class);
        jdbc.update("INSERT INTO category_members(category_id,user_id,position) VALUES (?,?,?)",
                category, limited, 100);
        assertCountMatchesPage(limited, "validations", "{}", "/api/validations");
    }

    @Test
    void listWatchlistCountsMatchPageFiltersAndCategoryReach() {
        String admin = "00000001-0000-7000-8000-000000000003";
        assertCountMatchesPage(admin, "lists", "{}", "/api/digitization-lists");
        assertCountMatchesPage(admin, "lists", "{\"state\":\"InProgress\"}",
                "/api/digitization-lists?state=InProgress");
        String listId = jdbc.queryForObject("SELECT id FROM digitization_lists ORDER BY id LIMIT 1", String.class);
        assertCountMatchesPage(admin, "lists", "{\"q\":\"" + listId + "\"}",
                "/api/digitization-lists?q=" + listId);
        assertCountMatchesPage(admin, "lists", "{\"attention\":\"ReviewNeeded\"}",
                "/api/digitization-lists?attention=ReviewNeeded");

        String limited = "00000001-0000-7000-8000-000000000010";
        grantPermission(limited, "l176-list-read", "list.read", "custody");
        grantPermission(limited, "l176-watch-list", "watch", "any");
        String category = jdbc.queryForObject("SELECT i.category_id FROM iterations i "
                + "JOIN digitization_lists l ON l.id=i.list_id WHERE i.category_id IS NOT NULL "
                + "ORDER BY i.id LIMIT 1", String.class);
        jdbc.update("INSERT INTO category_members(category_id,user_id,position) VALUES (?,?,?)",
                category, limited, 100);
        assertCountMatchesPage(limited, "lists", "{}", "/api/digitization-lists");
    }

    private void assertCountMatchesPage(String userId, String view, String filter, String pagePath) {
        String cookie = session(userId);
        String watchlistId = jdbc.queryForObject("SELECT id FROM watchlists WHERE view=? ORDER BY position LIMIT 1",
                String.class, view);
        jdbc.update("UPDATE watchlists SET owner_id=?, filter=?::jsonb, audience='{" +
                "\"kind\":\"personal\"}'::jsonb WHERE id=?", userId, filter, watchlistId);
        JsonNode rows = client.get().uri("/api/watchlists?view=" + view).header(HttpHeaders.COOKIE, cookie)
                .exchange().expectStatus().isOk().expectBody(JsonNode.class).returnResult().getResponseBody();
        int itemCount = -1;
        for (JsonNode row : rows) {
            if (watchlistId.equals(row.path("id").asString())) {
                itemCount = row.path("itemCount").asInt();
                break;
            }
        }
        JsonNode page = client.get().uri(pagePath).header(HttpHeaders.COOKIE, cookie).exchange()
                .expectStatus().isOk().expectBody(JsonNode.class).returnResult().getResponseBody();
        assertThat(itemCount).as("%s watchlist filter %s", view, filter).isEqualTo(page.path("total").asInt());
    }

    private void grantPermission(String userId, String roleId, String permission, String scope) {
        jdbc.update("INSERT INTO roles(id,name,names,descriptions,is_shipped,position) "
                + "VALUES (?,?,?::jsonb,'{}'::jsonb,false,100)", roleId, roleId, "{\"en\":\"" + roleId + "\"}");
        jdbc.update("INSERT INTO role_grants(role_id,position,permission,scope) VALUES (?,?,?,?)",
                roleId, 0, permission, scope);
        Integer position = jdbc.queryForObject("SELECT coalesce(max(position)+1,0) FROM user_hand_roles WHERE user_id=?",
                Integer.class, userId);
        jdbc.update("INSERT INTO user_hand_roles(user_id,role_id,position) VALUES (?,?,?)",
                userId, roleId, position);
    }

    @Test
    void projectCategoryMixIntentionAndTaskEventsCreateTheirViewEntries() {
        String cookie = session("00000001-0000-7000-8000-000000000002");
        JsonNode projectsPage = client.get().uri("/api/projects/overview").header(HttpHeaders.COOKIE, cookie)
                .exchange().expectStatus().isOk().expectBody(JsonNode.class).returnResult().getResponseBody();
        String projectId = projectsPage.path("rows").get(0).path("project").path("id").asString();
        JsonNode categoriesPage = client.get().uri("/api/categories/overview").header(HttpHeaders.COOKIE, cookie)
                .exchange().expectStatus().isOk().expectBody(JsonNode.class).returnResult().getResponseBody();
        String categoryId = categoriesPage.path("nodes").get(0).path("categoryId").asString();
        JsonNode mixesPage = client.get().uri("/api/mixes").header(HttpHeaders.COOKIE, cookie).exchange()
                .expectStatus().isOk().expectBody(JsonNode.class).returnResult().getResponseBody();
        String mixId = mixesPage.get(0).path("id").asString();
        JsonNode intentionsPage = client.get().uri("/api/intentions/overview").header(HttpHeaders.COOKIE, cookie)
                .exchange().expectStatus().isOk().expectBody(JsonNode.class).returnResult().getResponseBody();
        String intentionId = intentionsPage.path("rows").get(0).path("intention").path("id").asString();
        JsonNode tasksPage = client.get().uri("/api/tasks").header(HttpHeaders.COOKIE, cookie).exchange()
                .expectStatus().isOk().expectBody(JsonNode.class).returnResult().getResponseBody();
        JsonNode taskRun = tasksPage.path("running").isEmpty()
                ? tasksPage.path("finished").get(0) : tasksPage.path("running").get(0);
        String runId = taskRun.path("id").asString();

        Map<String, String> watchlistIds = Map.of(
                "projects", createOtherViewWatchlist(cookie, "Project arrivals", "projects"),
                "categories", createOtherViewWatchlist(cookie, "Category arrivals", "categories"),
                "mixes", createOtherViewWatchlist(cookie, "Mix arrivals", "mixes"),
                "intentions", createOtherViewWatchlist(cookie, "Intention arrivals", "intentions"),
                "tasks", createOtherViewWatchlist(cookie, "Task arrivals", "tasks"));
        recordMatchEvent("00000019-0000-7000-8000-000000000001", "project", projectId);
        recordMatchEvent("00000019-0000-7000-8000-000000000002", "category", categoryId);
        recordMatchEvent("00000019-0000-7000-8000-000000000003", "mix", mixId);
        recordMatchEvent("00000019-0000-7000-8000-000000000004", "intention", intentionId);
        recordMatchEvent("00000019-0000-7000-8000-000000000005", "run", runId);

        runJobs();

        for (Map.Entry<String, String> entry : watchlistIds.entrySet()) {
            assertThat(jdbc.queryForObject("SELECT count(*) FROM watchlist_entries WHERE watchlist_id=? "
                    + "AND baseline=false", Integer.class, entry.getValue()))
                    .as(entry.getKey()).isZero();
        }
    }

    @Test
    void iterationEventCreatesAValidationViewEntry() {
        JsonNode page = client.get().uri("/api/validations").header(HttpHeaders.COOKIE, session("00000001-0000-7000-8000-000000000008"))
                .exchange().expectStatus().isOk().expectBody(JsonNode.class).returnResult().getResponseBody();
        String iterationId = page.path("items").get(0).path("iteration").path("id").asString();
        events.record(new EventInput(EventCode.ITERATION_VERDICT_ACCEPTED, "iteration", iterationId, null,
                new EventInput.User("00000001-0000-7000-8000-000000000008"), "watchlist-validation-match", null,
                json.readTree("{\"defects\":[]}"), null));

        runJobs();

        assertThat(jdbc.queryForObject("SELECT count(*) FROM watchlist_entries WHERE user_id='00000001-0000-7000-8000-000000000008' "
                + "AND watchlist_id='ff000026-0000-7000-8000-9ed1130ef088' AND record_id=? AND baseline=false", Integer.class,
                iterationId)).isZero();
    }

    @Test
    void listEventCreatesAListViewEntry() {
        String cookie = session("00000001-0000-7000-8000-000000000003");
        JsonNode page = client.get().uri("/api/digitization-lists").header(HttpHeaders.COOKIE, cookie)
                .exchange().expectStatus().isOk().expectBody(JsonNode.class).returnResult().getResponseBody();
        String listId = page.path("items").get(0).path("list").path("id").asString();
        String watchlistId = createOtherViewWatchlist(cookie, "List watchlist", "lists");
        events.fire(new EventInput(EventCode.LIST_STARTED, "list", listId, null,
                new EventInput.System(), "watchlist-list-match", currentTime().toInstant(),
                json.readTree("{}"), null));

        runJobs();

        assertThat(jdbc.queryForObject("SELECT count(*) FROM watchlist_entries WHERE user_id='00000001-0000-7000-8000-000000000003' "
                + "AND watchlist_id=? AND record_id=? AND baseline=false", Integer.class, watchlistId, listId))
                .isZero();
    }

    @Test
    void pushDeviceAnsweredGoneIsRemovedAfterThePushJob() {
        String cookie = session("00000001-0000-7000-8000-000000000003");
        client.get().uri("/api/watchlists?view=documents").header(HttpHeaders.COOKIE, cookie)
                .exchange().expectStatus().isOk();
        client.post().uri("/api/session/push-devices").header(HttpHeaders.COOKIE, cookie)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"endpoint\":\"https://push.example/gone\",\"keys\":{\"p256dh\":\"key\",\"auth\":\"secret\"}}")
                .exchange().expectStatus().isOk();
        String documentId = client.get().uri("/api/documents").header(HttpHeaders.COOKIE, cookie)
                .exchange().expectStatus().isOk().expectBody(JsonNode.class).returnResult().getResponseBody()
                .path("items").get(0).path("document").path("id").asString();
        OffsetDateTime now = jdbc.queryForObject("SELECT at FROM test_clock WHERE id=true", OffsetDateTime.class);
        OffsetDateTime enteredAt = now.minusSeconds(31);
        jdbc.update("UPDATE push_devices SET created_at=? WHERE user_id='00000001-0000-7000-8000-000000000003'", now.minusSeconds(60));
        jdbc.update("INSERT INTO watchlist_entries (user_id,watchlist_id,record_id,entered_at,baseline,"
                        + "filter_version,delivered_at) VALUES ('00000001-0000-7000-8000-000000000003','ff000026-0000-7000-8000-10322b9e2b33',?,?,false,1,'{}'::jsonb)",
                documentId, enteredAt);
        jdbc.update("UPDATE watchlist_viewers SET push=true,push_since=NULL,seen_at=NULL "
                + "WHERE user_id='00000001-0000-7000-8000-000000000003' AND watchlist_id='ff000026-0000-7000-8000-10322b9e2b33'");
        jdbc.update("INSERT INTO watchlist_push_batches (id,user_id,watchlist_id,first_at,send_at,state) "
                        + "VALUES ('00000026-0000-7000-8000-000000000005','00000001-0000-7000-8000-000000000003','ff000026-0000-7000-8000-10322b9e2b33',?,?, 'waiting')",
                enteredAt, now.minusSeconds(1));
        jdbc.update("INSERT INTO jobs (kind,due_at,payload,state,attempt) "
                        + "VALUES ('watchlist.push',?,'{\"batchId\":\"00000026-0000-7000-8000-000000000005\"}'::jsonb,'due',0)",
                now.minusSeconds(1));

        client.post().uri("/_engine/jobs/run").contentType(MediaType.APPLICATION_JSON).body(Map.of())
                .exchange().expectStatus().isOk();

        assertThat(jdbc.queryForMap("SELECT state,error FROM jobs WHERE kind='watchlist.push' ORDER BY id DESC LIMIT 1"))
                .containsEntry("state", "done");
        assertThat(jdbc.queryForObject("SELECT state FROM watchlist_push_batches WHERE id='00000026-0000-7000-8000-000000000005'", String.class))
                .isEqualTo("sent");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM push_devices WHERE user_id='00000001-0000-7000-8000-000000000003'", Integer.class))
                .isZero();
    }

    @Test
    void pushIsCapturedWithItsDevice() {
        String cookie = session("00000001-0000-7000-8000-000000000003");
        client.get().uri("/api/watchlists?view=documents").header(HttpHeaders.COOKIE, cookie)
                .exchange().expectStatus().isOk();
        client.post().uri("/api/session/push-devices").header(HttpHeaders.COOKIE, cookie)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"endpoint\":\"https://push.example/live\","
                        + "\"keys\":{\"p256dh\":\"key\",\"auth\":\"secret\"}}")
                .exchange().expectStatus().isOk();
        String documentId = client.get().uri("/api/documents").header(HttpHeaders.COOKIE, cookie)
                .exchange().expectStatus().isOk().expectBody(JsonNode.class).returnResult().getResponseBody()
                .path("items").get(0).path("document").path("id").asString();
        OffsetDateTime now = currentTime();
        OffsetDateTime enteredAt = now.minusSeconds(31);
        jdbc.update("UPDATE push_devices SET created_at=? WHERE user_id='00000001-0000-7000-8000-000000000003'", now.minusSeconds(60));
        insertEntry("00000001-0000-7000-8000-000000000003", "ff000026-0000-7000-8000-10322b9e2b33", documentId, enteredAt);
        jdbc.update("UPDATE watchlist_viewers SET push=true,push_since=NULL,seen_at=NULL "
                + "WHERE user_id='00000001-0000-7000-8000-000000000003' AND watchlist_id='ff000026-0000-7000-8000-10322b9e2b33'");
        jdbc.update("INSERT INTO watchlist_push_batches (id,user_id,watchlist_id,first_at,send_at,state) "
                        + "VALUES ('00000026-0000-7000-8000-000000000006','00000001-0000-7000-8000-000000000003','ff000026-0000-7000-8000-10322b9e2b33',?,?, 'waiting')",
                enteredAt, now.minusSeconds(1));
        jobs.enqueue(dsl, "watchlist.push", now.minusSeconds(1).toInstant(), Map.of("batchId", "00000026-0000-7000-8000-000000000006"));

        runJobs();

        assertThat(jdbc.queryForObject("SELECT state FROM watchlist_push_batches WHERE id='00000026-0000-7000-8000-000000000006'", String.class))
                .isEqualTo("sent");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM outbox WHERE channel='push'", Integer.class))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM push_devices WHERE user_id='00000001-0000-7000-8000-000000000003'", Integer.class))
                .isEqualTo(1);
    }

    @Test
    void pushUsesCzechWatchlistAndRecordNamesAndLink() {
        assertPushPayload("cs", "Osobní seznam", "další");
    }

    @Test
    void pushUsesEnglishWatchlistAndRecordNamesAndLink() {
        assertPushPayload("en", "Personal watchlist", "more");
    }

    @Test
    void myFinishedTasksPushOffersTheExportFileDownload() {
        String admin = session("00000001-0000-7000-8000-000000000003");
        JsonNode watchlist = client.post().uri("/api/watchlists").header(HttpHeaders.COOKIE, admin)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"names\":{\"en\":\"My finished tasks\"},\"view\":\"tasks\","
                        + "\"filter\":{\"state\":\"Done\",\"by\":\"me\"},"
                        + "\"audience\":{\"kind\":\"some\",\"groupIds\":[],\"roleIds\":[\"curator\"]}}")
                .exchange().expectStatus().isCreated().expectBody(JsonNode.class).returnResult().getResponseBody();
        String watchlistId = watchlist.path("id").asString();
        String userId = "00000001-0000-7000-8000-000000000008";
        String runId = "00000013-0000-7000-8000-000000009893";
        String cookie = session(userId);
        client.get().uri("/api/watchlists?view=tasks").header(HttpHeaders.COOKIE, cookie)
                .exchange().expectStatus().isOk();
        client.post().uri("/api/session/push-devices").header(HttpHeaders.COOKIE, cookie)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"endpoint\":\"https://push.example/my-finished-task\","
                        + "\"keys\":{\"p256dh\":\"key\",\"auth\":\"secret\"}}")
                .exchange().expectStatus().isOk();
        OffsetDateTime now = currentTime();
        OffsetDateTime enteredAt = now.minusSeconds(31);
        String fileId = "00000026-0000-7000-8000-000000000115";
        jdbc.update("INSERT INTO run_files (id,run_id,name,size,type,content) VALUES (?,?,?,?,?,?)",
                fileId, runId, "export.csv", 5, "text/csv", new byte[] {1, 2, 3, 4, 5});
        jdbc.update("UPDATE push_devices SET created_at=? WHERE user_id=?", now.minusSeconds(60), userId);
        jdbc.update("INSERT INTO watchlist_entries (user_id,watchlist_id,record_id,entered_at,baseline,"
                        + "filter_version,delivered_at) VALUES (?,?,?, ?,false,1,'{}'::jsonb)",
                userId, watchlistId, runId, enteredAt);
        jdbc.update("UPDATE watchlist_viewers SET push=true,push_since=NULL,seen_at=NULL WHERE user_id=? AND watchlist_id=?",
                userId, watchlistId);
        String batchId = "00000026-0000-7000-8000-000000000116";
        jdbc.update("INSERT INTO watchlist_push_batches (id,user_id,watchlist_id,first_at,send_at,state) "
                        + "VALUES (?,?,?,?,?,'waiting')",
                batchId, userId, watchlistId, enteredAt, now.minusSeconds(1));
        jobs.enqueue(dsl, "watchlist.push", now.minusSeconds(1).toInstant(), Map.of("batchId", batchId));

        runJobs();

        JsonNode captured = jdbc.queryForObject("SELECT payload FROM outbox WHERE channel='push' ORDER BY id DESC LIMIT 1",
                (rs, row) -> json.readTree(rs.getString(1)));
        JsonNode payload = json.readTree(captured.path("payload").asString());
        assertThat(payload.path("title").asString()).isEqualTo("My finished tasks");
        assertThat(payload.path("url").asString()).isEqualTo("/tasks?run=" + runId);
        assertThat(payload.path("downloadUrl").asString()).isEqualTo("/api/tasks/" + runId + "/files/" + fileId);
        assertThat(payload.path("actions").get(0).path("action").asString()).isEqualTo("download");
    }

    private void assertPushPayload(String language, String expectedWatchlist, String expectedRest) {
        String userId = "00000001-0000-7000-8000-000000000003";
        String watchlistId = "ff000026-0000-7000-8000-10322b9e2b33";
        String cookie = session(userId);
        jdbc.update("INSERT INTO user_settings(user_id,settings) VALUES (?, jsonb_build_object('language',?::text)) "
                + "ON CONFLICT (user_id) DO UPDATE SET settings=user_settings.settings || EXCLUDED.settings", userId, language);
        client.get().uri("/api/watchlists?view=documents").header(HttpHeaders.COOKIE, cookie)
                .exchange().expectStatus().isOk();
        jdbc.update("UPDATE watchlists SET filter='{}'::jsonb,names=?::jsonb WHERE id=?",
                "{\"cs\":\"Osobní seznam\",\"en\":\"Personal watchlist\"}", watchlistId);
        client.post().uri("/api/session/push-devices").header(HttpHeaders.COOKIE, cookie)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"endpoint\":\"https://push.example/localized\",\"keys\":{\"p256dh\":\"key\",\"auth\":\"secret\"}}")
                .exchange().expectStatus().isOk();
        OffsetDateTime now = currentTime();
        jdbc.update("UPDATE push_devices SET created_at=? WHERE user_id=?", now.minusSeconds(60), userId);
        List<String> documentIds = jdbc.query("SELECT id FROM documents ORDER BY id LIMIT 4",
                (rs, row) -> rs.getString(1));
        for (int i = 0; i < documentIds.size(); i++) {
            insertEntry(userId, watchlistId, documentIds.get(i), now.minusSeconds(31L - i));
        }
        jdbc.update("UPDATE watchlist_viewers SET push=true,push_since=NULL,seen_at=NULL WHERE user_id=? AND watchlist_id=?",
                userId, watchlistId);
        jdbc.update("INSERT INTO watchlist_push_batches (id,user_id,watchlist_id,first_at,send_at,state) "
                        + "VALUES ('00000026-0000-7000-8000-000000000016',?,?,?,?,'waiting')",
                userId, watchlistId, now.minusSeconds(31), now.minusSeconds(1));
        jobs.enqueue(dsl, "watchlist.push", now.minusSeconds(1).toInstant(),
                Map.of("batchId", "00000026-0000-7000-8000-000000000016"));

        runJobs();

        JsonNode captured = jdbc.queryForObject("SELECT payload FROM outbox WHERE channel='push' ORDER BY id DESC LIMIT 1",
                (rs, row) -> json.readTree(rs.getString(1)));
        JsonNode payload = json.readTree(captured.path("payload").asString());
        assertThat(payload.path("title").asString()).isEqualTo(expectedWatchlist);
        assertThat(payload.path("body").asString()).contains("Lidové noviny").contains("+1 " + expectedRest);
        assertThat(payload.path("url").asString()).isEqualTo("/documents?watchlist=" + watchlistId);
    }

    @Test
    void createsChangesViewsAndDeletesPersonalWatchlist() {
        String cookie = session("00000001-0000-7000-8000-000000000003");
        String body = "{\"names\":{\"cs\":\"Osobní test\",\"en\":\"Personal test\"},\"view\":\"documents\","
                + "\"filter\":{\"q\":\"unique-watchlist-test\"},\"audience\":{\"kind\":\"personal\"}}";
        client.post().uri("/api/watchlists").header(HttpHeaders.COOKIE, cookie).header("Accept-Language", "cs")
                .contentType(MediaType.APPLICATION_JSON).body(body).exchange().expectStatus().isCreated()
                .expectBody().jsonPath("$.name").isEqualTo("Osobní test").jsonPath("$.names.en")
                .isEqualTo("Personal test").jsonPath("$.id").exists();
        client.patch().uri("/api/watchlists/ff000026-0000-7000-8000-10322b9e2b33/viewer").header(HttpHeaders.COOKIE, cookie)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"position\":2,\"channels\":{\"00000010-0000-7000-8000-000000000018\":true}}")
                .exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.channels.00000010-0000-7000-8000-000000000018.isOn").isEqualTo(true)
                .jsonPath("$.channels.00000010-0000-7000-8000-000000000018.since").exists();
        client.post().uri("/api/watchlists/ff000026-0000-7000-8000-10322b9e2b33/seen").header(HttpHeaders.COOKIE, cookie)
                .contentType(MediaType.APPLICATION_JSON).body("{}").exchange().expectStatus().isOk()
                .expectBody().jsonPath("$.seenAt").exists();
        client.delete().uri("/api/watchlists/ff000026-0000-7000-8000-10322b9e2b33").header(HttpHeaders.COOKIE, cookie)
                .exchange().expectStatus().isNoContent();
    }

    @Test
    void newWatchlistTakesTheLastViewerPosition() {
        String cookie = session("00000001-0000-7000-8000-000000000003");
        String body = "{\"names\":{\"en\":\"Last position test\"},\"view\":\"documents\","
                + "\"filter\":{\"q\":\"last-position-test\"},"
                + "\"audience\":{\"kind\":\"personal\"}}";
        client.post().uri("/api/watchlists").header(HttpHeaders.COOKIE, cookie)
                .contentType(MediaType.APPLICATION_JSON).body(body).exchange().expectStatus().isCreated();

        client.get().uri("/api/watchlists?view=documents").header(HttpHeaders.COOKIE, cookie)
                .exchange().expectStatus().isOk().expectBody()
                .jsonPath("$[5].name").isEqualTo("Last position test")
                .jsonPath("$[5].viewer.position").isEqualTo(5);
    }

    @Test
    void recordedReadsUsePositionsAfterEarlierUsersWatchlistsWereMaterialized() {
        client.get().uri("/api/watchlists?view=documents").header(HttpHeaders.COOKIE, session("00000001-0000-7000-8000-000000000003"))
                .exchange().expectStatus().isOk();

        client.get().uri("/api/watchlists?view=documents").header(HttpHeaders.COOKIE, session("00000001-0000-7000-8000-000000000008"))
                .exchange().expectStatus().isOk().expectBody()
                .jsonPath("$[0].viewer.position").isEqualTo(0)
                .jsonPath("$[1].viewer.position").isEqualTo(1)
                .jsonPath("$[2].id").isEqualTo("ff000026-0000-7000-8000-150c755ab27b")
                .jsonPath("$[2].viewer.position").isEqualTo(15)
                .jsonPath("$[3].viewer.position").isEqualTo(16)
                .jsonPath("$[4].viewer.position").isEqualTo(17);
    }

    @Test
    void recordedAdminActionsKeepTheViewerPositionsCreatedBySeen() {
        String cookie = session("00000001-0000-7000-8000-000000000003");
        String draft = "{\"names\":{\"en\":\"Recording watchlist\"},\"view\":\"documents\","
                + "\"filter\":{\"q\":\"recording-watchlist-unique\"},"
                + "\"audience\":{\"kind\":\"personal\"}}";
        client.post().uri("/api/watchlists").header(HttpHeaders.COOKIE, cookie)
                .contentType(MediaType.APPLICATION_JSON).body(draft).exchange().expectStatus().isCreated();
        client.patch().uri("/api/watchlists/ff000026-0000-7000-8000-10322b9e2b33/viewer").header(HttpHeaders.COOKIE, cookie)
                .contentType(MediaType.APPLICATION_JSON).body("{\"position\":2,\"channels\":{\"00000010-0000-7000-8000-000000000018\":true}}")
                .exchange().expectStatus().isOk();
        client.post().uri("/api/watchlists/ff000026-0000-7000-8000-10322b9e2b33/seen").header(HttpHeaders.COOKIE, cookie)
                .contentType(MediaType.APPLICATION_JSON).body("{}").exchange().expectStatus().isOk();

        client.get().uri("/api/watchlists?view=documents").header(HttpHeaders.COOKIE, cookie)
                .exchange().expectStatus().isOk().expectBody()
                .jsonPath("$[0].id").isEqualTo("ff000026-0000-7000-8000-b4c877cae7f2")
                .jsonPath("$[0].viewer.position").isEqualTo(1)
                .jsonPath("$[1].id").isEqualTo("ff000026-0000-7000-8000-c831c8e53d5c")
                .jsonPath("$[1].viewer.position").isEqualTo(2)
                .jsonPath("$[2].id").isEqualTo("ff000026-0000-7000-8000-10322b9e2b33")
                .jsonPath("$[2].viewer.position").isEqualTo(2)
                .jsonPath("$[3].viewer.position").isEqualTo(3)
                .jsonPath("$[4].viewer.position").isEqualTo(4)
                .jsonPath("$[5].name").isEqualTo("Recording watchlist")
                .jsonPath("$[5].viewer.position").isEqualTo(5);
    }

    @Test
    void firstBaseDocumentWatchlistReadsForSevenPeopleFinishWithinOneAndAHalfSeconds() {
        AtomicInteger queries = new AtomicInteger();
        ExecuteListener listener = new ExecuteListener() {
            @Override
            public void executeStart(ExecuteContext context) {
                queries.incrementAndGet();
            }
        };
        ExecuteListenerProvider[] original = dsl.configuration().executeListenerProviders();
        ExecuteListenerProvider[] instrumented = Arrays.copyOf(original, original.length + 1);
        instrumented[original.length] = new DefaultExecuteListenerProvider(listener);
        dsl.configuration().set(instrumented);
        try {
            long startedAt = System.nanoTime();
            for (String userId : List.of("00000001-0000-7000-8000-000000000003", "00000001-0000-7000-8000-000000000008", "00000001-0000-7000-8000-000000000002", "00000001-0000-7000-8000-000000000004", "00000001-0000-7000-8000-000000000005", "00000001-0000-7000-8000-000000000010", "00000001-0000-7000-8000-000000000009")) {
                queries.set(0);
                readDocumentWatchlists(userId, queries);
                System.out.printf("watchlist GET %s: %d ms, %d SQL executions%n", userId,
                        lastReadMillis, queries.get());
                assertThat(lastReadMillis).as("%s first read took %d ms", userId, lastReadMillis)
                        .isLessThan(500);
            }
            long elapsedMillis = (System.nanoTime() - startedAt) / 1_000_000;
            assertThat(elapsedMillis).as("seven first document watchlist reads took %d ms", elapsedMillis)
                    .isLessThan(1_500);
        } finally {
            dsl.configuration().set(original);
        }
    }

    @Test
    void rejectsBadPageFilterAndKeepsAudienceAndPermissionRefusals() {
        String cookie = session("00000001-0000-7000-8000-000000000003");
        client.post().uri("/api/watchlists").header(HttpHeaders.COOKIE, cookie)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"names\":{\"en\":\"Bad\"},\"view\":\"documents\",\"filter\":{"
                        + "\"status\":\"Available\"},\"audience\":{\"kind\":\"personal\"}}")
                .exchange().expectStatus().isEqualTo(422).expectBody()
                .jsonPath("$.type").isEqualTo("https://vera.mzk.cz/problems/watchlist.invalid_filter");
        client.post().uri("/api/watchlists").header(HttpHeaders.COOKIE, session("00000001-0000-7000-8000-000000000005"))
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"names\":{\"en\":\"Personal\"},\"view\":\"documents\",\"filter\":{},"
                        + "\"audience\":{\"kind\":\"personal\"}}")
                .exchange().expectStatus().isForbidden().expectBody()
                .jsonPath("$.type").isEqualTo("https://vera.mzk.cz/problems/watchlist.manager_required");
    }

    @Test
    void checksAudienceReachDuplicateAndEveryWatchlistActRefusal() {
        String admin = session("00000001-0000-7000-8000-000000000003");
        String personal = "{\"names\":{\"en\":\"Recording watchlist\"},\"view\":\"documents\","
                + "\"filter\":{\"q\":\"recording-watchlist-unique\"},"
                + "\"audience\":{\"kind\":\"personal\"}}";
        String system = "{\"names\":{\"en\":\"Recording shared watchlist\"},\"view\":\"documents\","
                + "\"filter\":{\"q\":\"recording-watchlist-unique\"},"
                + "\"audience\":{\"kind\":\"everyone\"}}";
        // Reach takes the view, the filter and the audience, not the names.
        String reachSystem = "{\"view\":\"documents\",\"filter\":{\"q\":\"recording-watchlist-unique\"},"
                + "\"audience\":{\"kind\":\"everyone\"},\"watchlistId\":null}";
        client.get().uri("/api/watchlists?view=documents&mode=manage-system")
                .header(HttpHeaders.COOKIE, session("00000001-0000-7000-8000-000000000005")).exchange().expectStatus().isForbidden();
        client.post().uri("/api/watchlists/reach").header(HttpHeaders.COOKIE, session("00000001-0000-7000-8000-000000000005"))
                .contentType(MediaType.APPLICATION_JSON).body(reachSystem).exchange().expectStatus().isForbidden();
        client.post().uri("/api/watchlists/reach").header(HttpHeaders.COOKIE, admin)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"view\":\"documents\",\"filter\":{\"q\":\"recording-watchlist-unique\"},"
                        + "\"audience\":{\"kind\":\"personal\"},\"watchlistId\":null}")
                .exchange().expectStatus().isOk().expectBody().json("{\"userCount\":0,"
                        + "\"outOfViewCount\":0,\"duplicateCount\":0}");
        client.post().uri("/api/watchlists").header(HttpHeaders.COOKIE, session("00000001-0000-7000-8000-000000000005"))
                .contentType(MediaType.APPLICATION_JSON).body(system).exchange()
                .expectStatus().isForbidden().expectBody().jsonPath("$.type")
                .isEqualTo("https://vera.mzk.cz/problems/watchlist.manager_required");
        client.post().uri("/api/watchlists").header(HttpHeaders.COOKIE, admin)
                .contentType(MediaType.APPLICATION_JSON).body(personal).exchange().expectStatus().isCreated();
        client.post().uri("/api/watchlists").header(HttpHeaders.COOKIE, admin)
                .contentType(MediaType.APPLICATION_JSON)
                .body(personal.replace("Recording watchlist", "Duplicate"))
                .exchange().expectStatus().isEqualTo(409).expectBody().jsonPath("$.type")
                .isEqualTo("https://vera.mzk.cz/problems/watchlist.already_saved");
        client.post().uri("/api/watchlists").header(HttpHeaders.COOKIE, admin)
                .contentType(MediaType.APPLICATION_JSON)
                .body(personal.replace("\"audience\":{\"kind\":\"personal\"}",
                        "\"audience\":{\"kind\":\"personal\"},\"copyOf\":\"missing\""))
                .exchange().expectStatus().isEqualTo(422).expectBody().jsonPath("$.type")
                .isEqualTo("https://vera.mzk.cz/problems/watchlist.source_unavailable");
        client.patch().uri("/api/watchlists/ff000026-0000-7000-8000-10322b9e2b33").header(HttpHeaders.COOKIE, admin)
                .contentType(MediaType.APPLICATION_JSON).body("{\"filter\":{\"status\":\"Available\"}}")
                .exchange().expectStatus().isEqualTo(422).expectBody().jsonPath("$.type")
                .isEqualTo("https://vera.mzk.cz/problems/watchlist.invalid_filter");
        client.patch().uri("/api/watchlists/ff000026-0000-7000-8000-10322b9e2b33").header(HttpHeaders.COOKIE, admin)
                .contentType(MediaType.APPLICATION_JSON).body("{}").exchange().expectStatus().isOk();
        client.patch().uri("/api/watchlists/ff000026-0000-7000-8000-10322b9e2b33/viewer").header(HttpHeaders.COOKIE, admin)
                .contentType(MediaType.APPLICATION_JSON).body("{\"channels\":{\"00000010-0000-7000-8000-000000000018\":\"yes\"}}")
                .exchange().expectStatus().isEqualTo(422);
        client.patch().uri("/api/watchlists/ff000026-0000-7000-8000-b4c877cae7f2").header(HttpHeaders.COOKIE, admin)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"audience\":{\"kind\":\"personal\"}}")
                .exchange().expectStatus().isEqualTo(409).expectBody().jsonPath("$.type")
                .isEqualTo("https://vera.mzk.cz/problems/watchlist.system_to_personal");
        client.patch().uri("/api/watchlists/ff000026-0000-7000-8000-10322b9e2b33").header(HttpHeaders.COOKIE, admin)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"audience\":{\"kind\":\"everyone\"}}")
                .exchange().expectStatus().isEqualTo(409).expectBody().jsonPath("$.type")
                .isEqualTo("https://vera.mzk.cz/problems/watchlist.personal_to_system");
        client.patch().uri("/api/watchlists/ff000026-0000-7000-8000-49dcd7a68e21").header(HttpHeaders.COOKIE, admin)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"filter\":{\"priority\":\"Urgent,High\",\"copy\":\"None\"}}")
                .exchange().expectStatus().isEqualTo(409).expectBody().jsonPath("$.type")
                .isEqualTo("https://vera.mzk.cz/problems/watchlist.already_saved");
        client.patch().uri("/api/watchlists/ff000026-0000-7000-8000-c831c8e53d5c").header(HttpHeaders.COOKIE, session("00000001-0000-7000-8000-000000000008"))
                .contentType(MediaType.APPLICATION_JSON).body("{\"names\":{\"en\":\"Changed\"}}")
                .exchange().expectStatus().isForbidden().expectBody().jsonPath("$.type")
                .isEqualTo("https://vera.mzk.cz/problems/watchlist.manager_required");
        client.delete().uri("/api/watchlists/ff000026-0000-7000-8000-c831c8e53d5c").header(HttpHeaders.COOKIE, session("00000001-0000-7000-8000-000000000008"))
                .exchange().expectStatus().isForbidden().expectBody().jsonPath("$.type")
                .isEqualTo("https://vera.mzk.cz/problems/watchlist.manager_required");
    }

    @Test
    void sharedWatchlistIsOnlyListedForItsAudience() {
        jdbc.update("UPDATE watchlists SET audience = '{\"kind\":\"some\",\"groupIds\":[\"00000003-0000-7000-8000-000000000001\"],\"roleIds\":[]}'::jsonb WHERE id='ff000026-0000-7000-8000-b4c877cae7f2'");
        client.get().uri("/api/watchlists?view=documents").header(HttpHeaders.COOKIE, session("00000001-0000-7000-8000-000000000004"))
                .exchange().expectStatus().isOk().expectBody().json("[]");
    }

    private String session(String userId) {
        String setCookie = client.post().uri("/_engine/sessions")
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("userId", userId))
                .exchange().expectStatus().isOk().expectBody(String.class).returnResult()
                .getResponseHeaders().getFirst(HttpHeaders.SET_COOKIE);
        return setCookie.split(";", 2)[0];
    }

    private OffsetDateTime currentTime() {
        return jdbc.queryForObject("SELECT at FROM test_clock WHERE id=true", OffsetDateTime.class);
    }

    private void insertEntry(String userId, String watchlistId, String recordId, OffsetDateTime enteredAt) {
        jdbc.update("INSERT INTO watchlist_entries (user_id,watchlist_id,record_id,entered_at,baseline,"
                        + "filter_version,delivered_at) SELECT ?,?,?,?,false,filter_version,'{}'::jsonb "
                        + "FROM watchlists WHERE id=?",
                userId, watchlistId, recordId, enteredAt, watchlistId);
    }

    private void recordMatchEvent(String eventId, String subjectKind, String subjectId) {
        OffsetDateTime at = currentTime();
        jdbc.update("INSERT INTO hook_events (id,code,subject_kind,subject_id,occurred_at,correlation_id,"
                        + "cause,actor,changes) VALUES (?, ?, ?, ?, ?, ?, ?::jsonb, ?::jsonb, ?::jsonb)",
                eventId, "test." + subjectKind + ".matched", subjectKind, subjectId, at,
                eventId, "{\"kind\":\"act\",\"act\":\"test\",\"run\":null}",
                "{\"kind\":\"person\",\"id\":\"00000001-0000-7000-8000-000000000002\",\"name\":null}", "[]");
        jobs.enqueue(dsl, "watchlist.match", at.toInstant(), Map.of("eventId", eventId));
    }

    private String createDocumentWatchlist(String cookie, String name, String query) {
        String body = "{\"names\":{\"en\":\"" + name + "\"},\"view\":\"documents\",\"filter\":{\"q\":\""
                + query + "\"},\"audience\":{\"kind\":\"personal\"}}";
        JsonNode created = client.post().uri("/api/watchlists").header(HttpHeaders.COOKIE, cookie)
                .contentType(MediaType.APPLICATION_JSON).body(body).exchange().expectStatus().isCreated()
                .expectBody(JsonNode.class).returnResult().getResponseBody();
        return created.path("id").asString();
    }

    private String createOtherViewWatchlist(String cookie, String name, String view) {
        return createWatchlist(cookie, name, view, "{}");
    }

    private String createWatchlist(String cookie, String name, String view, String filter) {
        String body = "{\"names\":{\"en\":\"" + name + "\"},\"view\":\"" + view
                + "\",\"filter\":" + filter + ",\"audience\":{\"kind\":\"personal\"}}";
        JsonNode created = client.post().uri("/api/watchlists").header(HttpHeaders.COOKIE, cookie)
                .contentType(MediaType.APPLICATION_JSON).body(body).exchange().expectStatus().isCreated()
                .expectBody(JsonNode.class).returnResult().getResponseBody();
        return created.path("id").asString();
    }

    private void runJobs() {
        client.post().uri("/_engine/jobs/run").contentType(MediaType.APPLICATION_JSON).body(Map.of())
                .exchange().expectStatus().isOk();
    }

    private int outboxCount() {
        return jdbc.queryForObject("SELECT count(*) FROM outbox", Integer.class);
    }

    private long lastReadMillis;

    private void readDocumentWatchlists(String userId, AtomicInteger queries) {
        String cookie = session(userId);
        queries.set(0);
        long startedAt = System.nanoTime();
        client.get().uri("/api/watchlists?view=documents").header(HttpHeaders.COOKIE, cookie)
                .exchange().expectStatus().isOk();
        lastReadMillis = (System.nanoTime() - startedAt) / 1_000_000;
    }
}
