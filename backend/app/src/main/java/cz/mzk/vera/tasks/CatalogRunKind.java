package cz.mzk.vera.tasks;

import static cz.mzk.vera.db.tables.Tables.CATALOG_MIRROR;
import static cz.mzk.vera.db.tables.Tables.CATALOG_MIRROR_KEYS;
import static cz.mzk.vera.db.tables.Tables.CATALOG_MIRROR_SYNC;
import static cz.mzk.vera.db.tables.Tables.DOCUMENTS;
import static cz.mzk.vera.db.tables.Tables.ITERATIONS;
import static cz.mzk.vera.db.tables.Tables.PLUGIN_CURSORS;
import static cz.mzk.vera.db.tables.Tables.PLUGIN_INSTANCES;
import static cz.mzk.vera.db.tables.Tables.RUNS;
import static cz.mzk.vera.db.tables.Tables.RUN_TARGETS;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.noCondition;

import cz.mzk.vera.iterations.IterationReviewCommands;
import cz.mzk.vera.documents.CatalogMirrorWriter;
import cz.mzk.vera.plugin.catalog.ChangeFeed;
import cz.mzk.vera.plugin.catalog.CatalogAdapter;
import cz.mzk.vera.plugin.catalog.CatalogReplacement;
import cz.mzk.vera.plugin.catalog.ReadAnswer;
import cz.mzk.vera.plugin.catalog.ReadInput;
import cz.mzk.vera.plugin.catalog.ChangesAnswer;
import cz.mzk.vera.plugin.catalog.ChangesInput;
import cz.mzk.vera.plugin.catalog.MirroredCatalog;
import cz.mzk.vera.plugin.catalog.MirrorReparser;
import cz.mzk.vera.plugin.catalog.ReparseInput;
import cz.mzk.vera.plugin.catalog.SyncAnswer;
import cz.mzk.vera.plugin.catalog.SyncInput;
import cz.mzk.vera.pluginhost.PluginCalls;
import cz.mzk.vera.pluginhost.PluginOutcome;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jooq.DSLContext;
import org.jooq.JSONB;
import org.jooq.Record;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

// PLG-api-cursor; PLG-api-mirror; PLG-api-record-change.
@Component
public class CatalogRunKind implements RunKind {
    // PLG-api-mirror: VERA's own cursor for reading held records again after a pass, so many a call.
    private static final String HELD_CHECK = "sync:held";
    private static final int HELD_BATCH = 30;
    private static final int REPARSE_BATCH = 200;

    private final DSLContext dsl;
    private final PluginCalls calls;
    private final RunSets runSets;
    private final IterationReviewCommands reviewCommands;
    private final Clock clock;
    private final JsonMapper json;
    private final CatalogMirrorWriter mirrorWriter;

    public CatalogRunKind(DSLContext dsl, PluginCalls calls, RunSets runSets,
            IterationReviewCommands reviewCommands, Clock clock, JsonMapper json,
            CatalogMirrorWriter mirrorWriter) {
        this.dsl = dsl;
        this.calls = calls;
        this.runSets = runSets;
        this.reviewCommands = reviewCommands;
        this.clock = clock;
        this.json = json;
        this.mirrorWriter = mirrorWriter;
    }

    @Override
    public boolean supports(String kind, String coreName) {
        return "CatalogAdapter".equals(kind);
    }

