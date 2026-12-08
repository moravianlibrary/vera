package cz.mzk.vera.pluginhost;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.CodeSigner;
import java.security.MessageDigest;
import java.security.cert.Certificate;
import java.security.cert.CertificateEncodingException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.Collection;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarInputStream;
import javax.naming.InvalidNameException;
import javax.naming.ldap.LdapName;
import javax.naming.ldap.Rdn;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

// B6 Signed; PLG-upload: verify every package payload entry against deployment trust.
@Component
public class PluginSignatures {
    private static final Logger LOGGER = LoggerFactory.getLogger(PluginSignatures.class);
    // Fingerprint of test-plugin-cert.pem; local test signing must be opted into explicitly.
    private static final String TEST_CERTIFICATE_FINGERPRINT = "5C3B245C0E1BA8DC0F5F81608FA22EEEF9D7CB68E34F571A8974289B3254CB36";
    private static boolean missingEmbeddedWarningLogged;
    private final Set<String> trusted;

    public PluginSignatures(@Value("${vera.plugins.trusted-certificates:}") String bundle,
            @Value("${vera.plugins.allow-test-key:false}") boolean allowTestKey) {
        trusted = new HashSet<>();
        try (InputStream embedded = PluginSignatures.class.getResourceAsStream("shipped-plugin-signer.pem")) {
            if (embedded == null) {
                synchronized (PluginSignatures.class) {
                    if (!missingEmbeddedWarningLogged) {
                        LOGGER.warn("Shipped plugin signer certificate is missing; using configured trust only.");
                        missingEmbeddedWarningLogged = true;
                    }
                }
            } else {
                addCertificates(embedded);
            }
        } catch (Exception exception) {
            throw new IllegalStateException("Could not read shipped plugin signer certificate.", exception);
        }
        if (bundle != null && !bundle.isBlank()) {
            try (InputStream stream = bundle.startsWith("classpath:")
                    ? PluginSignatures.class.getClassLoader().getResourceAsStream(bundle.substring(10))
                    : Files.newInputStream(Path.of(bundle))) {
                if (stream == null) {
                    throw new IllegalStateException("Could not find trusted plugin certificate bundle.");
                }
                addCertificates(stream);
            } catch (Exception exception) {
                throw new IllegalStateException("Could not read trusted plugin certificates.", exception);
            }
        }
        boolean testKeyTrusted = trusted.stream().anyMatch(PluginSignatures::isTestCertificate);
        if (testKeyTrusted && !allowTestKey) {
            throw new IllegalStateException("The VERA test plugin key is trusted. Set VERA_PLUGIN_ALLOW_TEST_KEY=true only for testing.");
        }
        if (testKeyTrusted) {
            LOGGER.warn("Test-signed plugins are trusted because VERA_PLUGIN_ALLOW_TEST_KEY=true.");
        }
    }

    private void addCertificates(InputStream stream) throws Exception {
        CertificateFactory factory = CertificateFactory.getInstance("X.509");
        Collection<? extends Certificate> certificates = factory.generateCertificates(stream);
        for (Certificate certificate : certificates) {
            trusted.add(HexFormat.of().formatHex(certificate.getEncoded()));
        }
    }

    private static boolean isTestCertificate(String encoded) {
        try {
            X509Certificate certificate = (X509Certificate) CertificateFactory.getInstance("X.509")
                    .generateCertificate(new ByteArrayInputStream(HexFormat.of().parseHex(encoded)));
            return HexFormat.of().withUpperCase().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(certificate.getEncoded()))
                    .equals(TEST_CERTIFICATE_FINGERPRINT);
        } catch (Exception exception) {
            throw new IllegalStateException("Could not fingerprint trusted plugin certificate.", exception);
        }
    }

    public String verify(byte[] bytes) {
        X509Certificate signer = null;
        try (JarInputStream jar = new JarInputStream(new ByteArrayInputStream(bytes), true)) {
            JarEntry entry;
            while ((entry = jar.getNextJarEntry()) != null) {
                jar.readAllBytes();
                if (entry.isDirectory() || signatureMetadata(entry.getName())) {
                    continue;
                }
                CodeSigner[] signers = entry.getCodeSigners();
                if (signers == null || signers.length != 1) {
                    throw new SecurityException("Every plugin package entry must have one trusted signer.");
                }
                X509Certificate certificate = (X509Certificate) signers[0].getSignerCertPath()
                        .getCertificates().getFirst();
                if (!trusted.contains(HexFormat.of().formatHex(certificate.getEncoded()))
                        || signer != null && !signer.equals(certificate)) {
                    throw new SecurityException("Every plugin package entry must have the same trusted signer.");
                }
                signer = certificate;
            }
        } catch (IOException | CertificateEncodingException exception) {
            throw new SecurityException("Could not verify plugin package signature.", exception);
        }
        if (signer == null) {
            throw new UnsignedPluginPackageException();
        }
        String subject = signer.getSubjectX500Principal().getName();
        try {
            for (Rdn name : new LdapName(subject).getRdns()) {
                if (name.getType().equalsIgnoreCase("CN")) {
                    return name.getValue().toString();
                }
            }
        } catch (InvalidNameException exception) {
            throw new SecurityException("Could not read plugin signer subject.", exception);
        }
        return subject;
    }

    public static final class UnsignedPluginPackageException extends SecurityException {
        private static final long serialVersionUID = 1L;

        public UnsignedPluginPackageException() {
            super("Plugin package has no signed entries.");
        }
    }

    private boolean signatureMetadata(String name) {
        String upper = name.toUpperCase(Locale.ROOT);
        return upper.equals("META-INF/MANIFEST.MF") || upper.startsWith("META-INF/")
                && (upper.endsWith(".SF") || upper.endsWith(".RSA") || upper.endsWith(".DSA")
                        || upper.endsWith(".EC"));
    }
}
