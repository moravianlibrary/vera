package cz.mzk.vera.plugins.jq_restriction;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import cz.mzk.vera.plugin.ConfigurationCheck;
import cz.mzk.vera.plugin.ConfigurationError;
import cz.mzk.vera.plugin.PluginContext;
import cz.mzk.vera.plugin.restriction.Restriction;
import cz.mzk.vera.plugin.restriction.RestrictionCheckAnswer;
import cz.mzk.vera.plugin.restriction.RestrictionCheckInput;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.thisptr.jackson.jq.BuiltinFunctionLoader;
import net.thisptr.jackson.jq.JsonQuery;
import net.thisptr.jackson.jq.Scope;
import net.thisptr.jackson.jq.Version;
import net.thisptr.jackson.jq.exception.JsonQueryException;

// PLG-api-kinds: Restriction; PLG-config-check.
public final class JqRestriction implements Restriction, ConfigurationCheck {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Version JQ_VERSION = Version.valueOf("1.6");
    private static final Scope ROOT_SCOPE = rootScope();
    private static final int QUERY_CACHE_SIZE = 128;
    private static final Map<String, JsonQuery> QUERIES = new LinkedHashMap<>(QUERY_CACHE_SIZE, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, JsonQuery> eldest) {
            return size() > QUERY_CACHE_SIZE;
        }
    };

    @Override
    public RestrictionCheckAnswer check(PluginContext context, RestrictionCheckInput input) {
        try {
            Scope scope = Scope.newChildScope(ROOT_SCOPE);
            JsonQuery query = query(context.configuration().get("condition"));
            List<JsonNode> results = new ArrayList<>();
            query.apply(scope, jsonInput(input), results::add);
            if (results.stream().noneMatch(value -> value.isBoolean() && value.booleanValue())) {
                return new RestrictionCheckAnswer(List.of());
            }
            String rule = context.configuration().getOrDefault("rule", "jq");
            return new RestrictionCheckAnswer(List.of(new RestrictionCheckAnswer.Finding(rule, true, null,
                    texts(context.configuration(), "internal_text"), texts(context.configuration(), "public_text"))));
        } catch (JsonQueryException | IllegalArgumentException exception) {
            throw new IllegalStateException("Could not evaluate restriction condition", exception);
        }
    }

    @Override
    public List<ConfigurationError> check(Map<String, String> configuration) {
        try {
            query(configuration.get("condition"));
            return List.of();
        } catch (JsonQueryException | IllegalArgumentException | NullPointerException exception) {
            return List.of(new ConfigurationError("condition", Map.of(
                    "en", "Not a jq expression VERA can read", "cs", "Tomuto výrazu jq VERA nerozumí")));
        }
    }

    private static synchronized JsonQuery query(String expression) throws JsonQueryException {
        JsonQuery compiled = QUERIES.get(expression);
        if (compiled == null) {
            compiled = JsonQuery.compile(expression, JQ_VERSION);
            QUERIES.put(expression, compiled);
        }
        return compiled;
    }

    private static Scope rootScope() {
        Scope scope = Scope.newEmptyScope();
        BuiltinFunctionLoader.getInstance().loadFunctions(JQ_VERSION, scope);
        return scope;
    }

    private JsonNode jsonInput(RestrictionCheckInput input) {
        Map<String, Object> properties = new LinkedHashMap<>();
        input.properties().forEach(value -> properties.put(value.key(), value.value()));
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("document", input.record());
        root.put("properties", properties);
        return JSON.valueToTree(root);
    }

    private Map<String, String> texts(Map<String, String> configuration, String prefix) {
        Map<String, String> result = new LinkedHashMap<>();
        for (String language : List.of("cs", "en")) {
            String value = configuration.get(prefix + "_" + language);
            if (value != null && !value.isBlank()) result.put(language, value);
        }
        return result;
    }
}