    @Override
    public Call call(Context context) {
        if ("reparse".equals(context.coreName())) return reparse(context);
        String recheckOperation = recheckOperation(context.runId());
        String recheckMarker = dsl.select(PLUGIN_CURSORS.CURSOR).from(PLUGIN_CURSORS)
                .where(PLUGIN_CURSORS.INSTANCE_ID.eq(context.instanceId())
                        .and(PLUGIN_CURSORS.OPERATION.eq(recheckOperation)))
                .fetchOne(PLUGIN_CURSORS.CURSOR);
        if (recheckMarker != null) {
            Set<Integer> affected = markerPositions(recheckMarker);
            List<TargetAnswer> answers = context.targets().stream().map(target -> new TargetAnswer(target,
                    affected.contains(target.position())
                            ? reviewCommands.callCatalogChanged(target.documentId()) : null, null, false)).toList();
            return new Call(answers, List.of(), answers.size(), false, null, null);
        }
        String heldCursor = dsl.select(PLUGIN_CURSORS.CURSOR).from(PLUGIN_CURSORS)
                .where(PLUGIN_CURSORS.INSTANCE_ID.eq(context.instanceId()))
                .and(PLUGIN_CURSORS.OPERATION.eq(HELD_CHECK)).fetchOne(PLUGIN_CURSORS.CURSOR);
        if (heldCursor != null) {
            return heldCheck(context.instanceId(), heldCursor);
        }
        JsonNode version = json.readTree(context.versions().data()).get(0);
        JsonNode operations = version.path("declares").path("operations");
        String operation;
        if (operations.toString().contains("sync")) {
            operation = "sync";
        } else if (operations.toString().contains("changes")) {
            operation = "changes";
        } else {
            return new Call(List.of(), List.of(), 0, false,
                    "The catalog adapter declares neither sync nor changes.", null);
        }
        String cursor = dsl.select(PLUGIN_CURSORS.CURSOR).from(PLUGIN_CURSORS)
                .where(PLUGIN_CURSORS.INSTANCE_ID.eq(context.instanceId()))
                .and(PLUGIN_CURSORS.OPERATION.eq(operation)).fetchOne(PLUGIN_CURSORS.CURSOR);
        if ("sync".equals(operation)) {
            PluginOutcome<SyncAnswer> outcome = calls.call(context.instanceId(), CatalogAdapter.class,
                    operation, (plugin, pluginContext) -> ((MirroredCatalog) plugin)
                            .sync(pluginContext, new SyncInput(cursor)));
            RunKind.Page page = RunKind.Page.sync(context.instanceId(), operation, outcome, null);
            if (outcome instanceof PluginOutcome.Answered<SyncAnswer> answered) {
                page = new RunKind.Page(page.instanceId(), page.operation(),
                        new SyncPage(answered.answer(), readReplacementUnits(context.instanceId(),
                                answered.answer().replaced())), page.failure(), page.agent());
            }
            return new Call(List.of(), List.of(), 0, false, null, page);
        }
        PluginOutcome<ChangesAnswer> outcome = calls.call(context.instanceId(), CatalogAdapter.class,
                operation, (plugin, pluginContext) -> ((ChangeFeed) plugin)
                        .changes(pluginContext, new ChangesInput(cursor)));
        RunKind.Page page = RunKind.Page.changes(context.instanceId(), operation, outcome, null);
        if (outcome instanceof PluginOutcome.Answered<ChangesAnswer> answered) {
            page = new RunKind.Page(page.instanceId(), page.operation(),
                    new ChangesPage(answered.answer(), readReplacementUnits(context.instanceId(),
                            answered.answer().replaced())), page.failure(), page.agent());
        }
        return new Call(List.of(), List.of(), 0, false, null, page);
    }

