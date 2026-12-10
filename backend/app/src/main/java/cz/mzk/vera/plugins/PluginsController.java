package cz.mzk.vera.plugins;

import cz.mzk.vera.access.ActResult;
import cz.mzk.vera.domain.permissions.Permissions;
import cz.mzk.vera.session.Caller;
import cz.mzk.vera.session.HeldAccessQueries;
import cz.mzk.vera.web.Problems;
import cz.mzk.vera.pluginhost.PluginCalls;
import cz.mzk.vera.plugin.custody.PlaceAnswer;
import cz.mzk.vera.plugin.custody.PlaceInput;
import cz.mzk.vera.plugin.restriction.RestrictionCheckAnswer;
import cz.mzk.vera.plugin.restriction.RestrictionCheckInput;
import static cz.mzk.vera.db.tables.Tables.PLUGIN_IMPLEMENTATIONS;
import static cz.mzk.vera.db.tables.Tables.DOCUMENT_PROPERTY_VALUES;
import cz.mzk.vera.pluginhost.RequestPluginInput;
import org.jooq.DSLContext;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

// ACT-instance-create; ACT-instance-save; ACT-instance-disable; ACT-instance-delete; ACT-instance-run;
// PLG-model; PLG-secrets; PLG-run-items.
@RestController
@RequestMapping("/api")
class PluginsController {
    private final PluginQueries queries;
    private final PluginCommands commands;
    private final HeldAccessQueries access;
    private final PluginPackageCommands packages;
    private final PluginCalls pluginCalls;
    private final DSLContext dsl;

    PluginsController(PluginQueries queries, PluginCommands commands, HeldAccessQueries access,
            PluginPackageCommands packages, PluginCalls pluginCalls, DSLContext dsl) {
        this.queries = queries;
        this.commands = commands;
        this.access = access;
        this.packages = packages;
        this.pluginCalls = pluginCalls;
        this.dsl = dsl;
    }

    @GetMapping("/plugins")
    ResponseEntity<?> plugins(HttpServletRequest request) {
        Caller caller = caller(request);
        if (caller == null) {
            return Problems.response(401, "Nobody is signed in.");
        }
        if (!queries.canRead(caller.userId())) {
            return Problems.response(403, "You may not read plugins");
        }
        return ResponseEntity.ok(queries.index(caller.userId()));
    }

    @GetMapping("/plugins/inputs/custody")
    ResponseEntity<?> custodyInputs(HttpServletRequest request) {
        Caller caller = caller(request);
        if (caller == null) return Problems.response(401, "Nobody is signed in.");
        if (!Permissions.hasPermission(access.heldBy(caller.userId()).grants(), "plugin.configure")) {
            return Problems.response(403, "You may not configure plugins");
        }
        return ResponseEntity.ok(Map.of("fields", List.of(
                inputField(".request.id", "text", "Request id", "ID žádosti"),
                inputField(".request.documentId", "text", "Document id", "ID dokumentu"),
                inputField(".request.requesterId", "text", "Requester id", "ID žadatele"),
                inputField(".request.at", "date-time", "Request date", "Datum žádosti"),
                inputField(".request.reason", "text", "Reason", "Důvod"),
                inputField(".request.batchId", "text", "Batch id", "ID dávky"),
                inputField(".request.projectId", "text", "Project id", "ID projektu"),
                inputField(".request.projectName", "text", "Project name", "Název projektu"),
                inputField(".request.checkedAt", "date-time", "Checked at", "Zkontrolováno"),
                inputField(".request.decision", "text", "Decision", "Rozhodnutí"),
                inputField(".request.project", "text", "Project name", "Název projektu"),
                inputField(".document.id", "text", "Document id", "ID dokumentu"),
                inputField(".document.catalogId", "text", "Catalog id", "ID katalogu"),
                inputField(".document.unit.type", "text", "Unit type", "Typ jednotky"),
                inputField(".document.unit.value", "text", "Unit value", "Hodnota jednotky"),
                inputField(".document.title", "text", "Title", "Název"),
                inputField(".document.type", "text", "Document type", "Typ dokumentu"),
                inputField(".document.shelfMark", "text", "Shelf mark", "Signatura"),
                inputField(".document.pageSources[]", "text", "Page source", "Zdroj stran"),
                inputField(".document.registryRecords[]", "object", "Registry record", "Záznam registru"),
                inputField(".document.properties[]", "object", "Property", "Vlastnost"))));
    }

    private Map<String, Object> inputField(String path, String type, String en, String cs) {
        return Map.of("path", path, "type", type, "label", Map.of("en", en, "cs", cs));
    }

