package cz.mzk.vera.watchlists;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;

class RealPushSenderTests {
    private static final Base64.Encoder URL = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder URL_DECODER = Base64.getUrlDecoder();

    @Test
    void signsVapidEncryptsPayloadAndUsesWebPushHeaders() throws Exception {
        KeyPair vapid = ecKeyPair();
        KeyPair browser = ecKeyPair();
        byte[] auth = new byte[16];
        new java.security.SecureRandom().nextBytes(auth);
        String payload = "{\"title\":\"VERA\",\"body\":\"Test notification\",\"url\":\"/preferences/notifications\"}";
        AtomicReference<Map<String, String>> headers = new AtomicReference<>();
        AtomicReference<byte[]> body = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/push", exchange -> {
            headers.set(Map.of(
                    "authorization", exchange.getRequestHeaders().getFirst("Authorization"),
                    "content-encoding", exchange.getRequestHeaders().getFirst("Content-Encoding"),
                    "ttl", exchange.getRequestHeaders().getFirst("TTL")));
            body.set(exchange.getRequestBody().readAllBytes());
            exchange.sendResponseHeaders(201, -1);
            exchange.close();
        });
        server.start();
        try {
            String origin = "http://127.0.0.1:" + server.getAddress().getPort();
            int status = new RealPushSender(encodedPublic(vapid), encodedPrivate(vapid), "mailto:test@example.org")
                    .send(origin + "/push", URL.encodeToString(rawPublic(browser)), URL.encodeToString(auth), payload);

            assertThat(status).isEqualTo(201);
            assertThat(headers.get()).containsEntry("content-encoding", "aes128gcm").containsEntry("ttl", "60");
            String authorization = headers.get().get("authorization");
            assertThat(authorization).startsWith("vapid t=").contains(", k=" + encodedPublic(vapid));
            String jwt = authorization.substring("vapid t=".length(), authorization.indexOf(", k="));
            String[] parts = jwt.split("\\.");
            assertThat(new String(URL_DECODER.decode(parts[0]), StandardCharsets.UTF_8)).contains("ES256");
            String claims = new String(URL_DECODER.decode(parts[1]), StandardCharsets.UTF_8);
            // web-push-java names the origin without its port; push services are on the default
            // port, where the two are the same, and only this local endpoint has one.
            assertThat(claims).contains("\"aud\":\"" + origin.replaceFirst(":\\d+$", "") + "\"")
                    .contains("\"sub\":\"mailto:test@example.org\"");
            long expires = Long.parseLong(claims.replaceAll(".*\\\"exp\\\":([0-9]+).*", "$1"));
            assertThat(expires).isGreaterThan(Instant.now().getEpochSecond());
            verifyJwt(parts, vapid.getPublic());
            assertThat(new String(decrypt(body.get(), browser, auth), StandardCharsets.UTF_8)).isEqualTo(payload);
        } finally {
            server.stop(0);
        }
    }

    private static KeyPair ecKeyPair() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new ECGenParameterSpec("secp256r1"));
        return generator.generateKeyPair();
    }

    private static byte[] rawPublic(KeyPair pair) {
        ECPublicKey key = (ECPublicKey) pair.getPublic();
        return concat(new byte[] {4}, fixed(key.getW().getAffineX(), 32), fixed(key.getW().getAffineY(), 32));
    }

    private static String encodedPublic(KeyPair pair) { return URL.encodeToString(rawPublic(pair)); }

    private static String encodedPrivate(KeyPair pair) {
        return URL.encodeToString(fixed(((ECPrivateKey) pair.getPrivate()).getS(), 32));
    }

    private static byte[] decrypt(byte[] message, KeyPair browser, byte[] auth) throws Exception {
        int offset = 0;
        byte[] salt = java.util.Arrays.copyOfRange(message, offset, offset += 16);
        int recordSize = java.nio.ByteBuffer.wrap(message, offset, 4).getInt();
        offset += 4;
        int keyLength = message[offset++] & 0xff;
        byte[] senderPublic = java.util.Arrays.copyOfRange(message, offset, offset + keyLength);
        offset += keyLength;
        assertThat(recordSize).isGreaterThan(0);
        KeyPair sender = ecKeyPairFromPublic(senderPublic);
        KeyAgreement agreement = KeyAgreement.getInstance("ECDH");
        agreement.init(browser.getPrivate());
        agreement.doPhase(sender.getPublic(), true);
        byte[] shared = agreement.generateSecret();
        byte[] authPrk = hmac(auth, shared);
        byte[] keyInfo = concat("WebPush: info\0".getBytes(StandardCharsets.US_ASCII),
                rawPublic(browser), senderPublic);
        byte[] ikm = expand(authPrk, keyInfo, 32);
        byte[] prk = hmac(salt, ikm);
        byte[] cek = expand(prk, "Content-Encoding: aes128gcm\0".getBytes(StandardCharsets.US_ASCII), 16);
        byte[] nonce = expand(prk, "Content-Encoding: nonce\0".getBytes(StandardCharsets.US_ASCII), 12);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(cek, "AES"), new GCMParameterSpec(128, nonce));
        byte[] plaintext = cipher.doFinal(java.util.Arrays.copyOfRange(message, offset, message.length));
        assertThat(plaintext[plaintext.length - 1]).isEqualTo((byte) 2);
        return java.util.Arrays.copyOf(plaintext, plaintext.length - 1);
    }

    private static KeyPair ecKeyPairFromPublic(byte[] raw) throws Exception {
        var parameters = java.security.AlgorithmParameters.getInstance("EC");
        parameters.init(new ECGenParameterSpec("secp256r1"));
        var spec = parameters.getParameterSpec(java.security.spec.ECParameterSpec.class);
        var point = new java.security.spec.ECPoint(new BigInteger(1, java.util.Arrays.copyOfRange(raw, 1, 33)),
                new BigInteger(1, java.util.Arrays.copyOfRange(raw, 33, 65)));
        return new KeyPair(java.security.KeyFactory.getInstance("EC")
                .generatePublic(new java.security.spec.ECPublicKeySpec(point, spec)), null);
    }

    private static void verifyJwt(String[] parts, java.security.PublicKey key) throws Exception {
        byte[] jose = URL_DECODER.decode(parts[2]);
        Signature verifier = Signature.getInstance("SHA256withECDSAinP1363Format");
        verifier.initVerify(key);
        verifier.update((parts[0] + "." + parts[1]).getBytes(StandardCharsets.US_ASCII));
        assertThat(verifier.verify(jose)).isTrue();
    }

    private static byte[] hmac(byte[] key, byte[] value) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key, "HmacSHA256"));
        return mac.doFinal(value);
    }

    private static byte[] expand(byte[] prk, byte[] info, int length) throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] previous = new byte[0];
        for (int counter = 1; output.size() < length; counter++) {
            previous = hmac(prk, concat(previous, info, new byte[] {(byte) counter}));
            output.write(previous);
        }
        return java.util.Arrays.copyOf(output.toByteArray(), length);
    }

    private static byte[] fixed(BigInteger value, int length) {
        byte[] bytes = value.toByteArray();
        int start = bytes.length > length ? bytes.length - length : 0;
        byte[] result = new byte[length];
        System.arraycopy(bytes, start, result, length - (bytes.length - start), bytes.length - start);
        return result;
    }

    private static byte[] concat(byte[]... values) {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        for (byte[] value : values) output.writeBytes(value);
        return output.toByteArray();
    }
}