    private Call reparse(Context context) {
        var source = CATALOG_MIRROR.field("source", String.class);
        var sourceFormat = CATALOG_MIRROR.field("source_format", String.class);
        Record run = dsl.select(RUNS.CHANGES).from(RUNS).where(RUNS.ID.eq(context.runId())).fetchOne();
        JsonNode counts;
        if (context.offset() == 0) {
            int withSource = dsl.selectCount().from(CATALOG_MIRROR)
                    .where(CATALOG_MIRROR.INSTANCE_ID.eq(context.instanceId())).and(source.isNotNull())
                    .fetchOne(0, int.class);
            int withoutSource = dsl.selectCount().from(CATALOG_MIRROR)
                    .where(CATALOG_MIRROR.INSTANCE_ID.eq(context.instanceId())).and(source.isNull())
                    .fetchOne(0, int.class);
            counts = json.createObjectNode().put("withSource", withSource).put("withoutSource", withoutSource);
        } else {
            JsonNode stored = json.readTree(run.get(RUNS.CHANGES).data());
            counts = stored.path(0);
        }
        int total = counts.path("withSource").asInt();
        int skipped = counts.path("withoutSource").asInt();
        var after = context.offset() == 0 ? noCondition()
                : CATALOG_MIRROR.CATALOG_ID.gt(json.readTree(run.get(RUNS.CHANGES).data())
                        .path(1).path("after").asString());
        List<MirrorRow> rows = dsl.select(CATALOG_MIRROR.CATALOG_ID, source, sourceFormat)
                .from(CATALOG_MIRROR).where(CATALOG_MIRROR.INSTANCE_ID.eq(context.instanceId()))
                .and(source.isNotNull()).and(after)
                .orderBy(CATALOG_MIRROR.CATALOG_ID).limit(REPARSE_BATCH)
                .fetch(row -> new MirrorRow(row.get(CATALOG_MIRROR.CATALOG_ID),
                        row.get(source), row.get(sourceFormat)));
        List<Reparsed> records = new ArrayList<>();
        for (MirrorRow row : rows) {
            PluginOutcome<SyncAnswer.Keep> outcome = calls.call(context.instanceId(), CatalogAdapter.class,
                    "reparse", (plugin, pluginContext) -> ((MirrorReparser) plugin).reparse(pluginContext,
                            new ReparseInput(row.catalogId(), row.source(), row.sourceFormat())));
            if (outcome instanceof PluginOutcome.Answered<SyncAnswer.Keep> answered) {
                records.add(new Reparsed(answered.answer()));
            } else if (outcome instanceof PluginOutcome.Refused<SyncAnswer.Keep> refused) {
                return new Call(List.of(), List.of(), 0, false, refused.code() + ": " + refused.message(), null);
            } else {
                return new Call(List.of(), List.of(), 0, false, "The source record could not be reparsed.", null);
            }
        }
        return new Call(List.of(), List.of(), rows.size(), false, null,
                new RunKind.Page(context.instanceId(), "reparse",
                        new ReparsePage(records, rows.size(), total, skipped,
                                rows.isEmpty() ? "" : rows.get(rows.size() - 1).catalogId()), null, null));
    }

