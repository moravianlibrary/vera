package cz.mzk.vera.testing;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;

/**
 * Reads a replay recording against a live answer by replay's rules (replay/src/matching.ts): {@code <time>}
 * stands for any ISO instant, and a token such as {@code <U1>} or {@code <T2>} for one generated value, the
 * same wherever it recurs and different from every other token's.
 */
public final class Recorded {
    private static final Pattern TOKEN = Pattern.compile("^<[A-Z]+\\d+>$");
    private static final Pattern INSTANT = Pattern.compile("^\\d{4}-\\d\\d-\\d\\dT.*");

    private Recorded() {
    }

    /**
     * The recorded value with each token replaced by the live value it stands for, so the caller's own
     * comparison sees equal values where the recording agrees and the recorded token where it does not.
     */
    public static JsonNode resolve(JsonNode expected, JsonNode actual) {
        return resolve(expected, actual, new HashMap<>(), new HashMap<>());
    }

    private static JsonNode resolve(JsonNode expected, JsonNode actual, Map<String, JsonNode> bound,
            Map<JsonNode, String> taken) {
        if (expected.isObject()) {
            ObjectNode copy = JsonNodeFactory.instance.objectNode();
            expected.properties().forEach(entry -> copy.set(entry.getKey(),
                    resolve(entry.getValue(), actual.path(entry.getKey()), bound, taken)));
            return copy;
        }
        if (expected.isArray()) {
            ArrayNode copy = JsonNodeFactory.instance.arrayNode();
            for (int index = 0; index < expected.size(); index++) {
                copy.add(resolve(expected.get(index), actual.path(index), bound, taken));
            }
            return copy;
        }
        if (!expected.isString()) {
            return expected;
        }
        String text = expected.asString();
        if (text.equals("<time>")) {
            return actual.isString() && INSTANT.matcher(actual.asString()).matches() ? actual : expected;
        }
        if (!TOKEN.matcher(text).matches() || actual.isMissingNode() || actual.isContainer()) {
            return expected;
        }
        JsonNode value = bound.get(text);
        if (value != null) {
            return value;
        }
        if (taken.containsKey(actual)) {
            return expected;
        }
        bound.put(text, actual);
        taken.put(actual, text);
        return actual;
    }
}
