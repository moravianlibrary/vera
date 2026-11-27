package cz.mzk.vera.lists;

import cz.mzk.vera.access.AccessGuard;
import cz.mzk.vera.access.ActResult;
import cz.mzk.vera.session.Caller;
import cz.mzk.vera.web.Problems;
import jakarta.servlet.http.HttpServletRequest;
import java.util.LinkedHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

// VIEW-lists; LC-LIST-state; LC-LIST-pool: serve the stored list read models.
@RestController
final class ListsController {
    private final AccessGuard guard;
    private final ListsQueries queries;
    private final ListCommands commands;
    private final ListIntakeQueries intake;

    ListsController(AccessGuard guard, ListsQueries queries, ListCommands commands, ListIntakeQueries intake) {
        this.guard = guard;
        this.queries = queries;
        this.commands = commands;
        this.intake = intake;
    }

    @PostMapping("/api/digitization-lists/intake")
    ResponseEntity<?> intake(HttpServletRequest request, @RequestBody Map<String, Object> body) {
        Caller caller = guard.callerOf(request);
        ResponseEntity<ProblemDetail> refusal = guard.requireCaller(caller);
        if (refusal != null) return refusal;
        Object rawSelection = body.get("selection");
        if (!(rawSelection instanceof Map<?, ?> selection)) {
            return Problems.response(400, "Invalid intake selection");
        }
        String kind = String.valueOf(selection.get("kind"));
        List<String> ids = new ArrayList<>();
        Map<String, String> query = Map.of();
        if ("ids".equals(kind) && selection.get("documentIds") instanceof List<?> values
                && !values.isEmpty() && values.size() <= 1000) {
            for (Object value : values) {
                String id = String.valueOf(value);
                if (!isUuid(id)) return Problems.response(400, "Invalid document id");
                ids.add(id);
            }
        } else if ("filter".equals(kind) && selection.get("query") instanceof String rawQuery) {
            var params = UriComponentsBuilder.fromUriString("/?" + rawQuery).build().getQueryParams();
            Map<String, String> parsed = new LinkedHashMap<>();
            params.forEach((key, values) -> { if (!values.isEmpty()) parsed.put(key, values.getFirst()); });
            query = parsed;
        } else {
            return Problems.response(400, "Invalid intake selection");
        }
        Object rawListId = body.get("listId");
        String listId = rawListId == null ? null : String.valueOf(rawListId);
        if (listId != null && !isUuid(listId)) return Problems.response(400, "Invalid list id");
        var result = intake.intake(caller.userId(), new ListIntakeQueries.IntakeRequest(listId,
                new ListIntakeQueries.IntakeSelection(kind, ids), query));
        if (result.status() != 200) return Problems.response(result.status(), result.detail(), result.code(), null);
        return ResponseEntity.ok(result.body());
    }

    private boolean isUuid(String value) {
        try {
            java.util.UUID.fromString(value);
            return true;
        } catch (IllegalArgumentException ignored) {
            return false;
        }
    }

    @GetMapping("/api/lists")
    ResponseEntity<?> lists() {
        return ResponseEntity.ok(queries.lists());
    }

    @GetMapping("/api/digitization-lists")
    ResponseEntity<?> index(HttpServletRequest request, @RequestParam Map<String, String> parameters) {
        Caller caller = guard.callerOf(request);
        ResponseEntity<ProblemDetail> refusal = guard.requireCaller(caller);
        if (refusal != null) {
            return refusal;
        }
        if (!queries.canRead(caller.userId())) {
            return Problems.response(403, "You may not read digitization lists");
        }
        return ResponseEntity.ok(queries.index(new LinkedHashMap<>(parameters), caller.userId()));
    }

    @GetMapping("/api/digitization-lists/pool")
    ResponseEntity<?> pool(HttpServletRequest request, @RequestParam Map<String, String> parameters) {
        Caller caller = guard.callerOf(request);
        ResponseEntity<ProblemDetail> refusal = guard.requireCaller(caller);
        if (refusal != null) {
            return refusal;
        }
        if (!queries.canBuild(caller.userId())) {
            return Problems.response(403, "You may not build lists");
        }
        return ResponseEntity.ok(queries.pool(new LinkedHashMap<>(parameters), caller.userId()));
    }

