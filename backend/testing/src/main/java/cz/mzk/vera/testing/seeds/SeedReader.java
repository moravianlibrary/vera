package cz.mzk.vera.testing.seeds;

import com.networknt.schema.Error;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import cz.mzk.vera.installation.SeedExtension;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Component
public class SeedReader {
    private static final Pattern NAME = Pattern.compile("^[a-z0-9-]+$");
    private static final Pattern EMBEDDED_ID =
            Pattern.compile("(?<![A-Za-z0-9])(?:pi|pc|p|c|u|g|i|t|d|s|D|E|k)\\d+(?![A-Za-z0-9])");
    private static final Pattern LEGACY_PATH_ID = Pattern.compile("(?<=id=)L-(\\d{4})-(\\d{3})");
    private static final List<String> CHANGELOG_FILES = List.of(
            "db/changelog/db.changelog-master.yaml",
            "db/changelog/0001-people.sql",
            "db/changelog/0002-plugins.sql",
            "db/changelog/0003-sessions.sql",
            "db/changelog/0004-test-clock.sql",
            "db/changelog/0005-plugin-descriptor.sql",
            "db/changelog/0140-digitization-lists.sql",
            "db/changelog/0141-intentions-and-mixes.sql",
            "db/changelog/0210-intention-templates-and-archives.sql",
            "db/changelog/0370-watchlists.sql");
    private final ObjectMapper mapper = new ObjectMapper();
    private final Path seedDir;
    private final Path contractDir;

    @Autowired
    public SeedReader(@Value("${VERA_SEEDS_DIR}") String seedsDirectory,
            @Value("${VERA_CONTRACT_DIR}") String contractDirectory) {
        this(Path.of(seedsDirectory), Path.of(contractDirectory));
    }

    SeedReader(Path seedDir, Path contractDir) {
        this.seedDir = seedDir;
        this.contractDir = contractDir;
    }

    public JsonNode read(String name) {
        return read(name, new ArrayList<>());
    }

    public String contentHash(String name) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            hashSeed(name, new ArrayList<>(), digest);
            for (String resource : CHANGELOG_FILES) {
                digest.update(resource.getBytes(StandardCharsets.UTF_8));
                try (InputStream changelog = SeedReader.class.getClassLoader().getResourceAsStream(resource)) {
                    if (changelog == null) {
                        throw new IOException("Missing changelog resource " + resource);
                    }
                    digest.update(changelog.readAllBytes());
                }
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (IOException | NoSuchAlgorithmException exception) {
            throw new IllegalStateException("Could not hash seed inputs.", exception);
        }
    }

    private void hashSeed(String name, List<String> seen, MessageDigest digest) throws IOException {
        if (seen.contains(name)) {
            return;
        }
        digest.update((name + ".json").getBytes(StandardCharsets.UTF_8));
        digest.update(seedBytes(name));
        JsonNode patch = mapper.readTree(seedBytes(name));
        seen.add(name);
        if (patch.path("extends").isString()) {
            hashSeed(patch.path("extends").asString(), seen, digest);
        }
    }

    private JsonNode read(String name, List<String> chain) {
        if (chain.contains(name)) {
            List<String> path = new ArrayList<>(chain);
            path.add(name);
            throw new IllegalArgumentException("seed " + name + " extends itself through " + String.join(" -> ", path));
        }
        if (!NAME.matcher(name).matches() || !hasSeed(name)) {
            throw new SeedNotFoundException(name);
        }
        JsonNode patch = parse(name);
        validate(patch, "seed-patch.schema.json");
        JsonNode result = patch;
        JsonNode parentName = patch.get("extends");
        if (parentName != null && parentName.isString()) {
            List<String> next = new ArrayList<>(chain);
            next.add(name);
            result = SeedExtension.extend(read(parentName.asString(), next), patch);
        }
        validate(result, "seed.schema.json");
        return result;
    }

    private JsonNode parse(String name) {
        try {
            return convertEmbeddedIds(mapper.readTree(seedBytes(name)), null);
        } catch (IOException exception) {
            throw new IllegalArgumentException("Could not read seed " + name + ".", exception);
        }
    }

