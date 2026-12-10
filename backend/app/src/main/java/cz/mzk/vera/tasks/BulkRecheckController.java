package cz.mzk.vera.tasks;

import cz.mzk.vera.access.AccessGuard;
import cz.mzk.vera.access.ActResult;
import cz.mzk.vera.session.Caller;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

// ACT-recheck: Documents starts one task over the selected or matching documents.
@RestController
final class BulkRecheckController {
    private final AccessGuard guard;
    private final BulkRecheckCommands commands;

    BulkRecheckController(AccessGuard guard, BulkRecheckCommands commands) {
        this.guard = guard;
        this.commands = commands;
    }

    @PostMapping("/api/documents/recheck-run")
    ResponseEntity<?> start(HttpServletRequest request, @RequestBody JsonNode body) {
        Caller caller = guard.callerOf(request);
        ResponseEntity<ProblemDetail> refusal = guard.requireCaller(caller);
        if (refusal != null) return refusal;
        return ActResult.answer(commands.start(caller, body));
    }
}
