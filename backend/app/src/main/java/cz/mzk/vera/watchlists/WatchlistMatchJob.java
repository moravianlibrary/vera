package cz.mzk.vera.watchlists;

import cz.mzk.vera.ids.Ids;
import static cz.mzk.vera.db.tables.Tables.HOOK_EVENTS;
import static cz.mzk.vera.db.tables.Tables.ITERATIONS;
import static cz.mzk.vera.db.tables.Tables.REQUESTS;
import static cz.mzk.vera.db.tables.Tables.PUSH_DEVICES;
import static cz.mzk.vera.db.tables.Tables.WATCHLISTS;
import static cz.mzk.vera.db.tables.Tables.WATCHLIST_ENTRIES;
import static cz.mzk.vera.db.tables.Tables.WATCHLIST_BASELINES;
import static cz.mzk.vera.db.tables.Tables.WATCHLIST_MAIL_WINDOWS;
import static cz.mzk.vera.db.tables.Tables.WATCHLIST_MEMBERSHIPS;
import static cz.mzk.vera.db.tables.Tables.WATCHLIST_PUSH_BATCHES;
import static cz.mzk.vera.db.tables.Tables.WATCHLIST_VIEWERS;
import static cz.mzk.vera.db.tables.Tables.WATCHLIST_VIEWERS;
import static cz.mzk.vera.db.tables.Tables.RUNS;
import static cz.mzk.vera.db.tables.Tables.PROJECTS;
import static cz.mzk.vera.db.tables.Tables.PROJECT_MEMBERS;
import static cz.mzk.vera.db.tables.Tables.PROJECT_MEMBER_GROUPS;
import static cz.mzk.vera.db.tables.Tables.GROUP_MEMBERS;

import cz.mzk.vera.account.AccountQueries;
import cz.mzk.vera.documents.DocumentQueries;
import cz.mzk.vera.jobs.Job;
import cz.mzk.vera.jobs.JobKind;
import cz.mzk.vera.jobs.Jobs;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import org.jooq.DSLContext;
import org.jooq.JSONB;
import org.jooq.Record;
import org.jooq.Field;
import org.jooq.impl.DSL;
import cz.mzk.vera.db.tables.tables.records.HookEventsRecord;
import org.springframework.stereotype.Component;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

// WATCH-new; WATCH-mail-batch. Event matching runs after the act's transaction has committed.
@Component
public final class WatchlistMatchJob implements JobKind<WatchlistMatchJob.Match> {
    private static final Logger LOG = LoggerFactory.getLogger(WatchlistMatchJob.class);
    private static final Duration MAIL_WINDOW = Duration.ofMinutes(15);
    private final DSLContext dsl;
    private final JsonMapper json;
    private final Clock clock;
    private final Jobs jobs;
    private final WatchlistQueries watchlists;
    private final WatchlistAudiences audiences;
    private final DocumentQueries documents;
    private final AccountQueries account;

    public WatchlistMatchJob(DSLContext dsl, JsonMapper json, Clock clock, Jobs jobs,
            WatchlistQueries watchlists, WatchlistAudiences audiences,
            DocumentQueries documents, AccountQueries account) {
        this.dsl = dsl;
        this.json = json;
        this.clock = clock;
        this.jobs = jobs;
        this.watchlists = watchlists;
        this.audiences = audiences;
        this.documents = documents;
        this.account = account;
    }

    @Override
    public String name() {
        return "watchlist.match";
    }

