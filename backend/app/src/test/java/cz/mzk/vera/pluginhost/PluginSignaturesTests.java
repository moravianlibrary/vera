package cz.mzk.vera.pluginhost;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PluginSignaturesTests {
    private static final Path TEST_CERTIFICATE = Path.of("../testing/src/main/resources/test-plugin-cert.pem");
    // A shipped package, signed by the build's key: the test key unless VERA_PLUGIN_KEYSTORE is set.
    private static final Path PACKAGES = Path.of("../plugins/build/packages");

    @Test
    void embeddedCertificateTrustsShippedPackageWithEmptyBundle() throws Exception {
        assertThat(new PluginSignatures("", true).verify(Files.readAllBytes(shippedPackage())))
                .isNotBlank();
    }

    @Test
    void configuredBundleAddsToEmbeddedTrust() throws Exception {
        assertThat(new PluginSignatures(TEST_CERTIFICATE.toAbsolutePath().toString(), true)
                .verify(Files.readAllBytes(shippedPackage()))).isNotBlank();
    }

    @Test
    void refusesAPackageSignedByAnUntrustedKey(@TempDir Path directory) throws Exception {
        Path keystore = directory.resolve("other.p12");
        Path jar = directory.resolve("other.jar");
        Files.copy(shippedPackage(), jar);
        run("keytool", "-genkeypair", "-alias", "other", "-keyalg", "RSA", "-keysize", "2048",
                "-dname", "CN=Someone else", "-storetype", "PKCS12", "-keystore", keystore.toString(),
                "-storepass", "changeit", "-validity", "1");
        run("jarsigner", "-keystore", keystore.toString(), "-storetype", "PKCS12", "-storepass", "changeit",
                "-signedjar", jar.toString(), unsigned(jar, directory).toString(), "other");
        assertThatThrownBy(() -> new PluginSignatures("", true).verify(Files.readAllBytes(jar)))
                .isInstanceOf(SecurityException.class);
    }

    @Test
    void refusesTestCertificateWithoutOptIn() {
        assertThatThrownBy(() -> new PluginSignatures(TEST_CERTIFICATE.toAbsolutePath().toString(), false))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("test plugin key")
                .hasMessageContaining("VERA_PLUGIN_ALLOW_TEST_KEY");
    }

    @Test
    void allowsTestCertificateWithOptIn() {
        assertThat(new PluginSignatures(TEST_CERTIFICATE.toAbsolutePath().toString(), true)).isNotNull();
    }

    private static Path shippedPackage() throws Exception {
        try (Stream<Path> files = Files.list(PACKAGES)) {
            return files.filter(file -> file.toString().endsWith(".jar")).sorted().findFirst().orElseThrow();
        }
    }

    // The shipped package without its signature files, so the other key is its only signer.
    private static Path unsigned(Path jar, Path directory) throws Exception {
        Path copy = directory.resolve("unsigned.jar");
        try (var in = new ZipInputStream(Files.newInputStream(jar));
                var out = new ZipOutputStream(Files.newOutputStream(copy))) {
            ZipEntry entry;
            while ((entry = in.getNextEntry()) != null) {
                String name = entry.getName().toUpperCase(Locale.ROOT);
                if (name.startsWith("META-INF/") && (name.endsWith(".SF") || name.endsWith(".RSA")
                        || name.endsWith(".EC") || name.endsWith(".DSA"))) {
                    continue;
                }
                out.putNextEntry(new ZipEntry(entry.getName()));
                in.transferTo(out);
                out.closeEntry();
            }
        }
        return copy;
    }

    private static void run(String tool, String... arguments) throws Exception {
        Path binary = Path.of(System.getProperty("java.home"), "bin", tool);
        Process process = new ProcessBuilder(Stream.concat(Stream.of(binary.toString()), List.of(arguments).stream())
                .toList()).redirectErrorStream(true).start();
        String output = new String(process.getInputStream().readAllBytes());
        assertThat(process.waitFor()).as(output).isZero();
    }
}
