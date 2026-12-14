package cz.mzk.vera.iterations;

import static cz.mzk.vera.db.tables.Tables.CATEGORIES;
import static cz.mzk.vera.db.tables.Tables.ITERATIONS;

import cz.mzk.vera.access.ActResult;
import cz.mzk.vera.domain.entities.Category;
import cz.mzk.vera.domain.iterations.Iterations;
import cz.mzk.vera.db.tables.tables.records.IterationsRecord;
import cz.mzk.vera.documents.Audience;
import cz.mzk.vera.documents.DocumentQueries;
import cz.mzk.vera.session.Caller;
import cz.mzk.vera.session.HeldAccessQueries;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import org.jooq.DSLContext;
import org.springframework.stereotype.Component;

// ACT-current-attempt; SCOPE-custody-category: the shared current iteration and category reach check.
@Component
public class IterationAccess {
    private final DSLContext dsl;
    private final HeldAccessQueries heldAccess;
    private final DocumentQueries documents;

    public IterationAccess(DSLContext dsl, HeldAccessQueries heldAccess, DocumentQueries documents) {
        this.dsl = dsl;
        this.heldAccess = heldAccess;
        this.documents = documents;
    }

    public Result actionableIteration(Caller caller, String iterationId, String permission) {
        var iteration = dsl.selectFrom(ITERATIONS).where(ITERATIONS.ID.eq(iterationId)).fetchOne();
        if (iteration == null) {
            return Result.refused(ActResult.refused(404, "No such iteration", null));
        }
        boolean current = !dsl.fetchExists(dsl.selectOne().from(ITERATIONS)
                .where(ITERATIONS.DOCUMENT_ID.eq(iteration.getDocumentId())
                        .and(ITERATIONS.ATTEMPT.gt(iteration.getAttempt()))));
        return actionableIterations(context(caller), List.of(iteration), permission,
                current ? Set.of(iterationId) : Set.of()).get(iterationId);
    }

    public Map<String, Result> actionableIterations(Caller caller, List<IterationsRecord> iterations,
            String permission, Set<String> currentIterationIds) {
        return actionableIterations(context(caller), iterations, permission, currentIterationIds);
    }

    public Map<String, Result> actionableIterations(Context context, List<IterationsRecord> iterations,
            String permission, Set<String> currentIterationIds) {
        Map<String, Result> results = new LinkedHashMap<>();
        if (context.audience() != Audience.STAFF) {
            iterations.forEach(iteration -> results.put(iteration.getId(),
                    Result.refused(ActResult.refused(404, "No such iteration", null))));
            return results;
        }
        for (var iteration : iterations) {
            var scope = Iterations.scopeOfIteration(context.categories(), iteration.getCategoryId());
            boolean current = currentIterationIds.contains(iteration.getId());
            if (!current) {
                results.put(iteration.getId(), Result.refused(ActResult.refused(409,
                        "A later attempt has replaced this one", IterationCodes.NOT_CURRENT)));
            } else if (!context.held().reachesIteration(permission, scope.categoryPathIds())) {
                results.put(iteration.getId(), Result.refused(ActResult.refused(403,
                        "This is outside what you may change", IterationCodes.OUTSIDE_CUSTODY)));
            } else {
                results.put(iteration.getId(), Result.found(new Actionable(iteration, context.categories())));
            }
        }
        return results;
    }

    public boolean mayActAnywhere(Caller caller, String permission) {
        return context(caller).mayActAnywhere(permission);
    }

    public Context context(Caller caller) {
        Audience audience = documents.audienceOf(caller.userId());
        if (audience != Audience.STAFF) return new Context(audience, null, List.of());
        var held = heldAccess.scopesHeldBy(caller.userId());
        List<Category> categories = dsl.select(CATEGORIES.ID, CATEGORIES.PARENT_ID).from(CATEGORIES)
                .fetch(row -> new Category(row.get(CATEGORIES.ID), row.get(CATEGORIES.PARENT_ID)));
        return new Context(audience, held, categories);
    }

    public record Context(Audience audience, HeldAccessQueries.HeldScopes held,
            List<Category> categories) {
        public boolean mayActAnywhere(String permission) {
            return audience == Audience.STAFF && held.hasPermission(permission);
        }
    }

    public record Actionable(IterationsRecord iteration, List<Category> categories) {}

    public record Result(Actionable value, ActResult refusal) {
        static Result found(Actionable value) {
            return new Result(value, null);
        }

        static Result refused(ActResult refusal) {
            return new Result(null, refusal);
        }
    }
}