    public int ensureBaseline(String watchlistId, List<String> userIds) {
        if (!userIds.isEmpty()) {
            Field<Boolean> complete = WATCHLIST_BASELINES.BASELINE_COMPLETE;
            Integer version = dsl.select(WATCHLISTS.FILTER_VERSION).from(WATCHLISTS)
                    .where(WATCHLISTS.ID.eq(watchlistId)).fetchOne(WATCHLISTS.FILTER_VERSION);
            boolean alreadyComplete = dsl.fetchExists(dsl.selectOne().from(WATCHLIST_BASELINES)
                    .where(WATCHLIST_BASELINES.USER_ID.in(userIds))
                    .and(WATCHLIST_BASELINES.WATCHLIST_ID.eq(watchlistId))
                    .and(WATCHLIST_BASELINES.FILTER_VERSION.eq(version))
                    .and(complete.isTrue()));
            if (alreadyComplete) return 0;
        }
        WatchlistQueries.OpenableSnapshot snapshot = watchlists.openableSnapshot();
        List<Map<String, Object>> recipients = snapshot.byUser().entrySet().stream()
                .filter(entry -> entry.getValue().stream().anyMatch(row -> watchlistId.equals(row.get("id"))))
                .map(entry -> entry.getValue().stream().filter(row -> watchlistId.equals(row.get("id")))
                        .findFirst().orElseThrow()).toList();
        Map<String, Object> summary = recipients.stream().findFirst().orElse(null);
        if (summary == null) return 0;
        List<String> baselineUsers = userIds.isEmpty()
                ? snapshot.byUser().entrySet().stream()
                        .filter(entry -> entry.getValue().stream().anyMatch(row -> watchlistId.equals(row.get("id"))))
                        .map(Map.Entry::getKey).sorted().toList()
                : userIds;
        if (baselineUsers.isEmpty()) return 0;
        int version = ((Number) summary.get("filterVersion")).intValue();
        String view = (String) summary.get("view");
        JsonNode filter = json.valueToTree(summary.get("filter"));
        return dsl.transactionResult(configuration -> {
            DSLContext tx = DSL.using(configuration);
            var insert = tx.insertInto(WATCHLIST_BASELINES, WATCHLIST_BASELINES.USER_ID,
                    WATCHLIST_BASELINES.WATCHLIST_ID, WATCHLIST_BASELINES.FILTER_VERSION)
                    .values(baselineUsers.getFirst(), watchlistId, version);
            for (int index = 1; index < baselineUsers.size(); index++)
                insert = insert.values(baselineUsers.get(index), watchlistId, version);
            insert.onConflictDoNothing().execute();
            return completeBaseline(tx, watchlistId, version, view, filter, baselineUsers, snapshot.fingerprints());
        });
    }

    @Override
    public Match call(Job job) {
        String eventId = job.payload().path("eventId").asString();
        HookEventsRecord event = dsl.selectFrom(HOOK_EVENTS).where(HOOK_EVENTS.ID.eq(eventId)).fetchOne();
        return event == null ? null : new Match(eventId, event.getSubjectKind(), event.getSubjectId(),
                event.getOccurredAt().toInstant());
    }

