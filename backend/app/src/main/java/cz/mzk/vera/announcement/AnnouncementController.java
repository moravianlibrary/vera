package cz.mzk.vera.announcement;

import static cz.mzk.vera.db.tables.Tables.SYSTEM_ANNOUNCEMENT;

import cz.mzk.vera.domain.events.EventCode;
import cz.mzk.vera.events.EventInput;
import cz.mzk.vera.events.EventRecorder;
import cz.mzk.vera.ids.Ids;
import cz.mzk.vera.session.Caller;
import cz.mzk.vera.session.HeldAccessQueries;
import cz.mzk.vera.web.Problems;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.jooq.DSLContext;
import org.jooq.JSONB;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

// ANNOUNCEMENT-one: the fixed row is replaced as a whole; reads hide expired rows.
@RestController
@RequestMapping("/api/announcement")
class AnnouncementController {
    private final DSLContext dsl;
    private final HeldAccessQueries access;
    private final EventRecorder events;
    private final ObjectMapper json;
    private final Clock clock;

    AnnouncementController(DSLContext dsl, HeldAccessQueries access, EventRecorder events,
            ObjectMapper json, Clock clock) {
        this.dsl = dsl;
        this.access = access;
        this.events = events;
        this.json = json;
        this.clock = clock;
    }

    @GetMapping
    ResponseEntity<?> read() throws Exception {
        var row = dsl.selectFrom(SYSTEM_ANNOUNCEMENT).where(SYSTEM_ANNOUNCEMENT.ID.eq(1)).fetchOne();
        if (row == null || row.getShowUntil() != null && !row.getShowUntil().toInstant().isAfter(clock.instant())) {
            return ResponseEntity.ok(json.nullNode());
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("texts", json.readValue(row.getTexts().data(), Map.class));
        result.put("severity", row.getSeverity());
        result.put("showUntil", row.getShowUntil() == null ? null : row.getShowUntil().toInstant().toString());
        return ResponseEntity.ok(result);
    }

    @PutMapping
    @Transactional
    ResponseEntity<?> set(HttpServletRequest request, @RequestBody JsonNode body) throws Exception {
        Caller caller = (Caller) request.getAttribute(Caller.class.getName());
        ResponseEntity<?> refusal = requireManage(caller);
        if (refusal != null) return refusal;
        Map<String, String> texts = new LinkedHashMap<>();
        for (String language : new String[] {"cs", "en"}) {
            String value = body.path("texts").path(language).asString("").trim();
            if (!value.isEmpty()) texts.put(language, value);
        }
        if (texts.isEmpty()) return Problems.response(422, "Enter announcement text in Czech or English.", "announcement.text_required", null);
        Instant until = body.path("showUntil").isNull() || body.path("showUntil").isMissingNode()
                ? null : Instant.parse(body.path("showUntil").asString());
        if (until != null && !until.isAfter(clock.instant())) return Problems.response(422,
                "The announcement end must be in the future.", "announcement.show_until_past", null);
        String severity = body.path("severity").asString();
        dsl.deleteFrom(SYSTEM_ANNOUNCEMENT).where(SYSTEM_ANNOUNCEMENT.ID.eq(1)).execute();
        dsl.insertInto(SYSTEM_ANNOUNCEMENT).set(SYSTEM_ANNOUNCEMENT.ID, 1)
                .set(SYSTEM_ANNOUNCEMENT.TEXTS, JSONB.valueOf(json.writeValueAsString(texts)))
                .set(SYSTEM_ANNOUNCEMENT.SEVERITY, severity)
                .set(SYSTEM_ANNOUNCEMENT.SHOW_UNTIL, until == null ? null : until.atOffset(java.time.ZoneOffset.UTC))
                .set(SYSTEM_ANNOUNCEMENT.SET_BY, caller.userId())
                .set(SYSTEM_ANNOUNCEMENT.SET_AT, clock.instant().atOffset(java.time.ZoneOffset.UTC)).execute();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("texts", texts);
        payload.put("severity", severity);
        payload.put("showUntil", until == null ? null : until.toString());
        event(caller, EventCode.ANNOUNCEMENT_SET, payload);
        return ResponseEntity.ok(payload);
    }

    @DeleteMapping
    @Transactional
    ResponseEntity<?> remove(HttpServletRequest request) {
        Caller caller = (Caller) request.getAttribute(Caller.class.getName());
        ResponseEntity<?> refusal = requireManage(caller);
        if (refusal != null) return refusal;
        if (dsl.deleteFrom(SYSTEM_ANNOUNCEMENT).where(SYSTEM_ANNOUNCEMENT.ID.eq(1)).execute() > 0) {
            event(caller, EventCode.ANNOUNCEMENT_REMOVED, Map.of());
        }
        return ResponseEntity.noContent().build();
    }

    private ResponseEntity<?> requireManage(Caller caller) {
        if (caller == null) return Problems.response(401, "Nobody is signed in.");
        return access.heldBy(caller.userId()).grants().stream().anyMatch(grant -> "announcement.manage".equals(grant.permission()))
                ? null : Problems.response(403, "You may not manage the system announcement.");
    }

    private void event(Caller caller, EventCode code, Map<String, Object> data) {
        events.record(new EventInput(code, "system", "announcement", null, new EventInput.User(caller.userId()),
                Ids.next(), clock.instant(), json.valueToTree(data), null));
    }
}