    @Override
    public Applied apply(DSLContext tx, Context context, Call call) {
        if (call.page() == null) {
            for (TargetAnswer answer : call.answers()) {
                if (answer.answer() == null) {
                    continue;
                }
                @SuppressWarnings("unchecked")
                List<IterationReviewCommands.CatalogIterationCheck> checks =
                        (List<IterationReviewCommands.CatalogIterationCheck>) answer.answer();
                reviewCommands.applyCatalogChanged(answer.target().documentId(), checks);
            }
            int count = call.answers().size();
            String operation = recheckOperation(context.runId());
            int itemCount = tx.select(RUNS.ITEM_COUNT).from(RUNS).where(RUNS.ID.eq(context.runId()))
                    .fetchOne(RUNS.ITEM_COUNT);
            boolean finished = context.offset() + count >= itemCount;
            boolean more = markerMore(tx, context.instanceId(), operation);
            if (finished) {
                tx.deleteFrom(PLUGIN_CURSORS).where(PLUGIN_CURSORS.INSTANCE_ID.eq(context.instanceId())
                        .and(PLUGIN_CURSORS.OPERATION.eq(operation))).execute();
            }
            // A pass's held check waits for its rechecks, and the run goes on to it.
            boolean held = tx.fetchExists(PLUGIN_CURSORS, PLUGIN_CURSORS.INSTANCE_ID.eq(context.instanceId())
                    .and(PLUGIN_CURSORS.OPERATION.eq(HELD_CHECK)));
            return new Applied((int) call.answers().stream().filter(answer -> answer.answer() != null).count(),
                    0, count, more || !finished || held, true, false, List.of(), "/documents");
        }
        RunKind.Page page = call.page();
        if (page.failure() != null) {
            return new Applied(0, 0, 0, false, true, false, List.of(page.failure()), "/documents");
        }
        OffsetDateTime now = clock.instant().atOffset(ZoneOffset.UTC);
        if (page.answer() instanceof HeldPage held) {
            for (String catalogId : held.gone()) {
                if (held.decisions().contains(catalogId)) continue;
                dropFromMirror(tx, page.instanceId(), catalogId, now);
                tx.select(DOCUMENTS.ID).from(DOCUMENTS)
                        .where(DOCUMENTS.CATALOG_ID.eq(catalogId)).fetch().forEach(record -> {
                            reviewCommands.catalogGone(record.get(DOCUMENTS.ID), page.instanceId());
                        });
            }
            for (String catalogId : held.restored()) {
                if (held.decisions().contains(catalogId)) continue;
                tx.select(DOCUMENTS.ID).from(DOCUMENTS).where(DOCUMENTS.CATALOG_ID.eq(catalogId))
                        .fetch(DOCUMENTS.ID).forEach(reviewCommands::catalogRestored);
            }
            if (held.done()) {
                tx.deleteFrom(PLUGIN_CURSORS).where(PLUGIN_CURSORS.INSTANCE_ID.eq(page.instanceId())
                        .and(PLUGIN_CURSORS.OPERATION.eq(HELD_CHECK))).execute();
            } else {
                saveCursor(tx, page.instanceId(), HELD_CHECK, held.cursor());
            }
            return new Applied(held.gone().size(), 0, 0, !held.done(), true, false, List.of(), "/documents");
        }
        if (page.answer() instanceof ReparsePage result) {
            for (Reparsed reparsed : result.records()) mirrorWriter.write(tx, page.instanceId(), reparsed.keep(), now);
            boolean more = context.offset() + result.processed() < result.total();
            List<Object> runState = List.of(
                    Map.of("withSource", result.total(), "withoutSource", result.skipped()),
                    Map.of("after", result.after()));
            tx.update(RUNS).set(RUNS.CHANGES, JSONB.valueOf(json.writeValueAsString(runState)))
                    .where(RUNS.ID.eq(context.runId())).execute();
            return new Applied(result.processed(), 0, result.processed(), more, true, false, List.of(), "/plugins");
        }
        List<String> catalogIds = new ArrayList<>();
        List<String> droppedIds = new ArrayList<>();
        List<RunSets.Target> relinkedTargets = new ArrayList<>();
        List<CatalogReplacement> replacements;
        Map<String, List<String>> replacementUnits = new LinkedHashMap<>();
        String nextCursor;
        boolean more;
        if (page.answer() instanceof SyncPage result) {
            SyncAnswer answer = result.answer();
            nextCursor = answer.nextCursor();
            more = answer.hasMore();
            for (SyncAnswer.Keep keep : answer.keep()) {
                mirrorWriter.write(tx, page.instanceId(), keep, now);
                catalogIds.add(keep.catalogId());
            }
            for (String catalogId : answer.drop()) {
                dropFromMirror(tx, page.instanceId(), catalogId, now);
                droppedIds.add(catalogId);
            }
            tx.insertInto(CATALOG_MIRROR_SYNC).set(CATALOG_MIRROR_SYNC.INSTANCE_ID, page.instanceId())
                    .set(CATALOG_MIRROR_SYNC.SYNCED_AT, now)
                    .onConflict(CATALOG_MIRROR_SYNC.INSTANCE_ID).doUpdate()
                    .set(CATALOG_MIRROR_SYNC.SYNCED_AT, now).execute();
            if (!more) {
                droppedIds.addAll(finishRebuild(tx, context, now));
            }
            replacements = answer.replaced();
            replacementUnits.putAll(result.units());
            if (!more) {
                Set<String> decisions = heldDecisions(page.instanceId());
                decisions.addAll(droppedIds);
                replacements.forEach(replacement -> {
                    decisions.add(replacement.oldCatalogId());
                    decisions.add(replacement.newCatalogId());
                });
                // Sync decisions are fresher than the held read in this same pass.
                saveCursor(tx, page.instanceId(), HELD_CHECK, heldCursor("", decisions));
            }
            tx.update(RUNS)
                    .set(RUNS.MIRROR_STORED, coalesce(RUNS.MIRROR_STORED, 0).add(answer.keep().size()))
                    .set(RUNS.MIRROR_DROPPED, coalesce(RUNS.MIRROR_DROPPED, 0).add(droppedIds.size()))
                    .where(RUNS.ID.eq(context.runId())).execute();
        } else {
            ChangesPage result = (ChangesPage) page.answer();
            ChangesAnswer answer = result.answer();
            nextCursor = answer.nextCursor();
            more = nextCursor != null;
            catalogIds.addAll(answer.catalogIds());
            replacements = answer.replaced();
            replacementUnits.putAll(result.units());
        }
        for (String droppedId : droppedIds) {
            List<String> documents = tx.select(DOCUMENTS.ID).from(DOCUMENTS)
                    .where(DOCUMENTS.CATALOG_ID.eq(droppedId)).fetch(DOCUMENTS.ID);
            documents.forEach(documentId -> reviewCommands.catalogGone(documentId, page.instanceId()));
        }
        for (CatalogReplacement replacement : replacements) {
            List<String> documents = tx.select(DOCUMENTS.ID).from(DOCUMENTS)
                    .where(DOCUMENTS.CATALOG_ID.eq(replacement.oldCatalogId())).fetch(DOCUMENTS.ID);
            List<String> units = replacementUnits.getOrDefault(replacement.oldCatalogId(), List.of());
            for (String documentId : documents) {
                reviewCommands.catalogReplacement(documentId, replacement.newCatalogId(), units, context.runId(), page.instanceId());
                if (replacement.newCatalogId().equals(tx.select(DOCUMENTS.CATALOG_ID).from(DOCUMENTS)
                        .where(DOCUMENTS.ID.eq(documentId)).fetchOne(DOCUMENTS.CATALOG_ID))) {
                    relinkedTargets.addAll(tx.select(DOCUMENTS.ID, ITERATIONS.ID).from(DOCUMENTS)
                            .join(ITERATIONS).on(ITERATIONS.DOCUMENT_ID.eq(DOCUMENTS.ID))
                            .where(DOCUMENTS.ID.eq(documentId)).and(ITERATIONS.PROGRESS.ne("Cancelled"))
                            .orderBy(ITERATIONS.ATTEMPT.desc())
                            .fetch(row -> new RunSets.Target(row.get(DOCUMENTS.ID), row.get(ITERATIONS.ID))));
                }
            }
            catalogIds.add(replacement.newCatalogId());
        }
        List<RunSets.Target> held = new ArrayList<>(runSets.heldCatalogTargets(tx, catalogIds));
        held.addAll(relinkedTargets);
        int position = tx.selectCount().from(RUN_TARGETS).where(RUN_TARGETS.RUN_ID.eq(context.runId()))
                .fetchOne(0, int.class);
        Set<String> staged = new HashSet<>(tx.select(RUN_TARGETS.DOCUMENT_ID, RUN_TARGETS.ITERATION_ID)
                .from(RUN_TARGETS).where(RUN_TARGETS.RUN_ID.eq(context.runId()))
                .fetch(row -> row.get(RUN_TARGETS.DOCUMENT_ID) + "/" + row.get(RUN_TARGETS.ITERATION_ID)));
        List<Integer> affected = new ArrayList<>();
        for (RunSets.Target target : held) {
            if (!staged.add(target.documentId() + "/" + target.iterationId())) {
                continue;
            }
            tx.insertInto(RUN_TARGETS).set(RUN_TARGETS.RUN_ID, context.runId())
                    .set(RUN_TARGETS.POSITION, position).set(RUN_TARGETS.DOCUMENT_ID, target.documentId())
                    .set(RUN_TARGETS.ITERATION_ID, target.iterationId()).execute();
            affected.add(position++);
        }
        saveCursor(tx, page.instanceId(), page.operation(), nextCursor);
        boolean recheck = !affected.isEmpty();
        if (recheck) {
            saveCursor(tx, page.instanceId(), recheckOperation(context.runId()), markerOf(more, affected));
        }
        boolean heldCheck = page.answer() instanceof SyncPage && !more;
        return new Applied(affected.size(), affected.size(), 0, more || recheck || heldCheck,
                true, false, List.of(), "/documents");
    }