    @Override
    public void apply(DSLContext tx, Job job, Match event) {
        if (event == null) {
            return;
        }
        HookEventsRecord existing = tx.selectFrom(HOOK_EVENTS).where(HOOK_EVENTS.ID.eq(event.eventId())).fetchOne();
        if (existing == null) {
            return;
        }
        String documentId = documentId(event.subjectKind(), event.subjectId());
        if (documentId == null && !List.of("list", "iteration", "project", "category", "mix",
                "intention", "run").contains(event.subjectKind())) {
            return;
        }
        for (Map.Entry<String, WatchlistAudiences.Audience> item : audiences.byWatchlist().entrySet()) {
            Map<String, Object> summary = item.getValue().summary();
            String view = (String) summary.get("view");
            if (!List.of("documents", "my-documents", "requests", "validations", "lists",
                    "projects", "categories", "mixes", "intentions", "tasks").contains(view)) continue;
            String recordId = recordId(view, event, documentId);
            List<String> userIds = item.getValue().userIds().stream().sorted().toList();
            if (recordId == null || userIds.isEmpty()) continue;
            String id = item.getKey();
            int filterVersion = (Integer) summary.get("filterVersion");
            var baselines = tx.insertInto(WATCHLIST_BASELINES,
                    WATCHLIST_BASELINES.USER_ID, WATCHLIST_BASELINES.WATCHLIST_ID,
                    WATCHLIST_BASELINES.FILTER_VERSION)
                    .values(userIds.get(0), id, filterVersion);
            for (int index = 1; index < userIds.size(); index++) {
                baselines = baselines.values(userIds.get(index), id, filterVersion);
            }
            baselines.onConflictDoNothing().execute();

            JsonNode filter = json.valueToTree(summary.get("filter"));
            completeBaseline(tx, id, filterVersion, view, filter, userIds, item.getValue().fingerprints());
            List<String> matchingUsers = matchingUsers(view, filter, userIds, recordId, event.subjectId(),
                    item.getValue().fingerprints()).users();
            List<String> nonmatching = userIds.stream().filter(userId -> !matchingUsers.contains(userId)).toList();
            if (!nonmatching.isEmpty()) {
                tx.deleteFrom(WATCHLIST_MEMBERSHIPS).where(WATCHLIST_MEMBERSHIPS.USER_ID.in(nonmatching))
                        .and(WATCHLIST_MEMBERSHIPS.WATCHLIST_ID.eq(id))
                        .and(WATCHLIST_MEMBERSHIPS.RECORD_ID.eq(recordId)).execute();
            }
            if (matchingUsers.isEmpty()) {
                continue;
            }
            var memberships = tx.insertInto(WATCHLIST_MEMBERSHIPS,
                    WATCHLIST_MEMBERSHIPS.USER_ID, WATCHLIST_MEMBERSHIPS.WATCHLIST_ID,
                    WATCHLIST_MEMBERSHIPS.RECORD_ID).values(matchingUsers.get(0), id, recordId);
            for (int index = 1; index < matchingUsers.size(); index++) {
                memberships = memberships.values(matchingUsers.get(index), id, recordId);
            }
            List<String> entering = memberships.onConflictDoNothing()
                    .returning(WATCHLIST_MEMBERSHIPS.USER_ID).fetch(WATCHLIST_MEMBERSHIPS.USER_ID);
            if (entering.isEmpty()) continue;
            boolean baseline = event.at().isBefore(OffsetDateTime.parse((String) summary.get("createdAt")).toInstant());
            var entries = tx.insertInto(WATCHLIST_ENTRIES, WATCHLIST_ENTRIES.USER_ID,
                    WATCHLIST_ENTRIES.WATCHLIST_ID, WATCHLIST_ENTRIES.RECORD_ID,
                    WATCHLIST_ENTRIES.ENTERED_AT, WATCHLIST_ENTRIES.BASELINE,
                    WATCHLIST_ENTRIES.FILTER_VERSION, WATCHLIST_ENTRIES.DELIVERED_AT)
                    .values(entering.getFirst(), id, recordId, event.at().atOffset(ZoneOffset.UTC),
                            baseline, filterVersion, JSONB.valueOf("{}"));
            for (int index = 1; index < entering.size(); index++) {
                entries = entries.values(entering.get(index), id, recordId, event.at().atOffset(ZoneOffset.UTC),
                        baseline, filterVersion, JSONB.valueOf("{}"));
            }
            List<String> notified = entries.onConflictDoNothing().returning(WATCHLIST_ENTRIES.USER_ID)
                    .fetch(WATCHLIST_ENTRIES.USER_ID);
            if (!baseline) for (String userId : notified) queueForPerson(tx, userId, id, recordId, event.at());
        }
    }

