package cz.mzk.vera.lists;

import static cz.mzk.vera.db.tables.Tables.DIGITIZATION_LISTS;
import static cz.mzk.vera.db.tables.Tables.DOCUMENT_STATES;
import static cz.mzk.vera.db.tables.Tables.ITERATIONS;

import cz.mzk.vera.documents.DocumentQueries;
import cz.mzk.vera.session.HeldAccessQueries;
import cz.mzk.vera.web.Problems;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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

        List<String> candidateIds;
        if (request.selection().kind().equals("ids")) {
            candidateIds = request.selection().documentIds().stream().distinct().toList();
        } else {
            candidateIds = documents.matchingIds(request.queryParameters(), userId, false);
        }

        Map<String, List<String>> refused = new LinkedHashMap<>();
        List<String> takeableIds = new ArrayList<>();
        int total = 0;
        for (String documentId : candidateIds) {
            if (!documents.matches(Map.of(), userId, false, documentId)) continue;
            total++;
            String iterationId = dsl.select(DOCUMENT_STATES.CURRENT_ITERATION_ID)
                    .from(DOCUMENT_STATES).where(DOCUMENT_STATES.DOCUMENT_ID.eq(documentId))
                    .fetchOne(DOCUMENT_STATES.CURRENT_ITERATION_ID);
            String reason;
            if (iterationId == null) {
                reason = "not_ready";
            } else {
                var iteration = dsl.select(ITERATIONS.PROGRESS, ITERATIONS.LIST_ID)
                        .from(ITERATIONS).where(ITERATIONS.ID.eq(iterationId)).fetchOne();
                if (iteration == null) {
                    reason = "not_ready";
                } else if (request.listId() != null && request.listId().equals(iteration.get(ITERATIONS.LIST_ID))) {
                    reason = "on_this_list";
                } else if (iteration.get(ITERATIONS.LIST_ID) != null) {
                    reason = "on_another_list";
                } else if (!"Ready".equals(iteration.get(ITERATIONS.PROGRESS))) {
                    reason = "not_ready";
                } else if (pool.isTakeable(iterationId)) {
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

    record IntakeSelection(String kind, List<String> documentIds) {}
    record IntakeRequest(String listId, IntakeSelection selection, Map<String, String> queryParameters) {}
    record IntakeResult(Map<String, Object> body, int status, String detail, String code) {}
}