    // PLG-api-mirror: a catalog may not report every deletion, so after a pass each record a document
    // names is read again; one not found any more is dropped as the catalog would have dropped it.
    private Call heldCheck(String instanceId, String after) {
        HeldCursor cursor = parseHeldCursor(after);
        after = cursor.after();
        JsonNode storedBases = json.readTree(dsl.select(PLUGIN_INSTANCES.CATALOG_BASES).from(PLUGIN_INSTANCES)
                .where(PLUGIN_INSTANCES.ID.eq(instanceId)).fetchOne(PLUGIN_INSTANCES.CATALOG_BASES).data());
        List<String> bases = storedBases.valueStream().map(JsonNode::asString).toList();
        var belongsToInstance = bases.isEmpty() ? noCondition()
                : org.jooq.impl.DSL.or(bases.stream().map(base -> DOCUMENTS.CATALOG_ID.like(base + "-%")).toList());
        List<String> catalogIds = dsl.selectDistinct(DOCUMENTS.CATALOG_ID).from(DOCUMENTS)
                .where(belongsToInstance)
                .and(DOCUMENTS.CATALOG_ID.gt(after))
                .orderBy(DOCUMENTS.CATALOG_ID).limit(HELD_BATCH).fetch(DOCUMENTS.CATALOG_ID);
        List<String> gone = new ArrayList<>();
        List<String> restored = new ArrayList<>();
        String last = after;
        boolean stopped = false;
        for (String catalogId : catalogIds) {
            PluginOutcome<ReadAnswer> read = calls.call(instanceId, CatalogAdapter.class, "read",
                    (plugin, pluginContext) -> plugin.read(pluginContext, new ReadInput(catalogId)));
            if (read instanceof PluginOutcome.Unavailable<ReadAnswer>) {
                stopped = true;
                break;
            }
            if (read instanceof PluginOutcome.Refused<ReadAnswer> refused && "not_found".equals(refused.code())) {
                gone.add(catalogId);
            } else if (read instanceof PluginOutcome.Answered<ReadAnswer>) {
                restored.add(catalogId);
            }
            last = catalogId;
        }
        // Nothing read: the run fails and the next one starts here again.
        String failure = stopped && last.equals(after) ? "The source did not answer." : null;
        boolean done = !stopped && catalogIds.size() < HELD_BATCH;
        return new Call(List.of(), List.of(), 0, false, null,
                new RunKind.Page(instanceId, HELD_CHECK,
                        new HeldPage(gone, restored, heldCursor(last, cursor.decisions()),
                                cursor.decisions(), done), failure, null));
    }