    private int completeBaseline(DSLContext tx, String watchlistId, int filterVersion, String view,
            JsonNode filter, List<String> userIds, Map<String, String> fingerprints) {
        Field<Boolean> complete = WATCHLIST_BASELINES.BASELINE_COMPLETE;
        List<String> pending = tx.select(WATCHLIST_BASELINES.USER_ID).from(WATCHLIST_BASELINES)
                .where(WATCHLIST_BASELINES.WATCHLIST_ID.eq(watchlistId))
                .and(WATCHLIST_BASELINES.FILTER_VERSION.eq(filterVersion))
                .and(complete.isFalse()).fetch(WATCHLIST_BASELINES.USER_ID);
        if (pending.isEmpty()) return 0;
        Map<String, List<String>> groups = new HashMap<>();
        for (String userId : pending) {
            groups.computeIfAbsent(fingerprints.getOrDefault(userId, ""), ignored -> new ArrayList<>()).add(userId);
        }
        int membershipsAdded = 0;
        for (List<String> group : groups.values()) {
            List<String> recordIds = watchlists.matchingRecordIds(view, filter, group.getFirst());
            int rowsPerChunk = 1000;
            int totalRows = recordIds.size() * group.size();
            for (int start = 0; start < totalRows; start += rowsPerChunk) {
                var insert = tx.insertInto(WATCHLIST_MEMBERSHIPS, WATCHLIST_MEMBERSHIPS.USER_ID,
                        WATCHLIST_MEMBERSHIPS.WATCHLIST_ID, WATCHLIST_MEMBERSHIPS.RECORD_ID);
                int end = Math.min(start + rowsPerChunk, totalRows);
                for (int row = start; row < end; row++) {
                    insert = insert.values(group.get(row / recordIds.size()), watchlistId,
                            recordIds.get(row % recordIds.size()));
                }
                membershipsAdded += insert.onConflictDoNothing().execute();
            }
        }
        tx.update(WATCHLIST_BASELINES).set(complete, true)
                .where(WATCHLIST_BASELINES.WATCHLIST_ID.eq(watchlistId))
                .and(WATCHLIST_BASELINES.FILTER_VERSION.eq(filterVersion))
                .and(WATCHLIST_BASELINES.USER_ID.in(pending)).execute();
        return membershipsAdded;
    }

    // A baseline the backfill leaves incomplete is completed by the next start or by its next match,
    // so a failure here is logged and never keeps VERA from starting.
    @EventListener(ApplicationReadyEvent.class)
    public void backfillIncompleteBaselines() {
        try {
            completeBaselines();
        } catch (RuntimeException failure) {
            LOG.warn("Watchlist baselines were not completed at start-up; the next start retries", failure);
        }
    }

    private void completeBaselines() {
        Field<Boolean> complete = WATCHLIST_BASELINES.BASELINE_COMPLETE;
        var old = dsl.select(WATCHLIST_BASELINES.USER_ID, WATCHLIST_BASELINES.WATCHLIST_ID,
                WATCHLIST_BASELINES.FILTER_VERSION, WATCHLISTS.VIEW, WATCHLISTS.FILTER)
                .from(WATCHLIST_BASELINES).join(WATCHLISTS).on(WATCHLISTS.ID.eq(WATCHLIST_BASELINES.WATCHLIST_ID))
                .where(complete.isFalse()).fetch();
        Map<String, String> fingerprints = watchlists.openableSnapshot().fingerprints();
        Map<String, Record> byKey = new HashMap<>();
        old.forEach(row -> byKey.put(row.get(WATCHLIST_BASELINES.WATCHLIST_ID) + ":"
                + row.get(WATCHLIST_BASELINES.FILTER_VERSION), row));
        int memberships = 0;
        for (Record row : byKey.values()) {
            String id = row.get(WATCHLIST_BASELINES.WATCHLIST_ID);
            int version = row.get(WATCHLIST_BASELINES.FILTER_VERSION);
            memberships += dsl.transactionResult(configuration -> {
                DSLContext tx = org.jooq.impl.DSL.using(configuration);
                List<String> users = old.stream().filter(candidate -> id.equals(candidate.get(WATCHLIST_BASELINES.WATCHLIST_ID))
                        && version == candidate.get(WATCHLIST_BASELINES.FILTER_VERSION))
                        .map(candidate -> candidate.get(WATCHLIST_BASELINES.USER_ID)).distinct().toList();
                return completeBaseline(tx, id, version, row.get(WATCHLISTS.VIEW),
                        json.readTree(row.get(WATCHLISTS.FILTER).data()), users, fingerprints);
            });
        }
        Set<String> watchlistIds = watchlists.openableSnapshot().byUser().values().stream()
                .flatMap(List::stream).map(row -> (String) row.get("id")).collect(java.util.stream.Collectors.toSet());
        int completed = byKey.size();
        for (String watchlistId : watchlistIds) {
            memberships += ensureBaseline(watchlistId, List.of());
            completed++;
        }
        LOG.info("Completed {} watchlist baselines and inserted {} memberships", completed, memberships);
    }