    @PostMapping("/plugins/instances/try")
    ResponseEntity<?> tryInstance(HttpServletRequest request, @RequestBody JsonNode body) {
        Caller caller = caller(request);
        if (caller == null) return Problems.response(401, "Nobody is signed in.");
        if (!Permissions.hasPermission(access.heldBy(caller.userId()).grants(), "plugin.configure")) {
            return Problems.response(403, "You may not configure plugins");
        }
        String documentId = body.path("documentId").asString();
        RequestPluginInput source = RequestPluginInput.readNewestForDocument(dsl, documentId);
        if (source == null) return ResponseEntity.ok(Map.of("result", "error", "detail", "No such document."));
        Map<String, String> configuration = new java.util.LinkedHashMap<>();
        body.path("configuration").properties().forEach(entry -> configuration.put(entry.getKey(), entry.getValue().asString()));
        try {
            String implementationId = body.path("implementationId").asString();
            String kind = dsl.select(PLUGIN_IMPLEMENTATIONS.KIND).from(PLUGIN_IMPLEMENTATIONS)
                    .where(PLUGIN_IMPLEMENTATIONS.ID.eq(implementationId)).fetchOne(PLUGIN_IMPLEMENTATIONS.KIND);
            if ("Restriction".equals(kind)) {
                List<RestrictionCheckInput.PropertyValue> properties = dsl
                        .select(DOCUMENT_PROPERTY_VALUES.KEY, DOCUMENT_PROPERTY_VALUES.TEXT_VALUE,
                                DOCUMENT_PROPERTY_VALUES.NUMBER_VALUE)
                        .from(DOCUMENT_PROPERTY_VALUES).where(DOCUMENT_PROPERTY_VALUES.DOCUMENT_ID.eq(documentId))
                        .orderBy(DOCUMENT_PROPERTY_VALUES.KEY, DOCUMENT_PROPERTY_VALUES.ORDINAL)
                        .fetch(row -> new RestrictionCheckInput.PropertyValue(
                                row.get(DOCUMENT_PROPERTY_VALUES.KEY), row.get(DOCUMENT_PROPERTY_VALUES.NUMBER_VALUE) == null
                                        ? row.get(DOCUMENT_PROPERTY_VALUES.TEXT_VALUE)
                                        : row.get(DOCUMENT_PROPERTY_VALUES.NUMBER_VALUE)));
                RestrictionCheckAnswer answer = pluginCalls.tryRestriction(implementationId,
                        body.path("version").asString(), configuration,
                        new RestrictionCheckInput(source.document(), properties));
                RestrictionCheckAnswer.Finding finding = answer.findings().stream()
                        .filter(RestrictionCheckAnswer.Finding::forbidden).findFirst().orElse(null);
                return ResponseEntity.ok(Map.of("result", finding == null ? "no_match" : "match",
                        "detail", "", "publicText", finding == null || finding.publicText() == null
                                ? Map.of() : finding.publicText(),
                        "internalText", finding == null ? Map.of() : finding.why()));
            }
            PlaceAnswer answer = pluginCalls.tryCustody(implementationId, body.path("version").asString(),
                    configuration, new PlaceInput(source.request(), source.document(), "preview"));
            boolean matches = answer.custodies().contains("preview");
            return ResponseEntity.ok(Map.of("result", matches ? "match" : "no_match", "detail", "preview",
                    "publicText", Map.of(), "internalText", Map.of()));
        } catch (Exception exception) {
            String message = exception.getMessage() == null ? "The plugin could not try this document." : exception.getMessage();
            return ResponseEntity.ok(Map.of("result", "error", "detail", message));
        }
    }

    @GetMapping("/plugins/suggestions/documentType")
    ResponseEntity<?> documentTypeSuggestions(HttpServletRequest request) {
        Caller caller = caller(request);
        if (caller == null) return Problems.response(401, "Nobody is signed in.");
        if (!Permissions.hasPermission(access.heldBy(caller.userId()).grants(), "plugin.configure")) {
            return Problems.response(403, "You may not configure plugins");
        }
        return ResponseEntity.ok(queries.documentTypeSuggestions());
    }

    @GetMapping("/plugin-instances")
    ResponseEntity<?> instances() {
        return ResponseEntity.ok(queries.instances());
    }

    @PostMapping("/plugin-instances")
    ResponseEntity<?> create(HttpServletRequest request, @RequestBody JsonNode body) {
        Caller caller = caller(request);
        return caller == null ? Problems.response(401, "Nobody is signed in.")
                : ActResult.answer(commands.create(caller, body));
    }

