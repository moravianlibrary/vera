package cz.mzk.vera.exports;

import cz.mzk.vera.access.AccessGuard;
import cz.mzk.vera.access.ActResult;
import cz.mzk.vera.session.Caller;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

// Exporting is a read that starts a task run.
@RestController
final class ExportsController {
    private final AccessGuard guard;
    private final ExportCommands commands;

    ExportsController(AccessGuard guard, ExportCommands commands) {
        this.guard = guard;
        this.commands = commands;
    }

    @PostMapping("/api/exports")
    ResponseEntity<?> start(HttpServletRequest request, @RequestBody ExportCommands.Request body) {
        Caller caller = guard.callerOf(request);
        ResponseEntity<ProblemDetail> refusal = guard.requireCaller(caller);
        if (refusal != null) return refusal;
        ActResult result = commands.start(caller, body);
        if (result.detail() != null) return ActResult.answer(result);
        return ResponseEntity.accepted().body(result.body());
    }
}