    MatchingUsers matchingUsers(String view, JsonNode filter, List<String> userIds,
            String recordId, String subjectId, Map<String, String> fingerprints) {
        // SCOPE-own; VIEW-tasks: own reach and `by=me` name the viewer.
        String identityPermission = switch (view) {
            case "documents" -> "iteration.read:own";
            case "my-documents" -> "request.read_mine:";
            case "tasks" -> "task.read_own:own";
            default -> null;
        };
        boolean taskMe = "tasks".equals(view) && containsMe(filter.path("by").asString(""));
        Set<String> related = identityPermission == null && !taskMe
                ? Set.of() : relatedUsers(view, recordId, subjectId);
        if (taskMe) {
            Set<String> named = new HashSet<>(related);
            List.of(filter.path("by").asString("").split(",")).stream().map(String::trim)
                    .filter(value -> !value.isBlank() && !"me".equals(value)).forEach(named::add);
            related = Set.copyOf(named);
        }
        Map<String, List<String>> groups = new HashMap<>();
        for (String userId : userIds) {
            String fingerprint = fingerprints.getOrDefault(userId, "");
            boolean identityScoped = identityPermission != null && fingerprint.contains(identityPermission);
            if ((identityScoped || taskMe) && !related.contains(userId)) continue;
            String key = identityScoped || taskMe ? fingerprint + "|viewer:" + userId : fingerprint;
            groups.computeIfAbsent(key, ignored -> new ArrayList<>()).add(userId);
        }
        List<String> matching = new ArrayList<>();
        int evaluations = groups.size();
        groups.values().forEach(group -> {
            if (watchlists.matchesRecord(view, filter, group.getFirst(), recordId, subjectId)) {
                matching.addAll(group);
            }
        });
        return new MatchingUsers(List.copyOf(matching), evaluations);
    }

    private boolean containsMe(String values) {
        return List.of(values.split(",")).stream().map(String::trim).anyMatch("me"::equals);
    }

    private Set<String> relatedUsers(String view, String recordId, String subjectId) {
        if ("tasks".equals(view)) {
            String starter = dsl.select(RUNS.STARTED_BY).from(RUNS).where(RUNS.ID.eq(recordId))
                    .fetchOne(RUNS.STARTED_BY);
            return starter == null ? Set.of() : Set.of(starter);
        }
        if ("requests".equals(view)) {
            return new HashSet<>(dsl.select(REQUESTS.REQUESTER_ID).from(REQUESTS)
                    .where(REQUESTS.ID.eq(subjectId)).fetch(REQUESTS.REQUESTER_ID));
        }
        if ("documents".equals(view) || "my-documents".equals(view)) {
            Field<String> userId = org.jooq.impl.DSL.field("related_user_id", String.class);
            var requesters = dsl.select(REQUESTS.REQUESTER_ID.as("related_user_id")).from(REQUESTS)
                    .where(REQUESTS.DOCUMENT_ID.eq(recordId));
            var managers = dsl.select(PROJECTS.MANAGER_ID.as("related_user_id")).from(REQUESTS)
                    .join(PROJECTS).on(PROJECTS.ID.eq(REQUESTS.PROJECT_ID))
                    .where(REQUESTS.DOCUMENT_ID.eq(recordId));
            var members = dsl.select(PROJECT_MEMBERS.USER_ID.as("related_user_id")).from(REQUESTS)
                    .join(PROJECT_MEMBERS).on(PROJECT_MEMBERS.PROJECT_ID.eq(REQUESTS.PROJECT_ID))
                    .where(REQUESTS.DOCUMENT_ID.eq(recordId));
            var groupMembers = dsl.select(GROUP_MEMBERS.USER_ID.as("related_user_id")).from(REQUESTS)
                    .join(PROJECT_MEMBER_GROUPS).on(PROJECT_MEMBER_GROUPS.PROJECT_ID.eq(REQUESTS.PROJECT_ID))
                    .join(GROUP_MEMBERS).on(GROUP_MEMBERS.GROUP_ID.eq(PROJECT_MEMBER_GROUPS.GROUP_ID))
                    .where(REQUESTS.DOCUMENT_ID.eq(recordId));
            return new HashSet<>(requesters.union(managers).union(members).union(groupMembers)
                    .fetch(userId));
        }
        return Set.of();
    }

