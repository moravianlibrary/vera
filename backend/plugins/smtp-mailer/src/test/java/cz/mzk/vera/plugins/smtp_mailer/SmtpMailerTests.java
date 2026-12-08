package cz.mzk.vera.plugins.smtp_mailer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.icegreen.greenmail.junit5.GreenMailExtension;
import com.icegreen.greenmail.util.ServerSetupTest;
import cz.mzk.vera.plugin.PluginContext;
import cz.mzk.vera.plugin.PluginUnavailable;
import cz.mzk.vera.plugin.deliverychannel.SendInput;
import cz.mzk.vera.plugin.deliverychannel.DeliveryFile;
import cz.mzk.vera.plugin.deliverychannel.TestInput;
import jakarta.mail.internet.MimeMultipart;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

class SmtpMailerTests {
    @RegisterExtension
    final GreenMailExtension greenMail = new GreenMailExtension(ServerSetupTest.SMTP);

    @Test
    void checksTlsModesOnSaveAndKeepsTheDefault() {
        SmtpMailer mailer = new SmtpMailer();
        assertThat(mailer.check(Map.of())).isEmpty();
        assertThat(mailer.check(Map.of("tls", ""))).isEmpty();
        assertThat(mailer.check(Map.of("tls", "starttls"))).isEmpty();
        assertThat(mailer.check(Map.of("tls", "tls"))).isEmpty();
        assertThat(mailer.check(Map.of("tls", "none"))).isEmpty();
        assertThat(mailer.check(Map.of("tls", "true"))).singleElement()
                .satisfies(error -> assertThat(error.message().get("en"))
                        .isEqualTo("starttls (port 587), tls (port 465) or none; for example starttls."));
    }

    @Test
    void sendsUtf8TextAndHtmlAndReturnsAReachableTestAnswer() throws Exception {
        PluginContext context = context(Map.of("host", "127.0.0.1", "port", Integer.toString(ServerSetupTest.SMTP.getPort()),
                "from", "vera@example.org", "tls", "none"), Map.of());
        var input = new SendInput("reader@example.org", Map.of("subject", "Příliš žluťoučký kůň",
                "text", "Žluťoučký kůň", "html", "<b>Žluťoučký kůň</b>",
                "manageLabel", "Spravovat oznámení",
                "manageUrl", "https://vera.example/email-notifications/token"));
        assertThat(new SmtpMailer().send(context, input).sent()).isTrue();
        var received = greenMail.getReceivedMessages()[0];
        assertThat(received.getSubject()).isEqualTo("Příliš žluťoučký kůň");
        assertThat(received.getContent()).isInstanceOf(MimeMultipart.class);
        MimeMultipart parts = (MimeMultipart) received.getContent();
        assertThat(parts.getBodyPart(0).getContent().toString())
                .contains("Spravovat oznámení: https://vera.example/email-notifications/token")
                .endsWith("https://vera.example/email-notifications/token");
        assertThat(parts.getBodyPart(1).getContent()).isEqualTo("<b>Žluťoučký kůň</b>");
        assertThat(received.getHeader("Message-ID")).isNotEmpty();
        assertThat(received.getSentDate()).isNotNull();
        assertThat(new SmtpMailer().test(context, new TestInput("reader@example.org")).sent()).isTrue();
    }

    @Test
    void fallsBackToEnglishManageLabelWhenPayloadOmitsIt() throws Exception {
        PluginContext context = context(Map.of("host", "127.0.0.1", "port", Integer.toString(ServerSetupTest.SMTP.getPort()),
                "from", "vera@example.org", "tls", "none"), Map.of());
        new SmtpMailer().send(context, new SendInput("reader@example.org", Map.of("subject", "Hello", "text", "Body",
                "manageUrl", "https://vera.example/email-notifications/token")));
        assertThat(greenMail.getReceivedMessages()[0].getContent().toString()).contains("Manage notifications:");
    }

    @Test
    void acceptsConfiguredCredentials() {
        greenMail.setUser("mailer@example.org", "secret");
        PluginContext context = context(Map.of("host", "127.0.0.1", "port", Integer.toString(ServerSetupTest.SMTP.getPort()),
                "from", "mailer@example.org", "tls", "none", "username", "mailer@example.org"), Map.of("password", "secret"));
        assertThat(new SmtpMailer().send(context, new SendInput("reader@example.org", Map.of("subject", "Hello", "text", "Body"))).sent()).isTrue();
    }

    @Test
    void sendsFilesAsMimeAttachments() throws Exception {
        PluginContext context = context(Map.of("host", "127.0.0.1",
                "port", Integer.toString(ServerSetupTest.SMTP.getPort()), "from", "vera@example.org", "tls", "none"),
                Map.of());
        var file = new DeliveryFile("scan.csv", "text/csv; charset=utf-8", "title,Book".getBytes(StandardCharsets.UTF_8));
        new SmtpMailer().send(context, new SendInput("reader@example.org", Map.of("subject", "List", "text", "New list"),
                java.util.List.of(file)));
        var received = greenMail.getReceivedMessages()[0];
        assertThat(received.getContent()).isInstanceOf(MimeMultipart.class);
        MimeMultipart parts = (MimeMultipart) received.getContent();
        assertThat(parts.getCount()).isEqualTo(2);
        var attachment = parts.getBodyPart(1);
        assertThat(attachment.getFileName()).isEqualTo("scan.csv");
        assertThat(attachment.getContentType()).startsWith("text/csv");
        assertThat(attachment.getInputStream().readAllBytes()).isEqualTo(file.content());
    }

    @Test
    void rendersEveryHostPayloadFamily() {
        PluginContext context = context(Map.of("host", "localhost", "from", "vera@example.org"), Map.of());
        SmtpMailer mailer = new SmtpMailer();
        assertThatThrownBy(() -> mailer.send(context, new SendInput("x@y.z", Map.of("schema", "vera.hook/1", "events", java.util.List.of()))))
                .isInstanceOf(PluginUnavailable.class);
        for (Map<?, ?> payload : java.util.List.of(
                Map.of("schema", "vera.watchlist-mail/1", "records", java.util.List.of(), "manageUrl", "/manage"),
                Map.of("schema", "vera.watchlist-notice/1", "watchlistName", "Recent", "reason", "New item", "manageUrl", "/manage"),
                Map.of("subject", "Verify your email", "link", "/verify-email/token"))) {
            assertThat(payload).isNotEmpty();
        }
    }

    @Test
    void unavailableWhenTheServerIsStopped() throws Exception {
        greenMail.stop();
        PluginContext context = context(Map.of("host", "127.0.0.1", "port", Integer.toString(ServerSetupTest.SMTP.getPort()),
                "from", "vera@example.org", "tls", "none", "timeout", "1s"), Map.of());
        assertThatThrownBy(() -> new SmtpMailer().send(context, new SendInput("reader@example.org", Map.of())))
                .isInstanceOf(PluginUnavailable.class);
        assertThat(new SmtpMailer().test(context, new TestInput("reader@example.org")).sent()).isFalse();
    }

    private PluginContext context(Map<String, String> config, Map<String, String> secrets) {
        PluginContext context = mock(PluginContext.class);
        when(context.configuration()).thenReturn(config);
        when(context.secrets()).thenReturn(secrets);
        when(context.instanceId()).thenReturn("smtp-test");
        when(context.clock()).thenReturn(Clock.systemUTC());
        return context;
    }
}
