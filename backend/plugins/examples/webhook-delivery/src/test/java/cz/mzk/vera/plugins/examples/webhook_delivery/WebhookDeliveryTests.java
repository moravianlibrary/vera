package cz.mzk.vera.plugins.examples.webhook_delivery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import cz.mzk.vera.plugin.PluginContext;
import cz.mzk.vera.plugin.PluginHttp;
import cz.mzk.vera.plugin.deliverychannel.SendInput;
import java.net.URI;
import java.time.Clock;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class WebhookDeliveryTests {
    @Test
    void checksHttpsAndPostsThePayloadAsJsonThroughTheContext() {
        WebhookDelivery delivery = new WebhookDelivery();
        assertTrue(delivery.check(Map.of("url", "https://hooks.example.org/vera")).isEmpty());
        assertEquals("url", delivery.check(Map.of("url", "http://hooks.example.org/vera")).getFirst().key());

        PluginHttp http = request -> {
            assertEquals("POST", request.method());
            assertEquals(URI.create("https://hooks.example.org/vera"), request.uri());
            assertEquals("application/json", request.headers().get("Content-Type").getFirst());
            assertEquals("{\"event\":\"record.created\",\"count\":2}", new String(request.body(), StandardCharsets.UTF_8));
            return new PluginHttp.Response(204, Map.of(), new byte[0]);
        };
        PluginContext context = new TestContext(http);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("event", "record.created");
        payload.put("count", 2);
        assertTrue(delivery.send(context, new SendInput("unused", payload)).sent());
    }

    private record TestContext(PluginHttp http) implements PluginContext {
        @Override public String instanceId() { return "example"; }
        @Override public Map<String, String> configuration() { return Map.of("url", "https://hooks.example.org/vera"); }
        @Override public Map<String, String> secrets() { return Map.of(); }
        @Override public System.Logger logger() { return System.getLogger("example"); }
        @Override public Clock clock() { return Clock.systemUTC(); }
        @Override public cz.mzk.vera.plugin.LocalPasswords localPasswords() { return null; }
    }
}