    private void queueForPerson(DSLContext tx, String userId, String watchlistId,
            String recordId, Instant at) {
        jobs.enqueue(tx, "watchlist.chat", at,
                Map.of("userId", userId, "watchlistId", watchlistId, "recordId", recordId));
        queuePush(tx, userId, watchlistId, at);
        JsonNode settings = account.settings(userId).path("notifications");
        if (settings.path("doNotSend").asBoolean()) {
            return;
        }
        Instant end = at.plus(MAIL_WINDOW);
        Record existing = tx.selectFrom(WATCHLIST_MAIL_WINDOWS).where(WATCHLIST_MAIL_WINDOWS.USER_ID.eq(userId))
                .and(WATCHLIST_MAIL_WINDOWS.STATE.eq("waiting"))
                .and(WATCHLIST_MAIL_WINDOWS.SEND_AT.gt(at.atOffset(ZoneOffset.UTC)))
                .and(WATCHLIST_MAIL_WINDOWS.SEND_AT.le(end.atOffset(ZoneOffset.UTC)))
                .orderBy(WATCHLIST_MAIL_WINDOWS.SEND_AT).limit(1).fetchOne();
        if (existing != null) {
            return;
        }
        String id = Ids.next();
        boolean inserted = tx.insertInto(WATCHLIST_MAIL_WINDOWS)
                .set(WATCHLIST_MAIL_WINDOWS.ID, id)
                .set(WATCHLIST_MAIL_WINDOWS.USER_ID, userId)
                .set(WATCHLIST_MAIL_WINDOWS.SEND_AT, end.atOffset(ZoneOffset.UTC))
                .set(WATCHLIST_MAIL_WINDOWS.STATE, "waiting")
                .onConflictDoNothing().execute() > 0;
        if (inserted) {
            jobs.enqueue(tx, "watchlist.mail", end, Map.of("windowId", id));
        }
    }

