package cz.mzk.vera.plugins;

import static cz.mzk.vera.db.tables.Tables.PROPERTY_DEFINITIONS;

import cz.mzk.vera.session.Caller;
import cz.mzk.vera.web.Problems;
import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jooq.DSLContext;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.json.JsonMapper;

// Serves the field catalog to signed-in clients.
@RestController
@RequestMapping("/api/exports/fields")
final class ExportFieldsController {
    private final DSLContext dsl;
    private final JsonMapper json;

    ExportFieldsController(DSLContext dsl, JsonMapper json) {
        this.dsl = dsl;
        this.json = json;
    }

    @GetMapping
    ResponseEntity<?> index(HttpServletRequest request) {
        Caller caller = (Caller) request.getAttribute(Caller.class.getName());
        if (caller == null) return Problems.response(401, "Nobody is signed in.");
        List<Map<String, Object>> fields = new ArrayList<>();
        add(fields, "document.title", "Document title", "Název dokumentu", "public");
        add(fields, "document.catalogId", "Catalog ID", "ID katalogu", "public");
        add(fields, "iteration.shelfMark", "Shelf mark", "Signatura", "staff");
        add(fields, "iteration.pages", "Pages", "Počet stran", "staff");
        add(fields, "iteration.category", "Category", "Kategorie", "staff");
        add(fields, "iteration.priority", "Priority", "Priorita", "staff");
        add(fields, "iteration.project", "Project", "Projekt", "staff");
        add(fields, "iteration.status", "Status", "Stav", "staff");
        add(fields, "list.number", "List number", "Číslo seznamu", "staff");
        add(fields, "request.number", "Request number", "Číslo žádosti", "public");
        add(fields, "request.askerCount", "People asking", "Počet žadatelů", "staff");
        dsl.selectFrom(PROPERTY_DEFINITIONS).orderBy(PROPERTY_DEFINITIONS.POSITION).fetch().forEach(row -> {
            Map<String, Object> field = new LinkedHashMap<>();
            field.put("name", "property." + row.get(PROPERTY_DEFINITIONS.KEY));
            field.put("label", json.readTree(row.get(PROPERTY_DEFINITIONS.NAMES).data()));
            field.put("audience", row.get(PROPERTY_DEFINITIONS.VISIBILITY));
            fields.add(field);
        });
        return ResponseEntity.ok(Map.of("version", 1, "fields", fields));
    }

    private void add(List<Map<String, Object>> fields, String name, String en, String cs, String audience) {
        fields.add(Map.of("name", name, "label", Map.of("en", en, "cs", cs), "audience", audience));
    }
}
