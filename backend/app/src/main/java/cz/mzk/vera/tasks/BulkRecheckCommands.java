package cz.mzk.vera.tasks;

import static cz.mzk.vera.db.tables.Tables.ITERATIONS;

import cz.mzk.vera.access.ActResult;
import cz.mzk.vera.db.tables.tables.records.IterationsRecord;
import cz.mzk.vera.documents.DocumentQueries;
import cz.mzk.vera.iterations.IterationAccess;
import cz.mzk.vera.iterations.IterationCodes;
import cz.mzk.vera.session.Caller;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.jooq.DSLContext;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

// ACT-recheck: one caller-scoped selection is fixed into a resumable run.
@Component
public class BulkRecheckCommands {
    private final DSLContext dsl;
    private final DocumentQueries documents;
    private final IterationAccess access;
    private final Runs runs;

    public BulkRecheckCommands(DSLContext dsl, DocumentQueries documents, IterationAccess access, Runs runs) {
        this.dsl = dsl;
        this.documents = documents;
        this.access = access;
        this.runs = runs;
    }

    @Transactional
    public ActResult start(Caller caller, JsonNode body) {
        IterationAccess.Context accessContext = access.context(caller);
        if (!accessContext.mayActAnywhere(IterationCodes.RECHECK)) {
            return ActResult.refused(403, "You may not recheck iterations", null);
        }
        List<String> requested = new ArrayList<>();
        body.path("ids").forEach(id -> requested.add(id.asString()));
        Map<String, String> query = new java.util.LinkedHashMap<>();
        String queryString = body.path("query").asString("");
        for (String pair : queryString.split("&")) {
            if (pair.isBlank()) continue;
            String[] parts = pair.split("=", 2);
            query.put(java.net.URLDecoder.decode(parts[0], java.nio.charset.StandardCharsets.UTF_8),
                    parts.length == 1 ? "" : java.net.URLDecoder.decode(parts[1], java.nio.charset.StandardCharsets.UTF_8));
        }
        List<String> matches = documents.matchingIds(query, caller.userId(), false);
        if (!requested.isEmpty()) {
            var selected = new LinkedHashSet<>(requested);
            matches = matches.stream().filter(selected::contains).toList();
        }
        // The latest attempt of each document is its current one; only that one can be rechecked.
        List<IterationsRecord> iterations = matches.isEmpty() ? List.of()
                : dsl.select(ITERATIONS.fields()).distinctOn(ITERATIONS.DOCUMENT_ID).from(ITERATIONS)
                        .where(ITERATIONS.DOCUMENT_ID.in(matches))
                        .orderBy(ITERATIONS.DOCUMENT_ID, ITERATIONS.ATTEMPT.desc()).fetchInto(ITERATIONS);
        Set<String> currentIds = iterations.stream().map(IterationsRecord::getId).collect(Collectors.toSet());
        var accessResults = access.actionableIterations(accessContext, iterations,
                IterationCodes.RECHECK, currentIds);
        List<RunSets.Target> targets = new ArrayList<>();
        var seen = new LinkedHashSet<String>();
        int skipped = 0;
        for (var row : iterations) {
            String documentId = row.get(ITERATIONS.DOCUMENT_ID);
            if (!seen.add(documentId)) continue;
            String iterationId = row.get(ITERATIONS.ID);
            IterationAccess.Result allowed = accessResults.get(iterationId);
            if (allowed.refusal() != null) {
                skipped++;
            } else {
                targets.add(new RunSets.Target(documentId, iterationId));
            }
        }
        int withoutIteration = matches.size() - seen.size();
        skipped += Math.max(0, withoutIteration);
        if (targets.isEmpty()) {
            return ActResult.refused(409, "No selected documents can be rechecked", null);
        }
        String runId = runs.startRecheck(caller.userId(), Map.of("entry", "documents", "path", "/documents"), targets);
        return ActResult.ok(Map.of("runId", runId, "count", targets.size(), "skipped", skipped));
    }
}