    @GetMapping("/api/digitization-lists/{listId}")
    ResponseEntity<?> detail(HttpServletRequest request, @PathVariable String listId) {
        Caller caller = guard.callerOf(request);
        ResponseEntity<ProblemDetail> refusal = guard.requireCaller(caller);
        if (refusal != null) {
            return refusal;
        }
        if (!queries.canRead(caller.userId())) {
            return Problems.response(403, "You may not read digitization lists");
        }
        var detail = queries.detail(listId, caller.userId());
        if (detail == null) {
            return Problems.response(404, "List not found");
        }
        return ResponseEntity.ok(detail);
    }
    @PostMapping("/api/digitization-lists")
    ResponseEntity<?> create(HttpServletRequest request, @RequestBody ListCommands.Draft body) {
        Caller caller = guard.callerOf(request);
        ResponseEntity<ProblemDetail> refusal = guard.requireCaller(caller);
        if (refusal != null) return refusal;
        ActResult result = commands.create(caller, body);
        return result.detail() == null
                ? ResponseEntity.status(201).body(result.body())
                : ActResult.answer(result);
    }

    @PutMapping("/api/digitization-lists/{listId}")
    ResponseEntity<?> save(HttpServletRequest request, @PathVariable String listId,
            @RequestBody ListCommands.Draft body) {
        Caller caller = guard.callerOf(request);
        ResponseEntity<ProblemDetail> refusal = guard.requireCaller(caller);
        if (refusal != null) return refusal;
        return ActResult.answer(commands.save(caller, listId, body));
    }

    @PostMapping("/api/digitization-lists/{listId}/start")
    ResponseEntity<?> start(HttpServletRequest request, @PathVariable String listId,
            @RequestBody Map<String, Object> body) {
        Caller caller = guard.callerOf(request);
        ResponseEntity<ProblemDetail> refusal = guard.requireCaller(caller);
        if (refusal != null) return refusal;
        return ActResult.answer(commands.startNow(caller, listId));
    }

    @GetMapping("/api/digitization-lists/{listId}/done")
    ResponseEntity<?> previewDone(HttpServletRequest request, @PathVariable String listId) {
        Caller caller = guard.callerOf(request);
        ResponseEntity<ProblemDetail> refusal = guard.requireCaller(caller);
        if (refusal != null) return refusal;
        return ActResult.answer(commands.previewDone(caller, listId));
    }

    @PostMapping("/api/digitization-lists/{listId}/done")
    ResponseEntity<?> done(HttpServletRequest request, @PathVariable String listId,
            @RequestBody Map<String, Object> body) {
        Caller caller = guard.callerOf(request);
        ResponseEntity<ProblemDetail> refusal = guard.requireCaller(caller);
        if (refusal != null) return refusal;
        return ActResult.answer(commands.done(caller, listId));
    }

    @GetMapping("/api/digitization-lists/{listId}/deletion")
    ResponseEntity<?> previewDelete(HttpServletRequest request, @PathVariable String listId) {
        Caller caller = guard.callerOf(request);
        ResponseEntity<ProblemDetail> refusal = guard.requireCaller(caller);
        if (refusal != null) return refusal;
        return ActResult.answer(commands.previewDelete(caller, listId));
    }

    @DeleteMapping("/api/digitization-lists/{listId}")
    ResponseEntity<?> delete(HttpServletRequest request, @PathVariable String listId) {
        Caller caller = guard.callerOf(request);
        ResponseEntity<ProblemDetail> refusal = guard.requireCaller(caller);
        if (refusal != null) return refusal;
        return ActResult.answer(commands.delete(caller, listId));
    }

    @PostMapping("/api/digitization-lists/{listId}/items/{iterationId}/not-digitizable")
    ResponseEntity<?> notDigitizable(HttpServletRequest request, @PathVariable String listId,
            @PathVariable String iterationId, @RequestBody ListCommands.NotDigitizable body) {
        Caller caller = guard.callerOf(request);
        ResponseEntity<ProblemDetail> refusal = guard.requireCaller(caller);
        if (refusal != null) return refusal;
        return ActResult.answer(commands.notDigitizable(caller, listId, iterationId, body.message()));
    }

}