    private JsonNode convertEmbeddedIds(JsonNode node, String key) {
        if (node.isObject()) {
            var object = (tools.jackson.databind.node.ObjectNode) node;
            for (var field : new ArrayList<>(node.properties())) {
                if (!List.of("code", "rule", "ruleCode", "externalId").contains(field.getKey())) {
                    object.set(field.getKey(), convertEmbeddedIds(field.getValue(), field.getKey()));
                }
            }
            return object;
        } else if (node.isArray()) {
            var array = (tools.jackson.databind.node.ArrayNode) node;
            for (int index = 0; index < array.size(); index++) {
                array.set(index, convertEmbeddedIds(array.get(index), key));
            }
            return array;
        } else if (node.isString()) {
            String value = node.asString();
            if (isCanonicalUuid(value)) return node;
            String converted = embeddedIds(value, key);
            return converted.equals(value) ? node : mapper.valueToTree(converted);
        }
        return node;
    }

    private boolean isCanonicalUuid(String value) {
        if (value.length() != 36) return false;
        try {
            return UUID.fromString(value).toString().equalsIgnoreCase(value);
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private String embeddedIds(String value, String key) {
        if ("number".equals(key)) return value;
        String converted = value;
        if (containsLegacyIdCandidate(value)) {
            converted = replace(value, EMBEDDED_ID, token -> legacyUuid(token.group()));
        }
        if ("path".equals(key) && value.contains("id=L-")) {
            converted = replace(converted, LEGACY_PATH_ID, match ->
                    "00000015-0000-7000-8000-%012d".formatted(
                            Integer.parseInt(match.group(1) + match.group(2))));
        }
        return converted;
    }

    private boolean containsLegacyIdCandidate(String value) {
        if (value.length() < 2) return false;
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            if (!Character.isDigit(character)) continue;
            int tokenStart = index - 1;
            if (tokenStart >= 1 && value.charAt(tokenStart - 1) == 'p'
                    && (value.charAt(tokenStart) == 'i' || value.charAt(tokenStart) == 'c')) tokenStart--;
            if (tokenStart < 0) continue;
            char token = value.charAt(tokenStart);
            if ("pcug itdsDEk".indexOf(token) < 0 || (tokenStart > 0
                    && Character.isLetterOrDigit(value.charAt(tokenStart - 1)))) continue;
            if (tokenStart == index - 1 || tokenStart == index - 2) return true;
        }
        return false;
    }

    private String replace(String value, Pattern pattern, java.util.function.Function<Matcher, String> convert) {
        Matcher matcher = pattern.matcher(value);
        StringBuffer result = new StringBuffer();
        while (matcher.find()) matcher.appendReplacement(result, Matcher.quoteReplacement(convert.apply(matcher)));
        return matcher.appendTail(result).toString();
    }

    private String legacyUuid(String token) {
        String code = switch (token.replaceAll("\\d+", "")) {
            case "u" -> "00000001";
            case "g" -> "00000003";
            case "c" -> "00000005";
            case "p" -> "00000006";
            case "i" -> "00000007";
            case "t" -> "00000008";
            case "d" -> "00000009";
            case "pi" -> "00000010";
            case "pc" -> "00000004";
            case "s" -> "00000012";
            case "D" -> "00000016";
            case "E" -> "00000019";
            case "k" -> "00000024";
            default -> null;
        };
        if (code == null) return token;
        String digits = token.replaceAll("^\\D+", "");
        String pad = digits.length() > 1 && digits.startsWith("0") ? "a" : "0";
        return code + "-0000-7000-8000-" + (pad.repeat(Math.max(0, 12 - digits.length()))) + digits;
    }

    private boolean hasSeed(String name) {
        return Files.isRegularFile(seedDir.resolve(name + ".json"))
                || SeedReader.class.getClassLoader().getResource("seeds/" + name + ".json") != null;
    }

    private byte[] seedBytes(String name) throws IOException {
        Path file = seedDir.resolve(name + ".json");
        if (Files.isRegularFile(file)) {
            return Files.readAllBytes(file);
        }
        try (InputStream resource = SeedReader.class.getClassLoader().getResourceAsStream("seeds/" + name + ".json")) {
            if (resource == null) {
                throw new IOException("Missing seed " + name);
            }
            return resource.readAllBytes();
        }
    }

    private void validate(JsonNode value, String schemaName) {
        try {
            List<Error> errors;
            try (var schemaFile = Files.newInputStream(contractDir.resolve("seed").resolve(schemaName))) {
                Schema schema = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
                        .getSchema(schemaFile);
                errors = schema.validate(value);
            }
            if (!errors.isEmpty()) {
                throw new IllegalArgumentException("Seed schema validation failed: " + errors);
            }
        } catch (IOException exception) {
            throw new IllegalStateException("Could not read " + schemaName, exception);
        }
    }

    public static final class SeedNotFoundException extends RuntimeException {
        private static final long serialVersionUID = 1L;
        public SeedNotFoundException(String name) {
            super("There is no seed named " + name + ".");
        }
    }
}
