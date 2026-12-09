package cz.mzk.vera.plugins.examples.webhook_delivery;

import cz.mzk.vera.plugin.ConfigurationCheck;
import cz.mzk.vera.plugin.ConfigurationError;
import cz.mzk.vera.plugin.PluginContext;
import cz.mzk.vera.plugin.PluginHttp;
import cz.mzk.vera.plugin.PluginUnavailable;
import cz.mzk.vera.plugin.deliverychannel.DeliveryChannel;
import cz.mzk.vera.plugin.deliverychannel.SendAnswer;
import cz.mzk.vera.plugin.deliverychannel.SendInput;
import cz.mzk.vera.plugin.deliverychannel.TestAnswer;
import cz.mzk.vera.plugin.deliverychannel.TestInput;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// PLG-api-kinds: Delivery channel; PLG-config-check.
public final class WebhookDelivery implements DeliveryChannel, ConfigurationCheck {
    @Override
    public List<ConfigurationError> check(Map<String, String> configuration) {
        String value = configuration.get("url");
        if (value == null || value.isBlank()) return invalidUrl();
        try {
            URI uri = URI.create(value);
            if ("https".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null && uri.getUserInfo() == null) {
                return List.of();
            }
        } catch (IllegalArgumentException ignored) {
            return invalidUrl();
        }
        return invalidUrl();
    }

    @Override
    public SendAnswer send(PluginContext context, SendInput input) {
        post(context, input.payload());
        return new SendAnswer(true);
    }

    @Override
    public TestAnswer test(PluginContext context, TestInput input) {
        long start = System.nanoTime();
        post(context, Map.of("schema", "vera.webhook-test/1"));
        return new TestAnswer(true, Math.max(0, (System.nanoTime() - start) / 1_000_000));
    }

    private void post(PluginContext context, Object payload) {
        String url = context.configuration().get("url");
        List<ConfigurationError> errors = check(context.configuration());
        if (!errors.isEmpty()) throw new IllegalArgumentException("Invalid webhook URL configuration");
        PluginHttp.Request request = new PluginHttp.Request("POST", URI.create(url),
                Map.of("Content-Type", List.of("application/json")), json(payload).getBytes(StandardCharsets.UTF_8));
        PluginHttp.Response response = context.http().send(request);
        if (response.status() < 200 || response.status() >= 300) {
            throw new PluginUnavailable("Webhook endpoint returned HTTP " + response.status());
        }
    }

    private List<ConfigurationError> invalidUrl() {
        return List.of(new ConfigurationError("url", Map.of(
                "en", "Enter an HTTPS URL with a hostname and no embedded credentials.",
                "cs", "Zadejte HTTPS adresu s názvem hostitele a bez vložených přihlašovacích údajů.")));
    }

    private String json(Object value) {
        if (value == null) return "null";
        if (value instanceof String text) return quote(text);
        if (value instanceof Number || value instanceof Boolean) return value.toString();
        if (value instanceof Map<?, ?> map) {
            List<String> entries = new ArrayList<>();
            map.forEach((key, item) -> entries.add(quote(String.valueOf(key)) + ":" + json(item)));
            return "{" + String.join(",", entries) + "}";
        }
        if (value instanceof Iterable<?> items) {
            List<String> entries = new ArrayList<>();
            items.forEach(item -> entries.add(json(item)));
            return "[" + String.join(",", entries) + "]";
        }
        return quote(value.toString());
    }

    private String quote(String text) {
        StringBuilder result = new StringBuilder("\"");
        for (int i = 0; i < text.length(); i++) {
            char character = text.charAt(i);
            switch (character) {
                case '"' -> result.append("\\\"");
                case '\\' -> result.append("\\\\");
                case '\b' -> result.append("\\b");
                case '\f' -> result.append("\\f");
                case '\n' -> result.append("\\n");
                case '\r' -> result.append("\\r");
                case '\t' -> result.append("\\t");
                default -> {
                    if (character < 0x20) result.append(String.format("\\u%04x", (int) character));
                    else result.append(character);
                }
            }
        }
        return result.append('"').toString();
    }
}