    @PutMapping("/plugin-instances/{id}")
    ResponseEntity<?> save(HttpServletRequest request, @PathVariable String id, @RequestBody JsonNode body) {
        Caller caller = caller(request);
        return caller == null ? Problems.response(401, "Nobody is signed in.")
                : ActResult.answer(commands.save(caller, id, body));
    }

    @DeleteMapping("/plugin-instances/{id}")
    ResponseEntity<?> delete(HttpServletRequest request, @PathVariable String id) {
        Caller caller = caller(request);
        return caller == null ? Problems.response(401, "Nobody is signed in.")
                : ActResult.answer(commands.delete(caller, id));
    }

    @PostMapping("/plugin-instances/{id}/enable")
    ResponseEntity<?> enable(HttpServletRequest request, @PathVariable String id) {
        Caller caller = caller(request);
        return caller == null ? Problems.response(401, "Nobody is signed in.")
                : ActResult.answer(commands.setEnabled(caller, id, true));
    }

    @PostMapping("/plugin-instances/{id}/disable")
    ResponseEntity<?> disable(HttpServletRequest request, @PathVariable String id) {
        Caller caller = caller(request);
        return caller == null ? Problems.response(401, "Nobody is signed in.")
                : ActResult.answer(commands.setEnabled(caller, id, false));
    }

    @PostMapping("/plugin-instances/{id}/reset")
    ResponseEntity<?> reset(HttpServletRequest request, @PathVariable String id) {
        Caller caller = caller(request);
        return caller == null ? Problems.response(401, "Nobody is signed in.")
                : ActResult.answer(commands.reset(caller, id));
    }

    @GetMapping("/plugin-instances/{id}/impact")
    ResponseEntity<?> impact(HttpServletRequest request, @PathVariable String id) {
        Caller caller = caller(request);
        if (caller == null) {
            return Problems.response(401, "Nobody is signed in.");
        }
        if (!Permissions.hasPermission(access.heldBy(caller.userId()).grants(), "plugin.configure")) {
            return Problems.response(403, "You may not configure plugins");
        }
        Map<String, Object> impact = queries.impact(id, caller.userId());
        return impact == null ? Problems.response(404, "No such plugin instance") : ResponseEntity.ok(impact);
    }

    @PostMapping("/plugin-instances/{id}/run")
    ResponseEntity<?> run(HttpServletRequest request, @PathVariable String id) {
        Caller caller = caller(request);
        return caller == null ? Problems.response(401, "Nobody is signed in.")
                : ActResult.answer(commands.runNow(caller, id));
    }

    @PostMapping("/plugin-instances/{id}/reparse-mirror")
    ResponseEntity<?> reparseMirror(HttpServletRequest request, @PathVariable String id) {
        Caller caller = caller(request);
        return caller == null ? Problems.response(401, "Nobody is signed in.")
                : ActResult.answer(commands.reparseMirror(caller, id));
    }

    @PostMapping("/plugin-implementations/uploads")
    ResponseEntity<?> upload(HttpServletRequest request, @RequestPart(value = "file", required = false) MultipartFile file,
            @RequestParam(required = false) String implementationId) throws java.io.IOException {
        Caller caller = caller(request);
        return caller == null ? Problems.response(401, "Nobody is signed in.")
                : ActResult.answer(packages.upload(caller, file == null ? null : file.getOriginalFilename(),
                        implementationId, file == null ? null : file.getBytes()));
    }

    @PostMapping("/plugin-implementations/uploads/{id}/install")
    ResponseEntity<?> install(HttpServletRequest request, @PathVariable String id) {
        Caller caller = caller(request);
        return caller == null ? Problems.response(401, "Nobody is signed in.")
                : ActResult.answer(packages.install(caller, id));
    }

    @GetMapping("/plugin-instances/{id}/upgrade")
    ResponseEntity<?> upgradeRead(HttpServletRequest request, @PathVariable String id) {
        Caller caller = caller(request);
        return caller == null ? Problems.response(401, "Nobody is signed in.")
                : ActResult.answer(packages.upgradeRead(caller, id));
    }

    @PostMapping("/plugin-instances/{id}/upgrade")
    ResponseEntity<?> upgrade(HttpServletRequest request, @PathVariable String id) {
        Caller caller = caller(request);
        return caller == null ? Problems.response(401, "Nobody is signed in.")
                : ActResult.answer(packages.upgrade(caller, id));
    }

    private Caller caller(HttpServletRequest request) {
        return (Caller) request.getAttribute(Caller.class.getName());
    }
}
