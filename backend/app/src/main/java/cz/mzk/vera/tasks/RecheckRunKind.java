package cz.mzk.vera.tasks;

import cz.mzk.vera.iterations.IterationReviewCommands;
import java.util.ArrayList;
import java.util.List;
import org.jooq.DSLContext;
import org.springframework.stereotype.Component;

// ACT-recheck; PLG-run-items: each target uses the single recheck path in its own transaction.
@Component
public class RecheckRunKind implements RunKind {
    private final IterationReviewCommands review;
    private final Runs runs;

    public RecheckRunKind(IterationReviewCommands review, Runs runs) {
        this.review = review;
        this.runs = runs;
    }

    @Override
    public boolean supports(String kind, String coreName) {
        return "recheck".equals(coreName) && "recheck".equals(kind);
    }

    @Override
    public Call call(Context context) {
        List<TargetAnswer> answers = new ArrayList<>();
        for (Target target : context.targets()) {
            // A cancelled run stops between documents, not only between chunks of 200.
            if (runs.isCancelled(context.runId())) break;
            try {
                review.recheckFromRun(target.iterationId());
                answers.add(new TargetAnswer(target, null, null, false));
            } catch (RuntimeException exception) {
                answers.add(new TargetAnswer(target, null,
                        exception.getMessage() == null ? "The recheck failed." : exception.getMessage(), false));
            }
        }
        return new Call(answers, List.of(), answers.size(), false, null, null);
    }

    @Override
    public Applied apply(DSLContext tx, Context context, Call call) {
        return new Applied(0, 0, 0, false, false, false, List.of(), "/documents");
    }
}
