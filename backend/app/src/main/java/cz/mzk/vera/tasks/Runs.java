package cz.mzk.vera.tasks;

import static cz.mzk.vera.db.tables.Tables.RUNS;
import static cz.mzk.vera.db.tables.Tables.RUN_LOG;
import static cz.mzk.vera.db.tables.Tables.RUN_TARGETS;
import static cz.mzk.vera.db.tables.Tables.USERS;

import cz.mzk.vera.jobs.Jobs;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jooq.DSLContext;
import org.jooq.JSONB;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

// PLG-run-items; a cancelled row is observed by its worker before it handles another item.
@Component
public class Runs {
    private final DSLContext dsl;
    private final Jobs jobs;
    private final RunSets sets;
    private final Clock clock;
    private final JsonMapper json;

    public Runs(DSLContext dsl, Jobs jobs, RunSets sets, Clock clock, JsonMapper json) {
        this.dsl = dsl;
        this.jobs = jobs;
        this.sets = sets;
        this.clock = clock;
        this.json = json;
    }

    @Transactional
    public String start(String what, String instanceId, String coreName,
            Map<String, Object> trigger, String startedBy, String rerunOf) {
        if (trigger.get("from") != null) {
            trigger = new LinkedHashMap<>(trigger);
            trigger.put("from", RunSources.machine(trigger.get("from")));
        }
        List<RunSets.Target> targets = sets.forInstance(dsl, instanceId);
        return start(what, instanceId, coreName, trigger, startedBy, rerunOf, targets, List.of());
    }

    @Transactional
    public String startPlacing(String startedBy, Map<String, Object> from) {
        from = RunSources.machine(from);
        Map<String, Object> trigger = new LinkedHashMap<>();
        trigger.put("kind", "manual");
        trigger.put("from", from);
        List<RunSets.PlacementTarget> targets = sets.openProposals(dsl);
        return start(RunTitles.of("placing", Map.of(), json), null, "VERA", trigger, startedBy, null,
                List.of(), targets);
    }

    @Transactional
    public String startRecheck(String startedBy, Map<String, Object> from, List<RunSets.Target> targets) {
        from = RunSources.machine(from);
        Map<String, Object> trigger = new LinkedHashMap<>();
        trigger.put("kind", "manual");
        trigger.put("from", from);
        return start(RunTitles.of("recheck", Map.of(), json), null, "recheck", trigger,
                startedBy, null, targets, List.of());
    }

    private String start(String what, String instanceId, String coreName,
            Map<String, Object> trigger, String startedBy, String rerunOf,
            List<RunSets.Target> targets, List<RunSets.PlacementTarget> placementTargets) {
        String id = cz.mzk.vera.ids.Ids.next();
        long number = (Long) dsl.fetchValue("select nextval('run_numbers')");
        OffsetDateTime now = clock.instant().atOffset(ZoneOffset.UTC);
        dsl.insertInto(RUNS)
                .set(RUNS.ID, id)
                .set(RUNS.NUMBER, number)
                .set(RUNS.WHAT, what)
                .set(RUNS.INSTANCE_ID, instanceId)
                .set(RUNS.CORE_NAME, coreName)
                .set(RUNS.TRIGGER, JSONB.valueOf(json.writeValueAsString(trigger)))
                .set(RUNS.STARTED_BY, startedBy)
                .set(RUNS.STATE, "Running")
                .set(RUNS.STARTED_AT, now)
                .set(RUNS.ITEM_COUNT, targets.size() + placementTargets.size())
                .set(RUNS.DONE_COUNT, 0)
                .set(RUNS.CHANGES, JSONB.valueOf("[]"))
                .set(RUNS.RERUN_OF, rerunOf)
                .execute();
        insertTargets(id, targets);
        insertPlacementTargets(id, placementTargets);
        String triggerWords;
        if ("schedule".equals(trigger.get("kind"))) {
            triggerWords = "schedule " + trigger.get("scheduleId");
        } else if ("repeat".equals(trigger.get("kind"))) {
            triggerWords = "intention repeat " + trigger.get("templateId");
        } else {
            JsonNode from = json.valueToTree(trigger.get("from"));
            triggerWords = "by " + nameOf(startedBy) + ", from "
                    + from.path("label").asString(from.path("entry").asString());
        }
        dsl.insertInto(RUN_LOG)
                .set(RUN_LOG.RUN_ID, id)
                .set(RUN_LOG.AT, now)
                .set(RUN_LOG.TEXT, "T-%d started — %s (%s)".formatted(number, RunTitles.logText(what, json), triggerWords))
                .set(RUN_LOG.IS_ERROR, false)
                .set(RUN_LOG.POSITION, 0)
                .execute();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("runId", id);
        payload.put("offset", 0);
        jobs.enqueue(dsl, "plugin.run", clock.instant(), payload);
        return id;
    }

    private void insertTargets(String runId, List<RunSets.Target> targets) {
        for (int start = 0; start < targets.size(); start += 1000) {
            int end = Math.min(start + 1000, targets.size());
            var insert = dsl.insertInto(RUN_TARGETS, RUN_TARGETS.RUN_ID, RUN_TARGETS.POSITION,
                    RUN_TARGETS.DOCUMENT_ID, RUN_TARGETS.ITERATION_ID);
            for (int index = start; index < end; index++) {
                RunSets.Target target = targets.get(index);
                insert = insert.values(runId, index, target.documentId(), target.iterationId());
            }
            insert.execute();
        }
    }

    private void insertPlacementTargets(String runId, List<RunSets.PlacementTarget> targets) {
        for (int start = 0; start < targets.size(); start += 1000) {
            int end = Math.min(start + 1000, targets.size());
            var insert = dsl.insertInto(RUN_TARGETS, RUN_TARGETS.RUN_ID, RUN_TARGETS.POSITION,
                    RUN_TARGETS.DOCUMENT_ID, RUN_TARGETS.REQUEST_ID);
            for (int index = start; index < end; index++) {
                RunSets.PlacementTarget target = targets.get(index);
                insert = insert.values(runId, index, target.documentId(), target.requestId());
            }
            insert.execute();
        }
    }

    public boolean isCancelled(String runId) {
        return dsl.fetchExists(dsl.selectFrom(RUNS)
                .where(RUNS.ID.eq(runId))
                .and(RUNS.STATE.eq("Cancelled")));
    }

    private String nameOf(String userId) {
        String name = dsl.select(USERS.NAME).from(USERS).where(USERS.ID.eq(userId)).fetchOne(USERS.NAME);
        return name == null ? userId : name;
    }
}
