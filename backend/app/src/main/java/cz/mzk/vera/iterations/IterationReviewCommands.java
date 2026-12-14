package cz.mzk.vera.iterations;

import static cz.mzk.vera.db.tables.Tables.CATEGORIES;
import static cz.mzk.vera.db.tables.Tables.CATALOG_MIRROR;
import static cz.mzk.vera.db.tables.Tables.DOCUMENT_PAGE_SOURCES;
import static cz.mzk.vera.db.tables.Tables.DOCUMENT_PROPERTY_SOURCES;
import static cz.mzk.vera.db.tables.Tables.DOCUMENTS;
import static cz.mzk.vera.db.tables.Tables.DIGITIZATION_LISTS;
import static cz.mzk.vera.db.tables.Tables.ITERATIONS;
import static cz.mzk.vera.db.tables.Tables.ITERATION_DEFECTS;
import static cz.mzk.vera.db.tables.Tables.PLUGIN_INSTANCES;
import static cz.mzk.vera.db.tables.Tables.REQUESTS;
import static cz.mzk.vera.domain.iterations.Iterations.isCancellable;
import static cz.mzk.vera.domain.iterations.Iterations.isOverrulable;
import static cz.mzk.vera.domain.iterations.Iterations.isResumable;
import static cz.mzk.vera.domain.iterations.Iterations.progressAfterGates;
import static cz.mzk.vera.domain.validations.Validations.isFoundAfterScan;

import cz.mzk.vera.access.ActResult;
import cz.mzk.vera.db.tables.tables.records.DocumentPropertySourcesRecord;
import cz.mzk.vera.db.tables.tables.records.DocumentsRecord;
import cz.mzk.vera.db.tables.tables.records.IterationsRecord;
import cz.mzk.vera.documents.DocumentStates;
import cz.mzk.vera.documents.CatalogMirrorWriter;
import cz.mzk.vera.documents.PluginAnswerWrites;
import cz.mzk.vera.domain.entities.Defect;
import cz.mzk.vera.domain.entities.Document;
import cz.mzk.vera.domain.entities.Iteration;
import cz.mzk.vera.domain.entities.PageSource;
import cz.mzk.vera.domain.entities.Progress;
import cz.mzk.vera.domain.entities.RestrictionOverride;
import cz.mzk.vera.domain.events.EventCode;
import cz.mzk.vera.domain.iterations.Iterations;
import cz.mzk.vera.domain.validations.Validations;
import cz.mzk.vera.documents.CatalogReadingWrites;
import cz.mzk.vera.events.Correlation;
import cz.mzk.vera.events.EventInput;
import cz.mzk.vera.events.EventRecorder;
import cz.mzk.vera.plugin.catalog.CatalogAdapter;
import cz.mzk.vera.plugin.catalog.ReadAnswer;
import cz.mzk.vera.plugin.catalog.ReadInput;
import cz.mzk.vera.plugin.propertysource.PropertySource;
import cz.mzk.vera.plugin.propertysource.ValuesAnswer;
import cz.mzk.vera.plugin.propertysource.ValuesInput;
import cz.mzk.vera.pluginhost.PluginCalls;
import cz.mzk.vera.pluginhost.PluginInstances;
import cz.mzk.vera.pluginhost.PluginOutcome;
import cz.mzk.vera.session.Caller;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.jooq.DSLContext;
import org.jooq.JSONB;
import org.jooq.Result;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

// ACT-cancel; ACT-resume; ACT-overrule; ACT-page-count; ACT-recheck; ACT-relink: one act, one transaction.
@Component
public class IterationReviewCommands {
    private final DSLContext dsl;
    private final IterationAccess access;
    private final DocumentStates states;
    private final IterationChecks checks;
    private final EventRecorder events;
    private final Clock clock;
    private final JsonMapper json;
    private final PluginCalls pluginCalls;
    private final PluginInstances pluginInstances;
    private final TransactionTemplate outsideTransaction;
    private final PluginAnswerWrites answerWrites;
    private final CatalogMirrorWriter mirrorWriter;
    private final CatalogReadingWrites catalogReadingWrites;

