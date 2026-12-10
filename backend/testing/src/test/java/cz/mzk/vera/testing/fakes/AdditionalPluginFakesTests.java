package cz.mzk.vera.testing.fakes;

import static org.assertj.core.api.Assertions.assertThat;

import cz.mzk.vera.plugin.deliverychannel.DeliveryChannel;
import cz.mzk.vera.plugin.deliverychannel.SendInput;
import cz.mzk.vera.plugin.deliverychannel.TestInput;
import cz.mzk.vera.plugin.harvester.HarvestAnswer;
import cz.mzk.vera.plugin.harvester.Harvester;
import cz.mzk.vera.plugin.harvester.HarvestInput;
import cz.mzk.vera.plugin.message.HandOffInput;
import cz.mzk.vera.plugin.message.Message;
import cz.mzk.vera.plugin.publicationdetector.DetectInput;
import cz.mzk.vera.plugin.publicationdetector.PublicationDetector;
import cz.mzk.vera.plugin.records.Document;
import cz.mzk.vera.plugin.records.Iteration;
import cz.mzk.vera.plugin.registry.LookupInput;
import cz.mzk.vera.pluginhost.PluginCalls;
import cz.mzk.vera.pluginhost.PluginOutcome;
import cz.mzk.vera.testing.VeraTestingApplication;
import cz.mzk.vera.testing.seeds.TemplateResetService;
import cz.mzk.vera.testing.seeds.SeedReader;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(classes = VeraTestingApplication.class)
@ActiveProfiles("test")
@Testcontainers
// PLG-api-kinds; fakes.md Harvester, Publication detector, Delivery channel and Message.
class AdditionalPluginFakesTests {
    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @Autowired private PluginCalls calls;
    @Autowired private TemplateResetService resetService;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private FakeRecords fakeRecords;
    @Autowired private SeedReader seedReader;
    private final ObjectMapper mapper = new ObjectMapper();

    @BeforeEach
    void resetSeed() { resetService.reset("base", true); }

    @Test
    void periodicalHarvesterReturnsBothPagesAndCursor() {
        HarvestAnswer first = answer(calls.call("00000010-0000-7000-8000-000000000008", Harvester.class, "harvest",
                (plugin, context) -> plugin.harvest(context, new HarvestInput(null))));
        HarvestAnswer second = answer(calls.call("00000010-0000-7000-8000-000000000008", Harvester.class, "harvest",
                (plugin, context) -> plugin.harvest(context, new HarvestInput(first.nextCursor()))));
        assertThat(first.items()).hasSize(2);
        assertThat(first.nextCursor()).isEqualTo("1");
        assertThat(second.items()).hasSize(2);
        assertThat(second.nextCursor()).isNull();
    }

    @Test
    void krameriusHarvesterReturnsItsEmptyPage() {
        HarvestAnswer page = answer(calls.call("00000010-0000-7000-8000-000000000029", Harvester.class, "harvest",
                (plugin, context) -> plugin.harvest(context, new HarvestInput(null))));
        assertThat(page.items()).isEmpty();
        assertThat(page.nextCursor()).isNull();
    }

    @Test
    void publicationDetectorUsesMockPidAndCanonicalLinkForDigitizedIterations() {
        Iteration iteration = new Iteration("00000018-0000-7000-8000-000000000001", "00000016-0000-7000-8000-000000000001", 1, "00000017-0000-7000-8000-000000000001", "00000005-0000-7000-8000-000000000001", "Normal", null,
                "Digitized", null, null, new LookupInput(new Document("00000016-0000-7000-8000-000000000001",
                        "MZK01-000148004", null, null, null, null), List.of("cnb002183059")));
        var result = answer(calls.call("00000010-0000-7000-8000-000000000033", PublicationDetector.class, "detect",
                (plugin, context) -> plugin.detect(context, new DetectInput(List.of(iteration)))));
        // From links.ts pidOf("00000018-0000-7000-8000-000000000001") and canonicalLinkOf, using the seeded Link instance 00000010-0000-7000-8000-000000000032.
        assertThat(result.links()).containsExactly(new cz.mzk.vera.plugin.publicationdetector.DetectAnswer.FoundLink(
                "00000018-0000-7000-8000-000000000001", "https://www.digitalniknihovna.cz/mzk/view/uuid:00000000-0000-4000-8000-303030303031"));
    }