    private void queuePush(DSLContext tx, String userId, String watchlistId, Instant at) {
        JsonNode settings = account.settings(userId).path("notifications");
        JsonNode channelsOff = settings.path("channelsOff");
        for (JsonNode channel : channelsOff) {
            if ("push".equals(channel.asString())) {
                return;
            }
        }
        Record viewer = tx.selectFrom(WATCHLIST_VIEWERS).where(WATCHLIST_VIEWERS.USER_ID.eq(userId))
                .and(WATCHLIST_VIEWERS.WATCHLIST_ID.eq(watchlistId)).fetchOne();
        if (settings.path("doNotSend").asBoolean() || viewer == null
                || !viewer.get(WATCHLIST_VIEWERS.PUSH)
                || !tx.fetchExists(tx.selectOne().from(PUSH_DEVICES).where(PUSH_DEVICES.USER_ID.eq(userId)))) {
            return;
        }
        Record batch = tx.selectFrom(WATCHLIST_PUSH_BATCHES).where(WATCHLIST_PUSH_BATCHES.USER_ID.eq(userId))
                .and(WATCHLIST_PUSH_BATCHES.WATCHLIST_ID.eq(watchlistId))
                .and(WATCHLIST_PUSH_BATCHES.STATE.eq("waiting"))
                .orderBy(WATCHLIST_PUSH_BATCHES.FIRST_AT).limit(1).fetchOne();
        Instant sendAt;
        String batchId;
        if (batch == null) {
            batchId = Ids.next();
            sendAt = at.plusSeconds(5);
            tx.insertInto(WATCHLIST_PUSH_BATCHES).set(WATCHLIST_PUSH_BATCHES.ID, batchId)
                    .set(WATCHLIST_PUSH_BATCHES.USER_ID, userId)
                    .set(WATCHLIST_PUSH_BATCHES.WATCHLIST_ID, watchlistId)
                    .set(WATCHLIST_PUSH_BATCHES.FIRST_AT, at.atOffset(ZoneOffset.UTC))
                    .set(WATCHLIST_PUSH_BATCHES.SEND_AT, sendAt.atOffset(ZoneOffset.UTC))
                    .set(WATCHLIST_PUSH_BATCHES.STATE, "waiting").execute();
        } else {
            batchId = batch.get(WATCHLIST_PUSH_BATCHES.ID);
            Instant quiet = at.plusSeconds(5);
            Instant ceiling = batch.get(WATCHLIST_PUSH_BATCHES.FIRST_AT).toInstant().plusSeconds(30);
            sendAt = quiet.isBefore(ceiling) ? quiet : ceiling;
            tx.update(WATCHLIST_PUSH_BATCHES).set(WATCHLIST_PUSH_BATCHES.SEND_AT, sendAt.atOffset(ZoneOffset.UTC))
                    .where(WATCHLIST_PUSH_BATCHES.ID.eq(batchId)).execute();
        }
        jobs.enqueue(tx, "watchlist.push", sendAt, Map.of("batchId", batchId));
    }

    private String documentId(String kind, String id) {
        if ("document".equals(kind)) {
            return id;
        }
        if ("request".equals(kind)) {
            return dsl.select(REQUESTS.DOCUMENT_ID).from(REQUESTS).where(REQUESTS.ID.eq(id))
                    .fetchOne(REQUESTS.DOCUMENT_ID);
        }
        if ("proposal".equals(kind)) {
            return id;
        }
        if ("iteration".equals(kind)) {
            return dsl.select(ITERATIONS.DOCUMENT_ID).from(ITERATIONS).where(ITERATIONS.ID.eq(id))
                    .fetchOne(ITERATIONS.DOCUMENT_ID);
        }
        return null;
    }

    private String recordId(String view, Match event, String documentId) {
        String kind = event.subjectKind();
        if ("requests".equals(view)) {
            return "request".equals(kind) ? documentId : null;
        }
        if (("projects".equals(view) && "project".equals(kind))
                || ("categories".equals(view) && "category".equals(kind))
                || ("mixes".equals(view) && "mix".equals(kind))
                || ("intentions".equals(view) && "intention".equals(kind))
                || ("tasks".equals(view) && "run".equals(kind))) {
            return event.subjectId();
        }
        if (List.of("projects", "categories", "mixes", "intentions", "tasks").contains(view)) {
            return null;
        }
        if ("lists".equals(view)) {
            return "list".equals(event.subjectKind()) ? event.subjectId() : null;
        }
        if ("validations".equals(view)) {
            return "iteration".equals(event.subjectKind()) ? event.subjectId() : null;
        }
        if ("list".equals(event.subjectKind())) {
            return null;
        }
        return documentId;
    }

    public record Match(String eventId, String subjectKind, String subjectId, Instant at) {}
    record MatchingUsers(List<String> users, int evaluations) { }
}
