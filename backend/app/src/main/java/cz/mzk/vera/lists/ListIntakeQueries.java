package cz.mzk.vera.lists;

import static cz.mzk.vera.db.tables.Tables.DIGITIZATION_LISTS;
import static cz.mzk.vera.db.tables.Tables.DOCUMENT_STATES;
import static cz.mzk.vera.db.tables.Tables.ITERATIONS;

import cz.mzk.vera.documents.DocumentQueries;
import cz.mzk.vera.session.HeldAccessQueries;
import cz.mzk.vera.web.Problems;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jooq.DSLContext;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Repository;

// LC-LIST-pool: resolve Documents selections against the pool's eligibility condition.
@Repository
class ListIntakeQueries {
    private final DSLContext dsl;
    private final DocumentQueries documents;
    private final PoolQueries pool;
    private final ListDetailQueries detail;
    private final HeldAccessQueries access;
    private final ListItemLimit itemLimit;

    ListIntakeQueries(DSLContext dsl, DocumentQueries documents, PoolQueries pool,
            ListDetailQueries detail, HeldAccessQueries access, ListItemLimit itemLimit) {
        this.dsl = dsl;
        this.documents = documents;
        this.pool = pool;
        this.detail = detail;
        this.access = access;
        this.itemLimit = itemLimit;
    }

    IntakeResult intake(String userId, IntakeRequest request) {
        if (!access.scopesHeldBy(userId).hasPermission("list.create")) {
            return new IntakeResult(null, 403, "You may not create lists", "forbidden");
        }
        Integer limit = itemLimit.of(userId);
        List<String> targetMembers = List.of();
        if (request.listId() != null) {
            Map<String, Object> target = detail.detail(request.listId(), userId);
            if (target == null || !access.scopesHeldBy(userId).hasPermission("list.edit")) {
                return new IntakeResult(null, 404, "List not found", "not_found");
            }
            var row = dsl.select(DIGITIZATION_LISTS.DONE_AT).from(DIGITIZATION_LISTS)
                    .where(DIGITIZATION_LISTS.ID.eq(request.listId())).fetchOne();
            if (row != null && row.get(DIGITIZATION_LISTS.DONE_AT) != null) {
                return new IntakeResult(null, 409, "This list is done", "list.done");
            }
            targetMembers = dsl.select(ITERATIONS.ID).from(ITERATIONS)
                    .where(ITERATIONS.LIST_ID.eq(request.listId())).fetch(ITERATIONS.ID);
        }

        List<String> candidateIds = documents.resolveExportIds(
                request.selection().kind().equals("ids") ? request.selection().documentIds() : null,
                request.queryParameters(), userId);
        Map<String, IterationState> states = new LinkedHashMap<>();
        for (int start = 0; start < candidateIds.size(); start += 5000) {
            List<String> chunk = candidateIds.subList(start, Math.min(start + 5000, candidateIds.size()));
            dsl.select(DOCUMENT_STATES.DOCUMENT_ID, DOCUMENT_STATES.CURRENT_ITERATION_ID,
                            ITERATIONS.PROGRESS, ITERATIONS.LIST_ID)
                    .from(DOCUMENT_STATES.leftJoin(ITERATIONS)
                            .on(ITERATIONS.ID.eq(DOCUMENT_STATES.CURRENT_ITERATION_ID)))
                    .where(DOCUMENT_STATES.DOCUMENT_ID.in(chunk))
                    .fetch().forEach(row -> states.put(row.get(DOCUMENT_STATES.DOCUMENT_ID),
                            new IterationState(row.get(DOCUMENT_STATES.CURRENT_ITERATION_ID),
                                    row.get(ITERATIONS.PROGRESS), row.get(ITERATIONS.LIST_ID))));
        }
        Set<String> readyIterationIds = new LinkedHashSet<>();
        for (IterationState state : states.values()) {
            if (state.iterationId() != null && "Ready".equals(state.progress()) && state.listId() == null) {
                readyIterationIds.add(state.iterationId());
            }
        }
        Set<String> takeableIterationIds = pool.takeableIds(readyIterationIds);

        Map<String, List<String>> refused = new LinkedHashMap<>();
        List<String> takeableIds = new ArrayList<>();
        int total = 0;
        for (String documentId : candidateIds) {
            total++;
            IterationState state = states.get(documentId);
            String iterationId = state == null ? null : state.iterationId();
            String reason;
            if (iterationId == null) {
                reason = "not_ready";
            } else {
                if (state == null || state.progress() == null) {
                    reason = "not_ready";
                } else if (request.listId() != null && request.listId().equals(state.listId())) {
                    reason = "on_this_list";
                } else if (state.listId() != null) {
                    reason = "on_another_list";
                } else if (!"Ready".equals(state.progress())) {
                    reason = "not_ready";
                } else if (takeableIterationIds.contains(iterationId)) {
                    takeableIds.add(iterationId);
                    continue;
                } else {
                    reason = "gate";
                }
            }
            refused.computeIfAbsent(reason, ignored -> new ArrayList<>()).add(documentId);
        }

        int takeable = takeableIds.size();
        int existing = targetMembers.size();
        boolean overLimit = limit != null && existing + takeable > limit;
        List<Map<String, Object>> notTaken = new ArrayList<>();
        refused.forEach((reason, ids) -> notTaken.add(Map.of("reason", reason, "count", ids.size(),
                "documentIds", ids.stream().limit(50).toList())));
        Map<String, Object> answer = new LinkedHashMap<>();
        answer.put("total", total);
        answer.put("takeable", takeable);
        answer.put("takeableIterationIds", overLimit ? List.of() : takeableIds);
        answer.put("notTaken", notTaken);
        answer.put("limit", limit);
        answer.put("overLimit", overLimit);
        return new IntakeResult(answer, 200, null, null);
    }

    private record IterationState(String iterationId, String progress, String listId) {}

    record IntakeSelection(String kind, List<String> documentIds) {}
    record IntakeRequest(String listId, IntakeSelection selection, Map<String, String> queryParameters) {}
    record IntakeResult(Map<String, Object> body, int status, String detail, String code) {}
}
