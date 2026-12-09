package cz.mzk.vera.watchlists;

import static cz.mzk.vera.db.tables.Tables.PUSH_DEVICES;

import cz.mzk.vera.session.Caller;
import cz.mzk.vera.session.Caller;
import cz.mzk.vera.account.AccountQueries;
import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import cz.mzk.vera.web.Problems;
import tools.jackson.databind.json.JsonMapper;

// WATCH-push: confirm the real browser and push service path for the signed-in person.
@RestController
final class PushTestController {
    private final DSLContext dsl;
    private final PushSender sender;
    private final AccountQueries account;
    private final JsonMapper json;

    PushTestController(DSLContext dsl, PushSender sender, AccountQueries account, JsonMapper json) {
        this.dsl = dsl;
        this.sender = sender;
        this.account = account;
        this.json = json;
    }

    @PostMapping("/api/push-devices/test")
    ResponseEntity<?> send(HttpServletRequest request) throws Exception {
        Caller caller = (Caller) request.getAttribute(Caller.class.getName());
        if (caller == null) return Problems.response(401, "Nobody is signed in.");
        String language = account.settings(caller.userId()).path("language").asString("cs");
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("title", "VERA");
        payload.put("body", "en".equals(language)
                ? "Test notification: if you see this, notifications work."
                : "Zkušební oznámení: pokud ho vidíte, oznámení fungují.");
        payload.put("url", "/preferences/notifications");
        String serialized = json.writeValueAsString(payload);
        List<Map<String, Object>> results = new ArrayList<>();
        for (Record device : dsl.selectFrom(PUSH_DEVICES).where(PUSH_DEVICES.USER_ID.eq(caller.userId())).fetch()) {
            int status = sender.send(device.get(PUSH_DEVICES.ENDPOINT), device.get(PUSH_DEVICES.P256DH),
                    device.get(PUSH_DEVICES.AUTH), serialized);
            results.add(Map.of("status", status, "accepted", status >= 200 && status < 300));
            if (status == 404 || status == 410) {
                dsl.deleteFrom(PUSH_DEVICES).where(PUSH_DEVICES.ID.eq(device.get(PUSH_DEVICES.ID))).execute();
            }
        }
        return ResponseEntity.ok(Map.of("devices", results));
    }
}