    public IterationReviewCommands(DSLContext dsl, IterationAccess access,
            DocumentStates states, IterationChecks checks,
            EventRecorder events, Clock clock, JsonMapper json, PluginCalls pluginCalls,
            PluginInstances pluginInstances, PlatformTransactionManager transactions,
            PluginAnswerWrites answerWrites, CatalogMirrorWriter mirrorWriter,
            CatalogReadingWrites catalogReadingWrites) {
        this.dsl = dsl;
        this.access = access;
        this.states = states;
        this.checks = checks;
        this.events = events;
        this.clock = clock;
        this.json = json;
        this.pluginCalls = pluginCalls;
        this.pluginInstances = pluginInstances;
        this.answerWrites = answerWrites;
        this.mirrorWriter = mirrorWriter;
        this.catalogReadingWrites = catalogReadingWrites;
        this.outsideTransaction = new TransactionTemplate(transactions);
        this.outsideTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_NOT_SUPPORTED);
    }

    // ACT-relink; DOC-relink: preserve the document and its linked history while changing catalog identity.
    @Transactional
    public ActResult relink(Caller caller, String documentId, String catalogId) {
        DocumentsRecord document = dsl.selectFrom(DOCUMENTS).where(DOCUMENTS.ID.eq(documentId)).fetchOne();
        if (document == null) {
            return ActResult.refused(404, "No such document", "not_found");
        }
        IterationsRecord latest = dsl.selectFrom(ITERATIONS).where(ITERATIONS.DOCUMENT_ID.eq(documentId))
                .orderBy(ITERATIONS.ATTEMPT.desc()).limit(1).fetchOne();
        if (latest == null) {
            if (!access.mayActAnywhere(caller, IterationCodes.RECHECK)) {
                return ActResult.refused(403, "This is outside what you may change",
                        IterationCodes.OUTSIDE_CUSTODY);
            }
        } else {
            IterationAccess.Result found = access.actionableIteration(caller, latest.getId(),
                    IterationCodes.RECHECK);
            if (found.refusal() != null) {
                return found.refusal();
            }
        }
        if (catalogId.equals(document.getCatalogId())) {
            return ActResult.refused(422, "Choose a different catalog record", "document.same_catalog_record");
        }
        String other = dsl.select(DOCUMENTS.ID).from(DOCUMENTS)
                .where(DOCUMENTS.CATALOG_ID.eq(catalogId))
                .and(DOCUMENTS.UNIT_VALUE.eq(document.getUnitValue()))
                .and(DOCUMENTS.ID.ne(documentId)).limit(1).fetchOne(DOCUMENTS.ID);
        if (other != null) {
            return ActResult.refused(409, "Another document already holds this catalog record",
                    "document.catalog_record_held");
        }
        ReadAnswer readAnswer = null;
        for (PluginInstances.Instance adapter : pluginInstances.enabled(dsl, "CatalogAdapter")) {
            PluginOutcome<ReadAnswer> outcome = outsideTransaction.execute(status -> pluginCalls.call(
                    adapter.id(), CatalogAdapter.class, "read",
                    (plugin, context) -> plugin.read(context, new ReadInput(catalogId))));
            if (outcome instanceof PluginOutcome.Answered<ReadAnswer> answer
                    && (document.getUnitValue() == null || (answer.answer().units() != null
                        && answer.answer().units().contains(document.getUnitValue())))) {
                readAnswer = answer.answer();
                break;
            }
        }
        if (readAnswer == null) {
            return ActResult.refused(422, "The catalog does not read this record", "document.catalog_unread");
        }
        dsl.update(DOCUMENTS).set(DOCUMENTS.CATALOG_ID, catalogId)
                .set(DOCUMENTS.CATALOG_STATE, (JSONB) null)
                .where(DOCUMENTS.ID.eq(documentId)).execute();
        Map<String, Object> data = Map.of("catalogId", Map.of("from", document.getCatalogId(), "to", catalogId));
        events.record(new EventInput(EventCode.DOCUMENT_RELINKED, "document", documentId, null,
                new EventInput.User(caller.userId()), Correlation.newId(), clock.instant(),
                json.valueToTree(data), null));
        if (latest == null) {
            refreshCatalogReading(documentId);
            catalogChanges(document, caller);
            states.recompute(dsl, documentId);
            return ActResult.ok(null);
        }
        return recheck(caller, latest.getId());
    }

    // DOC-relink; PLG-api-record-change: a run either moves the identity or leaves a state for staff.
    @Transactional
    public void catalogReplacement(String documentId, String catalogId, List<String> units, String runId,
            String instanceId) {
        DocumentsRecord document = dsl.selectFrom(DOCUMENTS).where(DOCUMENTS.ID.eq(documentId)).fetchOne();
        if (document == null) {
            return;
        }
        String other = dsl.select(DOCUMENTS.ID).from(DOCUMENTS)
                .where(DOCUMENTS.CATALOG_ID.eq(catalogId))
                .and(DOCUMENTS.UNIT_VALUE.eq(document.getUnitValue()))
                .and(DOCUMENTS.ID.ne(documentId)).limit(1).fetchOne(DOCUMENTS.ID);
        boolean unitMissing = document.getUnitValue() != null
                && (units == null || !units.contains(document.getUnitValue()));
        if (other != null || unitMissing) {
            Map<String, Object> state = new LinkedHashMap<>();
            state.put("kind", "replaced");
            state.put("catalogId", catalogId);
            state.put("documentId", other);
            dsl.update(DOCUMENTS).set(DOCUMENTS.CATALOG_STATE, JSONB.valueOf(json.writeValueAsString(state)))
                    .where(DOCUMENTS.ID.eq(documentId)).execute();
            catalogDefect(documentId, instanceId, "replaced");
            return;
        }
        dsl.update(DOCUMENTS).set(DOCUMENTS.CATALOG_ID, catalogId)
                .set(DOCUMENTS.CATALOG_STATE, (JSONB) null)
                .where(DOCUMENTS.ID.eq(documentId)).execute();
        clearCatalogDefect(documentId);
        Map<String, Object> data = Map.of("catalogId", Map.of("from", document.getCatalogId(), "to", catalogId));
        events.recordRun(new EventInput(EventCode.DOCUMENT_RELINKED, "document", documentId, null,
                new EventInput.System(), Correlation.newId(), clock.instant(), json.valueToTree(data), null), runId);
    }

    // DOC-relink; PLG-api-record-change: a dropped catalog record remains on its document for staff to resolve.
    @Transactional
    public void catalogGone(String documentId, String instanceId) {
        dsl.update(DOCUMENTS).set(DOCUMENTS.CATALOG_STATE, JSONB.valueOf("{\"kind\":\"gone\"}"))
                .where(DOCUMENTS.ID.eq(documentId)).execute();
        catalogDefect(documentId, instanceId, "gone");
    }

    @Transactional
    public void catalogRestored(String documentId) {
        dsl.update(DOCUMENTS).set(DOCUMENTS.CATALOG_STATE, (JSONB) null)
                .where(DOCUMENTS.ID.eq(documentId)).execute();
        clearCatalogDefect(documentId);
    }

    private void catalogDefect(String documentId, String instanceId, String kind) {
        String iteration = dsl.select(ITERATIONS.ID).from(ITERATIONS).where(ITERATIONS.DOCUMENT_ID.eq(documentId))
                .and(ITERATIONS.PROGRESS.ne("Cancelled")).orderBy(ITERATIONS.ATTEMPT.desc()).limit(1)
                .fetchOne(ITERATIONS.ID);
        if (iteration == null) return;
        String subject = dsl.select(DOCUMENTS.CATALOG_ID).from(DOCUMENTS)
                .where(DOCUMENTS.ID.eq(documentId)).fetchOne(DOCUMENTS.CATALOG_ID);
        if (subject == null) return;
        String rule = "catalog-record-" + kind;
        String otherRule = kind.equals("gone") ? "catalog-record-replaced" : "catalog-record-gone";
        dsl.deleteFrom(ITERATION_DEFECTS).where(ITERATION_DEFECTS.ITERATION_ID.eq(iteration)
                .and(ITERATION_DEFECTS.RULE_CODE.eq(otherRule))).execute();
        String key = instanceId + ":" + rule + ":" + subject;
        if (dsl.fetchExists(ITERATION_DEFECTS, ITERATION_DEFECTS.ITERATION_ID.eq(iteration)
                .and(ITERATION_DEFECTS.KEY.eq(key)))) {
            states.recompute(dsl, documentId);
            return;
        }
        int position = dsl.selectCount().from(ITERATION_DEFECTS)
                .where(ITERATION_DEFECTS.ITERATION_ID.eq(iteration)).fetchOne(0, int.class);
        String cs = kind.equals("gone") ? "Záznam zmizel z katalogu" : "Záznam byl v katalogu nahrazen";
        String en = kind.equals("gone") ? "The catalog record is gone" : "The catalog record was replaced";
        dsl.insertInto(ITERATION_DEFECTS).set(ITERATION_DEFECTS.ITERATION_ID, iteration)
                .set(ITERATION_DEFECTS.POSITION, position).set(ITERATION_DEFECTS.KEY, key)
                .set(ITERATION_DEFECTS.INSTANCE_ID, instanceId).set(ITERATION_DEFECTS.RULE_CODE, rule)
                .set(ITERATION_DEFECTS.SUBJECT, subject)
                .set(ITERATION_DEFECTS.PUBLIC_TEXT, JSONB.valueOf(json.writeValueAsString(Map.of("cs", cs, "en", en))))
                .set(ITERATION_DEFECTS.INTERNAL_TEXT, JSONB.valueOf(json.writeValueAsString(Map.of("cs", cs, "en", en))))
                .set(ITERATION_DEFECTS.FIRST_SEEN_AT, now()).execute();
        states.recompute(dsl, documentId);
    }

    private void clearCatalogDefect(String documentId) {
        dsl.deleteFrom(ITERATION_DEFECTS).where(ITERATION_DEFECTS.ITERATION_ID.in(
                dsl.select(ITERATIONS.ID).from(ITERATIONS).where(ITERATIONS.DOCUMENT_ID.eq(documentId)))
                .and(ITERATION_DEFECTS.RULE_CODE.in("catalog-record-gone", "catalog-record-replaced"))).execute();
        states.recompute(dsl, documentId);
    }

    public List<CatalogIterationCheck> callCatalogChanged(String documentId) {
        List<String> ids = dsl.select(ITERATIONS.ID).from(ITERATIONS)
                .where(ITERATIONS.DOCUMENT_ID.eq(documentId))
                .and(ITERATIONS.PROGRESS.ne("Cancelled"))
                .orderBy(ITERATIONS.ATTEMPT.desc()).fetch(ITERATIONS.ID);
        List<CatalogIterationCheck> results = new ArrayList<>();
        for (String id : ids) {
            results.add(new CatalogIterationCheck(id, readCatalog(documentId)));
        }
        return results;
    }

    public void applyCatalogChanged(String documentId, List<CatalogIterationCheck> results) {
        for (CatalogIterationCheck item : results) {
            DocumentIteration current = load(documentId, item.iterationId());
            DocumentsRecord before = dsl.selectFrom(DOCUMENTS).where(DOCUMENTS.ID.eq(documentId)).fetchOne();
            refreshPropertySources(current);
            applyCatalogReading(documentId, item.reading());
            IterationChecks.CheckResult result = checks.run(current.iteration(), current.document(),
                    IterationChecks.Run.RECHECK);
            int gone = goneCount(current.iteration().defects(), result.defects());
            applyRecheck(null, current, result, EventCode.ITERATION_RECHECKED,
                    Map.of("by", "catalog_change", "found", result.defects().size(), "gone", gone,
                            "changed", catalogChanges(before, null)),
                    null);
            states.recompute(dsl, documentId);
        }
    }

    // enterPageCount and fixableIteration: ACT-page-count refuses after a scan.
    @Transactional
    public ActResult pageCount(Caller caller, String id, PageCount body) {
        IterationAccess.Result found = access.actionableIteration(caller, id, IterationCodes.RECHECK);
        if (found.refusal() != null) {
            return found.refusal();
        }
        String documentId = found.value().iteration().getDocumentId();
        DocumentIteration current = load(documentId, id);
        if (isFoundAfterScan(current.iteration())) {
            return ActResult.refused(409, "It is scanned; the scan counts its pages", IterationCodes.SCANNED);
        }
        List<PageSource> prior = current.document().pageSources();
        Integer previous = prior.stream().sorted((a, b) -> Integer.compare(b.tier(), a.tier()))
                .map(PageSource::value).findFirst().orElse(null);
        int position = dsl.selectCount().from(DOCUMENT_PAGE_SOURCES)
                .where(DOCUMENT_PAGE_SOURCES.DOCUMENT_ID.eq(documentId)).fetchOne(0, int.class);
        dsl.deleteFrom(DOCUMENT_PAGE_SOURCES).where(DOCUMENT_PAGE_SOURCES.DOCUMENT_ID.eq(documentId)
                .and(DOCUMENT_PAGE_SOURCES.SOURCE.eq("manual"))).execute();
        dsl.insertInto(DOCUMENT_PAGE_SOURCES)
                .set(DOCUMENT_PAGE_SOURCES.DOCUMENT_ID, documentId)
                .set(DOCUMENT_PAGE_SOURCES.POSITION, position)
                .set(DOCUMENT_PAGE_SOURCES.SOURCE, "manual")
                .set(DOCUMENT_PAGE_SOURCES.TIER, 100)
                .set(DOCUMENT_PAGE_SOURCES.VALUE, body.pages())
                .set(DOCUMENT_PAGE_SOURCES.OBSERVED_AT, now())
                .set(DOCUMENT_PAGE_SOURCES.SET_BY, caller.userId())
                .execute();
        IterationChecks.CheckResult result = checks.run(current.iteration(), current.document(),
                IterationChecks.Run.PAGE_COUNT);
        Map<String, Object> eventData = new LinkedHashMap<>();
        eventData.put("pages", body.pages());
        eventData.put("previous", previous);
        RecheckAnswer answer = applyRecheck(caller, current, result, EventCode.ITERATION_PAGE_COUNT_ENTERED,
                eventData, null);
        states.recompute(dsl, documentId);
        return ActResult.ok(answer.body());
    }

    // recheckIteration: refresh the stored catalog reading and record the check answer.
    @Transactional
    public ActResult recheck(Caller caller, String id) {
        IterationAccess.Result found = access.actionableIteration(caller, id, IterationCodes.RECHECK);
        if (found.refusal() != null) {
            return found.refusal();
        }
        RecheckAnswer answer = performRecheck(caller, found.value().iteration().getDocumentId(), id, false);
        return ActResult.ok(answer.body());
    }

    @Transactional
    public void recheckFromRun(String id) {
        IterationsRecord iteration = dsl.selectFrom(ITERATIONS).where(ITERATIONS.ID.eq(id)).fetchOne();
        if (iteration == null) throw new IllegalStateException("The iteration no longer exists");
        performRecheck(null, iteration.getDocumentId(), id, true);
    }

    private RecheckAnswer performRecheck(Caller caller, String documentId, String id, boolean preferMirror) {
        DocumentIteration current = load(documentId, id);
        DocumentsRecord before = dsl.selectFrom(DOCUMENTS).where(DOCUMENTS.ID.eq(documentId)).fetchOne();
        refreshPropertySources(current);
        // After the property sources, so their held values do not overwrite the fresh catalog reading.
        refreshCatalogReading(documentId, preferMirror);
        IterationChecks.CheckResult result = checks.run(current.iteration(), current.document(),
                IterationChecks.Run.RECHECK);
        int gone = goneCount(current.iteration().defects(), result.defects());
        RecheckAnswer answer = applyRecheck(caller, current, result, EventCode.ITERATION_RECHECKED,
                Map.of("by", caller == null ? "run" : "act", "found", result.defects().size(), "gone", gone,
                            "changed", catalogChanges(before, caller)),
                null);
        states.recompute(dsl, documentId);
        return answer;
    }

    @Transactional
    public void catalogChanged(String documentId) {
        List<String> ids = dsl.select(ITERATIONS.ID).from(ITERATIONS)
                .where(ITERATIONS.DOCUMENT_ID.eq(documentId))
                .and(ITERATIONS.PROGRESS.ne("Cancelled"))
                .orderBy(ITERATIONS.ATTEMPT.desc()).fetch(ITERATIONS.ID);
        for (String id : ids) {
            DocumentIteration current = load(documentId, id);
            DocumentsRecord before = dsl.selectFrom(DOCUMENTS).where(DOCUMENTS.ID.eq(documentId)).fetchOne();
            refreshPropertySources(current);
            refreshCatalogReading(documentId);
            IterationChecks.CheckResult result = checks.run(current.iteration(), current.document(),
                    IterationChecks.Run.RECHECK);
            int gone = goneCount(current.iteration().defects(), result.defects());
            applyRecheck(null, current, result, EventCode.ITERATION_RECHECKED,
                    Map.of("by", "catalog_change", "found", result.defects().size(), "gone", gone,
                            "changed", catalogChanges(before, null)),
                    null);
            states.recompute(dsl, documentId);
        }
    }

    // cancelIteration: hold progress and remove any list placement.
    @Transactional
    public ActResult cancel(Caller caller, String id, Cancellation body) {
        IterationAccess.Result found = access.actionableIteration(caller, id, IterationCodes.CANCEL);
        if (found.refusal() != null) {
            return found.refusal();
        }
        String documentId = found.value().iteration().getDocumentId();
        IterationsRecordRow row = row(id);
        Iteration iteration = states.recordOf(dsl, documentId).iterations().stream()
                .filter(value -> value.id().equals(id)).findFirst().orElseThrow();
        if (!isCancellable(iteration)) {
            return ActResult.refused(409, "It is already held, or already scanned",
                    IterationCodes.ALREADY_HELD);
        }
        OffsetDateTime at = now();
        String listId = row.listId();
        String listName = listId == null ? null : dsl.select(DIGITIZATION_LISTS.NAME)
                .from(DIGITIZATION_LISTS).where(DIGITIZATION_LISTS.ID.eq(listId)).fetchOne(0, String.class);
        String progress = row.progress();
        if (listId != null) {
            Iteration released = withProgress(iteration, "Ready");
            progress = progressAfterGates(released).name();
        }
        var cancelUpdate = dsl.update(ITERATIONS)
                .set(ITERATIONS.LIST_ID, (String) null)
                .set(ITERATIONS.PROGRESS, progress)
                .set(ITERATIONS.CANCELLATION_CAUSE, "Decided");
        cancelUpdate
                .set(ITERATIONS.CANCELLATION_ACTOR_ID, caller.userId())
                .set(ITERATIONS.CANCELLATION_AT, at)
                .set(ITERATIONS.CANCELLATION_PUBLIC_TEXT, body.publicText())
                .set(ITERATIONS.CANCELLATION_INTERNAL_TEXT, body.internalText())
                .where(ITERATIONS.ID.eq(id)).execute();
        int askerCount = dsl.select(REQUESTS.REQUESTER_ID).from(REQUESTS)
                .where(REQUESTS.ITERATION_ID.eq(id).or(REQUESTS.TRACKS_ITERATION_ID.eq(id)))
                .fetch(REQUESTS.REQUESTER_ID).stream().distinct().toList().size();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("list", listId == null ? null : Map.of("id", listId, "name", listName));
        record(EventCode.ITERATION_CANCELLED, id, caller, at, data, body.publicText(), body.internalText());
        states.recompute(dsl, documentId);
        return ActResult.ok(Map.of("progress", progress, "askerCount", askerCount));
    }

    // resumeIteration: lift the hold and return the item to the pool.
    @Transactional
    public ActResult resume(Caller caller, String id) {
        IterationAccess.Result found = access.actionableIteration(caller, id, IterationCodes.RESUME);
        if (found.refusal() != null) {
            return found.refusal();
        }
        String documentId = found.value().iteration().getDocumentId();
        IterationsRecordRow row = row(id);
        Iteration iteration = states.recordOf(dsl, documentId).iterations().stream()
                .filter(value -> value.id().equals(id)).findFirst().orElseThrow();
        if (!isResumable(iteration)) {
            return ActResult.refused(409, "It is not held, or it has been scanned", IterationCodes.NOT_HELD);
        }
        Iteration released = new Iteration(iteration.id(), iteration.documentId(), iteration.attempt(),
                iteration.requestId(), iteration.categoryId(), iteration.projectId(),
                cz.mzk.vera.domain.entities.Progress.valueOf(
                        row.listId() == null ? iteration.progress().name() : "Ready"),
                iteration.restriction(), iteration.restrictionOverride(), null, iteration.defects(),
                iteration.verdicts(), iteration.links());
        String progress = progressAfterGates(released).name();
        var resumeUpdate = dsl.update(ITERATIONS)
                .set(ITERATIONS.LIST_ID, (String) null)
                .set(ITERATIONS.CANCELLATION_CAUSE, (String) null)
                .set(ITERATIONS.CANCELLATION_ACTOR_ID, (String) null)
                .set(ITERATIONS.CANCELLATION_AT, (OffsetDateTime) null)
                .set(ITERATIONS.CANCELLATION_PUBLIC_TEXT, (String) null)
                .set(ITERATIONS.CANCELLATION_INTERNAL_TEXT, (String) null)
                .set(ITERATIONS.PROGRESS, progress);
        resumeUpdate.where(ITERATIONS.ID.eq(id)).execute();
        String internal = row.listId() == null ? null : "Taken off " + row.listId() + ".";
        internal = combine(internal, progressNote(iteration.progress().name(), progress));
        record(EventCode.ITERATION_RESUMED, id, caller, now(), Map.of(), null, internal);
        states.recompute(dsl, documentId);
        return ActResult.ok(Map.of("progress", progress));
    }

    // overruleRestriction: preserve the restriction finding and lift its gate.
    @Transactional
    public ActResult overrule(Caller caller, String id, Overrule body) {
        IterationAccess.Result found = access.actionableIteration(caller, id, IterationCodes.OVERRULE);
        if (found.refusal() != null) {
            return found.refusal();
        }
        String documentId = found.value().iteration().getDocumentId();
        IterationsRecordRow row = row(id);
        Iteration iteration = states.recordOf(dsl, documentId).iterations().stream()
                .filter(value -> value.id().equals(id)).findFirst().orElseThrow();
        if (!isOverrulable(iteration)) {
            return ActResult.refused(409, "No restriction stands on it", IterationCodes.NO_RESTRICTION);
        }
        String progress = isFoundAfterScan(iteration) ? iteration.progress().name()
                : progressAfterGates(withoutRestriction(iteration)).name();
        OffsetDateTime at = now();
        dsl.update(ITERATIONS).set(ITERATIONS.OVERRIDE_ACTOR_ID, caller.userId())
                .set(ITERATIONS.OVERRIDE_AT, at).set(ITERATIONS.OVERRIDE_NOTE, body.note())
                .set(ITERATIONS.PROGRESS, progress).where(ITERATIONS.ID.eq(id)).execute();
        String rule = row.restrictionRule() == null ? "unknown" : row.restrictionRule();
        String internal = combine(rule + " no longer stops it.", body.note());
        internal = combine(internal, progressNote(iteration.progress().name(), progress));
        record(EventCode.ITERATION_RESTRICTION_OVERRULED, id, caller, at,
                Map.of("rule", Map.of("id", rule, "name", rule.equals("unknown") ? "Unknown rule" : rule)),
                null, internal);
        states.recompute(dsl, documentId);
        return ActResult.ok(Map.of("progress", progress));
    }

    private RecheckAnswer applyRecheck(Caller caller, DocumentIteration current,
            IterationChecks.CheckResult result, EventCode code, Map<String, Object> data, String reason) {
        Iteration iteration = current.iteration();
        String catalogKind = dsl.select(DOCUMENTS.CATALOG_STATE).from(DOCUMENTS)
                .where(DOCUMENTS.ID.eq(iteration.documentId())).fetchOne(DOCUMENTS.CATALOG_STATE) == null ? null
                : json.readTree(dsl.select(DOCUMENTS.CATALOG_STATE).from(DOCUMENTS)
                        .where(DOCUMENTS.ID.eq(iteration.documentId())).fetchOne(DOCUMENTS.CATALOG_STATE).data())
                        .path("kind").asString();
        List<Defect> catalogDefects = catalogKind == null ? List.of()
                : dsl.selectFrom(ITERATION_DEFECTS).where(ITERATION_DEFECTS.ITERATION_ID.eq(iteration.id()))
                        .and(ITERATION_DEFECTS.RULE_CODE.eq("catalog-record-" + catalogKind))
                        .fetch(row -> new Defect(row.getKey(), row.getInstanceId(), row.getRuleCode(),
                                row.getSubject(), row.getFirstSeenAt().toString()));
        List<Defect> currentDefects = new ArrayList<>(result.defects());
        for (Defect defect : catalogDefects) {
            if (currentDefects.stream().noneMatch(value -> value.key().equals(defect.key()))) currentDefects.add(defect);
        }
        List<Defect> cleared = iteration.defects().stream()
                .filter(defect -> result.goneSubjects().contains(defect.subject())).toList();
        List<String> remainingKeys = currentDefects.stream().map(Defect::key).toList();
        if (remainingKeys.isEmpty()) {
            dsl.deleteFrom(ITERATION_DEFECTS)
                    .where(ITERATION_DEFECTS.ITERATION_ID.eq(iteration.id())).execute();
        } else {
            dsl.deleteFrom(ITERATION_DEFECTS).where(ITERATION_DEFECTS.ITERATION_ID.eq(iteration.id())
                    .and(ITERATION_DEFECTS.KEY.notIn(remainingKeys))).execute();
        }
        String progress = isFoundAfterScan(iteration) ? iteration.progress().name()
                : progressAfterGates(withDefects(iteration, currentDefects)).name();
        dsl.update(ITERATIONS).set(ITERATIONS.PROGRESS, progress)
                .where(ITERATIONS.ID.eq(iteration.id())).execute();
        String internal = reason;
        if (!cleared.isEmpty()) {
            List<String> names = new ArrayList<>();
            for (Defect defect : cleared) {
                String instanceName = dsl.select(PLUGIN_INSTANCES.NAME).from(PLUGIN_INSTANCES)
                        .where(PLUGIN_INSTANCES.ID.eq(defect.instanceId())).fetchOne(0, String.class);
                String displayName = instanceName == null ? defect.instanceId() : instanceName;
                names.add(displayName + " " + defect.ruleCode());
            }
            internal = combine(internal, "The checks no longer find " + String.join(", ", names) + ".");
        }
        internal = combine(internal, progressNote(iteration.progress().name(), progress));
        record(code, iteration.id(), caller, now(), data, null, internal);
        List<String> keys = cleared.stream().map(Defect::key).toList();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("clearedKeys", keys);
        body.put("review", Validations.reviewStateOf(withDefects(iteration, currentDefects)));
        body.put("progress", progress);
        return new RecheckAnswer(body, data);
    }

    private DocumentIteration load(String documentId, String id) {
        var record = states.recordOf(dsl, documentId);
        Iteration iteration = record.iterations().stream().filter(value -> value.id().equals(id))
                .findFirst().orElseThrow();
        return new DocumentIteration(iteration, record.document());
    }

    // DOC-property-predefined: the stored reading identifies the adapter, never a fixed instance id.
    private CatalogReading readCatalog(String documentId) {
        return readCatalog(documentId, false);
    }

    private CatalogReading readCatalog(String documentId, boolean preferMirror) {
        DocumentsRecord document = dsl.selectFrom(DOCUMENTS).where(DOCUMENTS.ID.eq(documentId)).fetchOne();
        List<DocumentPropertySourcesRecord> sources = dsl.selectFrom(DOCUMENT_PROPERTY_SOURCES)
                .where(DOCUMENT_PROPERTY_SOURCES.DOCUMENT_ID.eq(documentId))
                .orderBy(DOCUMENT_PROPERTY_SOURCES.KEY_POSITION, DOCUMENT_PROPERTY_SOURCES.POSITION).fetch();
        DocumentPropertySourcesRecord catalogSource = sources.stream().filter(row -> {
            JsonNode source = json.readTree(row.getSource().data());
            String instanceId = source.path("instanceId").asString();
            return "plugin".equals(source.path("kind").asString())
                    && pluginInstances.enabled(dsl, "CatalogAdapter").stream()
                            .anyMatch(instance -> instance.id().equals(instanceId));
        }).findFirst().orElse(null);
        JsonNode source;
        int tier;
        String instanceId;
        if (catalogSource != null) {
            source = json.readTree(catalogSource.getSource().data());
            tier = catalogSource.getTier();
            instanceId = source.path("instanceId").asString();
        } else {
            PluginInstances.Instance instance = pluginInstances.enabled(dsl, "CatalogAdapter").stream()
                    .filter(adapter -> adapter.reads(document.getCatalogId())).findFirst().orElse(null);
            if (instance == null) return null;
            source = json.valueToTree(Map.of("kind", "plugin", "instanceId", instance.id(),
                    "instanceName", instance.name()));
            tier = 50;
            instanceId = instance.id();
        }
        String catalogId = document.getCatalogId();
        if (preferMirror) {
            // The extracted record only: the stored source is read by the re-read run alone.
            var mirror = dsl.select(CATALOG_MIRROR.RECORD, CATALOG_MIRROR.UNITS, CATALOG_MIRROR.TYPE,
                            CATALOG_MIRROR.FETCHED_AT).from(CATALOG_MIRROR)
                    .where(CATALOG_MIRROR.INSTANCE_ID.eq(instanceId))
                    .and(CATALOG_MIRROR.CATALOG_ID.eq(catalogId)).fetchOne();
            if (mirror != null) {
                JsonNode record = json.readTree(mirror.get(CATALOG_MIRROR.RECORD).data());
                // Older Aleph mirrors predate pageCount; never apply an incomplete reading.
                if (record.has("pageCount")) {
                    Map<String, Object> fields = json.convertValue(record,
                            json.getTypeFactory().constructMapType(Map.class, String.class, Object.class));
                    JsonNode rawUnits = mirror.get(CATALOG_MIRROR.UNITS) == null ? null
                            : json.readTree(mirror.get(CATALOG_MIRROR.UNITS).data());
                    List<String> units = rawUnits == null || rawUnits.isNull() ? null
                            : json.convertValue(rawUnits, json.getTypeFactory().constructCollectionType(List.class, String.class));
                    // The adapter's property maps travel in the record, so a mirror reading keeps them.
                    Map<String, Object> properties = record.path("properties").isObject()
                            ? json.convertValue(record.path("properties"), json.getTypeFactory()
                                    .constructMapType(Map.class, String.class, Object.class)) : Map.of();
                    Map<String, Map<String, Object>> propertiesByUnit = record.path("propertiesByUnit").isObject()
                            ? json.convertValue(record.path("propertiesByUnit"), new tools.jackson.core.type.TypeReference<Map<String, Map<String, Object>>>() {})
                            : Map.of();
                    ReadAnswer answer = new ReadAnswer(catalogId, fields, units, mirror.get(CATALOG_MIRROR.TYPE),
                            mirror.get(CATALOG_MIRROR.FETCHED_AT).toInstant(), properties, propertiesByUnit);
                    return new CatalogReading(source, tier, answer, false, instanceId);
                }
            }
        }
        PluginOutcome<ReadAnswer> outcome = outsideTransaction.execute(status -> pluginCalls.call(
                instanceId, CatalogAdapter.class, "read",
                (plugin, context) -> plugin.read(context, new ReadInput(catalogId))));
        if (outcome instanceof PluginOutcome.Answered<ReadAnswer> answer) {
            return new CatalogReading(source, tier, answer.answer(), false, instanceId);
        }
        if (outcome instanceof PluginOutcome.Refused<ReadAnswer> refused
                && "not_found".equals(refused.code())) {
            return new CatalogReading(source, tier, null, true, instanceId);
        }
        // PLG-api-outcome: a failed read keeps the held reading; the checks still run.
        return null;
    }

    private void refreshCatalogReading(String documentId) {
        refreshCatalogReading(documentId, false);
    }

    private void refreshCatalogReading(String documentId, boolean preferMirror) {
        applyCatalogReading(documentId, readCatalog(documentId, preferMirror));
    }

    private void applyCatalogReading(String documentId, CatalogReading reading) {
        if (reading == null) {
            return;
        }
        if (reading.notFound()) {
            catalogGone(documentId, reading.instanceId());
            return;
        }
        DocumentsRecord document = dsl.selectFrom(DOCUMENTS).where(DOCUMENTS.ID.eq(documentId)).fetchOne();
        if (document.getCatalogState() != null) {
            dsl.update(DOCUMENTS).set(DOCUMENTS.CATALOG_STATE, (JSONB) null)
                    .where(DOCUMENTS.ID.eq(documentId)).execute();
            clearCatalogDefect(documentId);
        }
        ReadAnswer answer = reading.answer();
        String instanceId = reading.source().path("instanceId").asString();
        mirrorWriter.refresh(dsl, instanceId, answer, now());
        catalogReadingWrites.write(dsl, documentId, document.getUnitValue(), reading.source(), reading.tier(),
                answer, now());
    }

    // PLG-api-record-change; PLG-triggers: each enabled source replaces only its own answer.
    private void refreshPropertySources(DocumentIteration current) {
        IterationsRecord row = dsl.selectFrom(ITERATIONS).where(ITERATIONS.ID.eq(current.iteration().id())).fetchOne();
        DocumentsRecord document = dsl.selectFrom(DOCUMENTS).where(DOCUMENTS.ID.eq(current.document().id())).fetchOne();
        ValuesInput input = answerWrites.propertyInput(document, row);
        for (PluginInstances.Instance instance : pluginInstances.enabled(dsl, "PropertySource", "OnRecordChange")) {
            if (!instance.reads(document.getCatalogId())) {
                continue;
            }
            PluginOutcome<ValuesAnswer> outcome = outsideTransaction.execute(status -> pluginCalls.call(
                    instance.id(), PropertySource.class, "values",
                    (plugin, context) -> plugin.values(context, input)));
            if (outcome instanceof PluginOutcome.Answered<ValuesAnswer> answer) {
                answerWrites.properties(dsl, document.getId(), row.getId(), instance.id(), instance.name(),
                        answer.answer());
            }
        }
    }

    // DOC-property-values: retain the earlier value in both the recheck and the property event.
    private List<Map<String, Object>> catalogChanges(DocumentsRecord before, Caller caller) {
        DocumentsRecord after = dsl.selectFrom(DOCUMENTS).where(DOCUMENTS.ID.eq(before.getId())).fetchOne();
        Map<String, Object> previous = new LinkedHashMap<>();
        previous.put("title", before.getTitle());
        previous.put("material_type", before.getType());
        previous.put("shelf_mark", before.getShelfMark());
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("title", after.getTitle());
        values.put("material_type", after.getType());
        values.put("shelf_mark", after.getShelfMark());
        List<Map<String, Object>> changed = new ArrayList<>();
        for (Map.Entry<String, Object> entry : values.entrySet()) {
            String key = entry.getKey();
            Object prior = previous.get(key);
            if (Objects.equals(prior, entry.getValue())) {
                continue;
            }
            Map<String, Object> change = new LinkedHashMap<>();
            change.put("key", key);
            change.put("previous", prior);
            change.put("value", entry.getValue());
            changed.add(change);
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("from", prior);
            value.put("to", entry.getValue());
            events.record(new EventInput(EventCode.of("document.property_changed"), "document", before.getId(),
                    null, caller == null ? new EventInput.System() : new EventInput.User(caller.userId()), Correlation.newId(), clock.instant(),
                    json.valueToTree(Map.of("key", key, "value", value)), null));
        }
        return changed;
    }

    private Iteration withProgress(Iteration value, String progress) {
        return new Iteration(value.id(), value.documentId(), value.attempt(), value.requestId(),
                value.categoryId(), value.projectId(), Progress.valueOf(progress), value.restriction(),
                value.restrictionOverride(),
                value.cancellation(), value.defects(), value.verdicts(), value.links());
    }

    // The defects a recheck no longer finds. Not the difference in counts: a recheck can find new
    // defects as well as lose old ones, and a negative count is refused by the event's schema.
    public static int goneCount(List<Defect> before, List<Defect> after) {
        Set<String> still = after.stream().map(Defect::key).collect(Collectors.toSet());
        return (int) before.stream().filter(defect -> !still.contains(defect.key())).count();
    }

    private Iteration withDefects(Iteration value, List<Defect> defects) {
        return new Iteration(value.id(), value.documentId(), value.attempt(), value.requestId(),
                value.categoryId(),
                value.projectId(), value.progress(), value.restriction(), value.restrictionOverride(),
                value.cancellation(), defects, value.verdicts(), value.links());
    }

    private Iteration withoutRestriction(Iteration value) {
        return new Iteration(value.id(), value.documentId(), value.attempt(), value.requestId(),
                value.categoryId(),
                value.projectId(), value.progress(), value.restriction(),
                new RestrictionOverride(""),
                value.cancellation(), value.defects(), value.verdicts(), value.links());
    }

    private IterationsRecordRow row(String id) {
        var value = dsl.selectFrom(ITERATIONS).where(ITERATIONS.ID.eq(id)).fetchOne();
        return new IterationsRecordRow(value.getProgress(), value.getListId(), value.getRestrictionRule());
    }

    private OffsetDateTime now() {
        return clock.instant().atOffset(ZoneOffset.UTC);
    }

    private String progressNote(String before, String after) {
        if (before.equals(after)) {
            return null;
        }
        if ("Ready".equals(after)) {
            return "Every gate passes: Ready.";
        }
        return "Back to " + after + ": a gate holds it.";
    }

    private String combine(String first, String second) {
        if (first == null || first.isBlank()) {
            return second;
        }
        if (second == null || second.isBlank()) {
            return first;
        }
        return first + " " + second;
    }

    private void record(EventCode code, String id, Caller caller, OffsetDateTime at,
            Map<String, Object> data, String publicReason, String internalReason) {
        events.record(new EventInput(code, "iteration", id, null,
                caller == null ? new EventInput.System() : new EventInput.User(caller.userId()),
                Correlation.newId(), at.toInstant(), json.valueToTree(data),
                new EventInput.Reason(publicReason, internalReason)));
    }

    public record CatalogReading(JsonNode source, int tier, ReadAnswer answer, boolean notFound, String instanceId) {}
    public record PageCount(int pages) {}
    public record Relink(String catalogId) {}
    public record CatalogIterationCheck(String iterationId, CatalogReading reading) {}
    public record Cancellation(String publicText, String internalText) {}
    public record Overrule(String note) {}
    private record DocumentIteration(Iteration iteration, Document document) {}
    private record IterationsRecordRow(String progress, String listId, String restrictionRule) {}
    private record RecheckAnswer(Map<String, Object> body, Map<String, Object> data) {}
}