    private Set<String> heldDecisions(String instanceId) {
        String stored = dsl.select(PLUGIN_CURSORS.CURSOR).from(PLUGIN_CURSORS)
                .where(PLUGIN_CURSORS.INSTANCE_ID.eq(instanceId))
                .and(PLUGIN_CURSORS.OPERATION.eq(HELD_CHECK)).fetchOne(PLUGIN_CURSORS.CURSOR);
        return new HashSet<>(parseHeldCursor(stored == null ? "" : stored).decisions());
    }

    private String heldCursor(String after, java.util.Collection<String> decisions) {
        return after + "|" + String.join(",", decisions.stream().sorted().toList());
    }

    private HeldCursor parseHeldCursor(String cursor) {
        int separator = cursor.indexOf('|');
        if (separator < 0) return new HeldCursor(cursor, List.of());
        String decisions = cursor.substring(separator + 1);
        return new HeldCursor(cursor.substring(0, separator), decisions.isEmpty()
                ? List.of() : List.of(decisions.split(",")));
    }

    // PLG-api-mirror: a dropped record a document names stays as last fetched, out of search and
    // lookups; any other leaves the mirror.
    private void dropFromMirror(DSLContext tx, String instanceId, String catalogId, OffsetDateTime now) {
        tx.deleteFrom(CATALOG_MIRROR_KEYS).where(CATALOG_MIRROR_KEYS.INSTANCE_ID.eq(instanceId)
                .and(CATALOG_MIRROR_KEYS.CATALOG_ID.eq(catalogId))).execute();
        if (tx.fetchExists(DOCUMENTS, DOCUMENTS.CATALOG_ID.eq(catalogId))) {
            tx.update(CATALOG_MIRROR).set(CATALOG_MIRROR.DROPPED_AT, now)
                    .where(CATALOG_MIRROR.INSTANCE_ID.eq(instanceId)).and(CATALOG_MIRROR.CATALOG_ID.eq(catalogId))
                    .and(CATALOG_MIRROR.DROPPED_AT.isNull()).execute();
        } else {
            tx.deleteFrom(CATALOG_MIRROR).where(CATALOG_MIRROR.INSTANCE_ID.eq(instanceId)
                    .and(CATALOG_MIRROR.CATALOG_ID.eq(catalogId))).execute();
        }
    }

