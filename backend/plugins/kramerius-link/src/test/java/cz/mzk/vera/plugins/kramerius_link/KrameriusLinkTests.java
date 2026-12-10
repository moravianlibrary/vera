package cz.mzk.vera.plugins.kramerius_link;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import cz.mzk.vera.plugin.LocalPasswords;
import cz.mzk.vera.plugin.PluginContext;
import cz.mzk.vera.plugin.PluginHttp;
import cz.mzk.vera.plugin.link.CanonicalAnswer;
import cz.mzk.vera.plugin.link.CanonicalInput;
import cz.mzk.vera.plugin.link.LinkRefused;
import cz.mzk.vera.kramerius_link.KrameriusLink;
import java.time.Clock;
import java.util.Map;
import org.junit.jupiter.api.Test;

class KrameriusLinkTests {
    private static final String BASE = "https://digitalniknihovna.cz/mzk";
    private static final String PID = "uuid:090df7f9-7e4c-11e1-a68c-0050569d679d";

    @Test
    void canonicalizesPidAndViewerAddressesToOneViewerForm() {
        KrameriusLink link = new KrameriusLink();
        assertEquals(new CanonicalAnswer(BASE + "/view/" + PID, "Kramerius"),
                link.canonical(context(), new CanonicalInput(PID)));
        assertEquals(new CanonicalAnswer(BASE + "/view/" + PID, "Kramerius"),
                link.canonical(context(), new CanonicalInput(BASE + "/uuid/" + PID)));
        assertEquals(new CanonicalAnswer(BASE + "/view/" + PID, "Kramerius"),
                link.canonical(context(), new CanonicalInput(BASE + "/view/" + PID)));
    }

    @Test
    void refusesAnAddressFromAnotherRegistryAndMalformedInput() {
        KrameriusLink link = new KrameriusLink();
        LinkRefused other = assertThrows(LinkRefused.class,
                () -> link.canonical(context(), new CanonicalInput("https://other.example/view/" + PID)));
        assertEquals("not_this_registry", other.code());
        LinkRefused malformed = assertThrows(LinkRefused.class,
                () -> link.canonical(context(), new CanonicalInput("not a PID")));
        assertEquals("malformed", malformed.code());
    }

    private PluginContext context() {
        return new PluginContext() {
            @Override public String instanceId() { return "test"; }
            @Override public Map<String, String> configuration() { return Map.of("base_url", BASE); }
            @Override public Map<String, String> secrets() { return Map.of(); }
            @Override public PluginHttp http() { throw new AssertionError("Link must not call HTTP"); }
            @Override public System.Logger logger() { return System.getLogger("test"); }
            @Override public Clock clock() { return Clock.systemUTC(); }
            @Override public LocalPasswords localPasswords() { return null; }
        };
    }
}