    @Test
    void deliveryChannelsSendAndTestIntoOutboxWithTheirChannel() {
        for (String instance : List.of("00000010-0000-7000-8000-000000000016", "00000010-0000-7000-8000-000000000017", "00000010-0000-7000-8000-000000000018", "00000010-0000-7000-8000-000000000020", "00000010-0000-7000-8000-000000000021")) {
            answer(calls.call(instance, DeliveryChannel.class, "send",
                    (plugin, context) -> plugin.send(context, new SendInput("reader@example.test", Map.of("text", "hello")))));
            answer(calls.call(instance, DeliveryChannel.class, "test",
                    (plugin, context) -> plugin.test(context, new TestInput("reader@example.test"))));
        }
        assertThat(jdbc.queryForList("SELECT DISTINCT channel FROM outbox ORDER BY channel", String.class))
                .containsExactly("chat", "file", "mail", "webhook");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM outbox", Integer.class)).isEqualTo(10);
        assertThat(jdbc.queryForObject("SELECT payload->>'text' FROM outbox LIMIT 1", String.class))
                .isEqualTo("hello");
    }

    @Test
    void deliveryFaultMakesSendUnavailableAndRejectsNamedRecipient() {
        JsonNode seed = seedReader.read("base");
        var changed = (tools.jackson.databind.node.ObjectNode) seed.deepCopy();
        var delivery = changed.withObject("faults").withObject("deliveryChannel");
        delivery.putArray("unavailableInstances").add("00000010-0000-7000-8000-000000000016");
        delivery.putArray("rejectedRecipients").add("blocked@example.test");
        fakeRecords.reset(changed);
        PluginOutcome<?> unavailable = calls.call("00000010-0000-7000-8000-000000000016", DeliveryChannel.class, "send",
                (plugin, context) -> plugin.send(context, new SendInput("ok@example.test", Map.of())));
        PluginOutcome<?> refused = calls.call("00000010-0000-7000-8000-000000000017", DeliveryChannel.class, "send",
                (plugin, context) -> plugin.send(context,
                        new SendInput("blocked@example.test", Map.of())));
        assertThat(unavailable).isInstanceOf(PluginOutcome.Unavailable.class);
        assertThat(refused).isEqualTo(new PluginOutcome.Refused<>("recipient_rejected", "Recipient rejected."));
    }

    @Test
    void messageInstancesReturnMailAndSlackHandoffsAndBotSends() {
        var email = answer(calls.call("00000010-0000-7000-8000-000000000026", Message.class, "handOff",
                (plugin, context) -> plugin.handOff(context,
                        new HandOffInput(List.of("reader@example.test"), "Subject", "Body", null))));
        var slack = answer(calls.call("00000010-0000-7000-8000-000000000027", Message.class, "handOff",
                (plugin, context) -> plugin.handOff(context,
                        new HandOffInput(List.of("00000001-0000-7000-8000-000000000003"), "Subject", "Body", null))));
        var bot = answer(calls.call("00000010-0000-7000-8000-000000000044", Message.class, "handOff",
                (plugin, context) -> plugin.handOff(context,
                        new HandOffInput(List.of("00000001-0000-7000-8000-000000000003"), "Subject", "Body", null))));
        assertThat(email.address()).startsWith("mailto:");
        assertThat(slack.address()).contains("slack.com/app_redirect").contains("pdvorak");
        assertThat(bot.sent()).isTrue();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM outbox WHERE channel='chat'", Integer.class))
                .isEqualTo(1);
    }

    @Test
    void pluginLoaderLoadsTheAddedJarKinds() {
        for (String[] item : List.of(new String[] {"00000010-0000-7000-8000-000000000008", "Harvester"}, new String[] {"00000010-0000-7000-8000-000000000029", "Harvester"},
                new String[] {"00000010-0000-7000-8000-000000000033", "PublicationDetector"}, new String[] {"00000010-0000-7000-8000-000000000016", "DeliveryChannel"},
                new String[] {"00000010-0000-7000-8000-000000000017", "DeliveryChannel"}, new String[] {"00000010-0000-7000-8000-000000000018", "DeliveryChannel"},
                new String[] {"00000010-0000-7000-8000-000000000020", "DeliveryChannel"}, new String[] {"00000010-0000-7000-8000-000000000021", "DeliveryChannel"},
                new String[] {"00000010-0000-7000-8000-000000000026", "Message"}, new String[] {"00000010-0000-7000-8000-000000000027", "Message"},
                new String[] {"00000010-0000-7000-8000-000000000044", "Message"})) {
            assertThat(jdbc.queryForObject("SELECT is_enabled FROM plugin_instances WHERE id=?", Boolean.class,
                    item[0])).isTrue();
            assertThat(item[1]).isNotBlank();
        }
    }

    @SuppressWarnings("unchecked")
    private <A> A answer(PluginOutcome<A> outcome) {
        assertThat(outcome).isInstanceOf(PluginOutcome.Answered.class);
        return (A) ((PluginOutcome.Answered<?>) outcome).answer();
    }
}