    // PLG-api-mirror: keep the old mirror until a run begun after Reset has read every page.
    private List<String> finishRebuild(DSLContext tx, Context context, OffsetDateTime now) {
        OffsetDateTime resetAt = tx.select(PLUGIN_INSTANCES.REBUILD_AFTER).from(PLUGIN_INSTANCES)
                .where(PLUGIN_INSTANCES.ID.eq(context.instanceId())).forUpdate()
                .fetchOne(PLUGIN_INSTANCES.REBUILD_AFTER);
        OffsetDateTime startedAt = tx.select(RUNS.STARTED_AT).from(RUNS)
                .where(RUNS.ID.eq(context.runId())).fetchOne(RUNS.STARTED_AT);
        if (resetAt == null || !startedAt.isAfter(resetAt)) {
            return List.of();
        }
        List<String> stale = tx.select(CATALOG_MIRROR.CATALOG_ID).from(CATALOG_MIRROR)
                .where(CATALOG_MIRROR.INSTANCE_ID.eq(context.instanceId()))
                .and(CATALOG_MIRROR.FETCHED_AT.lt(startedAt)).and(CATALOG_MIRROR.DROPPED_AT.isNull())
                .fetch(CATALOG_MIRROR.CATALOG_ID);
        stale.forEach(catalogId -> dropFromMirror(tx, context.instanceId(), catalogId, now));
        tx.update(PLUGIN_INSTANCES).setNull(PLUGIN_INSTANCES.REBUILD_AFTER)
                .where(PLUGIN_INSTANCES.ID.eq(context.instanceId())).execute();
        return stale;
    }

    private String recheckOperation(String runId) {
        return "recheck:" + runId;
    }

    private Set<Integer> markerPositions(String marker) {
        Set<Integer> positions = new HashSet<>();
        if (marker != null && !marker.isEmpty()) {
            for (String value : marker.substring(marker.indexOf('|') + 1).split(",")) {
                positions.add(Integer.parseInt(value));
            }
        }
        return positions;
    }

    private String markerOf(boolean more, List<Integer> positions) {
        return more + "|" + positions.stream().sorted().map(String::valueOf)
                .collect(java.util.stream.Collectors.joining(","));
    }

    private boolean markerMore(DSLContext tx, String instanceId, String operation) {
        String marker = tx.select(PLUGIN_CURSORS.CURSOR).from(PLUGIN_CURSORS)
                .where(PLUGIN_CURSORS.INSTANCE_ID.eq(instanceId)
                        .and(PLUGIN_CURSORS.OPERATION.eq(operation)))
                .fetchOne(PLUGIN_CURSORS.CURSOR);
        return marker != null && marker.startsWith("true|");
    }

    private void saveCursor(DSLContext tx, String instanceId, String operation, String cursor) {
        tx.insertInto(PLUGIN_CURSORS).set(PLUGIN_CURSORS.INSTANCE_ID, instanceId)
                .set(PLUGIN_CURSORS.OPERATION, operation).set(PLUGIN_CURSORS.CURSOR, cursor)
                .onConflict(PLUGIN_CURSORS.INSTANCE_ID, PLUGIN_CURSORS.OPERATION)
                .doUpdate().set(PLUGIN_CURSORS.CURSOR, cursor).execute();
    }

    private Map<String, List<String>> readReplacementUnits(String instanceId,
            List<CatalogReplacement> replacements) {
        Map<String, List<String>> units = new LinkedHashMap<>();
        for (CatalogReplacement replacement : replacements) {
            PluginOutcome<ReadAnswer> read = calls.call(instanceId, CatalogAdapter.class, "read",
                    (plugin, pluginContext) -> plugin.read(pluginContext,
                            new ReadInput(replacement.newCatalogId())));
            if (read instanceof PluginOutcome.Answered<ReadAnswer> record) {
                units.put(replacement.oldCatalogId(), record.answer().units());
            } else {
                units.put(replacement.oldCatalogId(), null);
            }
        }
        return units;
    }

    private record ChangesPage(ChangesAnswer answer, Map<String, List<String>> units) {}
    private record SyncPage(SyncAnswer answer, Map<String, List<String>> units) {}
    private record MirrorRow(String catalogId, String source, String sourceFormat) {}
    private record Reparsed(SyncAnswer.Keep keep) {}
    private record ReparsePage(List<Reparsed> records, int processed, int total, int skipped, String after) {}
    private record HeldPage(List<String> gone, List<String> restored, String cursor, List<String> decisions, boolean done) {}
    private record HeldCursor(String after, List<String> decisions) {}
}
