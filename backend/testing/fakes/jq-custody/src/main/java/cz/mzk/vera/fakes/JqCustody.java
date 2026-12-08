package cz.mzk.vera.fakes;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import cz.mzk.vera.plugin.PluginContext;
import cz.mzk.vera.plugin.ConfigurationCheck;
import cz.mzk.vera.plugin.ConfigurationError;
import cz.mzk.vera.plugin.custody.Custody;
import cz.mzk.vera.plugin.custody.PlaceAnswer;
import cz.mzk.vera.plugin.custody.PlaceInput;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.thisptr.jackson.jq.BuiltinFunctionLoader;
import net.thisptr.jackson.jq.JsonQuery;
import net.thisptr.jackson.jq.Scope;
import net.thisptr.jackson.jq.Version;

// BK3d; PLG-api-kinds: Custody.
public final class JqCustody implements Custody, ConfigurationCheck {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Version JQ = Version.valueOf("1.6");

    @Override
    public List<ConfigurationError> check(Map<String, String> configuration) {
        try {
            JsonQuery.compile(configuration.get("expr"), JQ);
            return List.of();
        } catch (Exception exception) {
            return List.of(new ConfigurationError("expr", Map.of(
                    "en", "Not a jq expression VERA can read", "cs", "Tomuto výrazu jq VERA nerozumí")));
        }
    }

    @Override
    public PlaceAnswer place(PluginContext context, PlaceInput input) {
        if (!context.instanceId().equals("cz.mzk.vera.jq-custody")) {
            Map<String, List<String>> fields = Wire.fields();
            Wire.put(fields, "requestId", input.request().id());
            Wire.put(fields, "baseId", input.request().id().replaceFirst("\\.\\d+$", ""));
            Wire.put(fields, "projectId", input.request().projectId());
            Wire.put(fields, "documentType", input.document().type());
            Wire.put(fields, "catalogId", input.document().catalogId());
            Map<String, List<String>> answer = Wire.send(context, "place", fields);
            return new PlaceAnswer(Wire.all(answer, "custody"));
        }
        try {
            Scope scope = Scope.newEmptyScope();
            BuiltinFunctionLoader.getInstance().loadFunctions(JQ, scope);
            JsonQuery query = JsonQuery.compile(context.configuration().get("expr"), JQ);
            List<JsonNode> results = new ArrayList<>();
            query.apply(scope, JSON.valueToTree(inputMap(input)), results::add);
            return new PlaceAnswer(results.stream().anyMatch(value -> value.isBoolean() && value.booleanValue())
                    ? List.of(input.custodyId()) : List.of());
        } catch (Exception exception) {
            throw new IllegalArgumentException("Could not evaluate jq expression", exception);
        }
    }

    private Map<String, Object> inputMap(PlaceInput input) {
        Map<String, Object> request = new LinkedHashMap<>();
        var r = input.request();
        request.put("id", r.id()); request.put("documentId", r.documentId());
        request.put("requesterId", r.requesterId()); request.put("at", r.at() == null ? null : r.at().toString());
        request.put("reason", r.reason()); request.put("batchId", r.batchId()); request.put("projectId", r.projectId());
        request.put("projectName", r.projectName()); request.put("project", r.projectName());
        request.put("checkedAt", r.checkedAt() == null ? null : r.checkedAt().toString()); request.put("decision", r.decision());
        var d = input.document();
        Map<String, Object> document = new LinkedHashMap<>();
        document.put("id", d.id()); document.put("catalogId", d.catalogId()); document.put("unit", d.unit());
        document.put("title", d.title()); document.put("type", d.type()); document.put("shelfMark", d.shelfMark());
        document.put("pageSources", d.pageSources()); document.put("registryRecords", d.registryRecords()); document.put("properties", d.properties());
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("request", request); root.put("document", document); root.put("record", null);
        return root;
    }
}
