package cz.mzk.vera.pluginhost;

import com.networknt.schema.Error;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarInputStream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

// PLG-declares; PLG-contract.
@Component
public class PluginDeclarations {
    private static final String DECLARATION = "META-INF/vera-plugin.json";

    private final Schema schema;
    private final ObjectMapper mapper = new ObjectMapper();

    public PluginDeclarations(@Value("${VERA_CONTRACT_DIR}") String contractDir) {
        Path schemaFile = Path.of(contractDir).resolve("plugin/vera-plugin.schema.json");
        try (var schemaStream = Files.newInputStream(schemaFile)) {
            schema = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
                    .getSchema(schemaStream);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not read vera-plugin.schema.json.", exception);
        }
    }

    public JsonNode read(byte[] jar) {
        try (JarInputStream archive = new JarInputStream(new ByteArrayInputStream(jar))) {
            JarEntry entry;
            while ((entry = archive.getNextJarEntry()) != null) {
                if (DECLARATION.equals(entry.getName())) {
                    JsonNode declaration = mapper.readTree(archive.readAllBytes());
                    validate(declaration);
                    return declaration;
                }
            }
            throw new IllegalArgumentException("Plugin JAR has no " + DECLARATION + ".");
        } catch (IOException exception) {
            throw new IllegalArgumentException("Could not read plugin declarations.", exception);
        }
    }

    private void validate(JsonNode declaration) {
        JsonNode rules = declaration.path("declares").path("rules");
        for (JsonNode rule : rules) requireEnglish(rule.path("label"));
        for (JsonNode field : declaration.path("configFields")) {
            requireEnglish(field.path("label"));
            requireEnglish(field.path("help"));
            String type = field.path("type").asString("text");
            if ("reference".equals(type) && !hasReference(field.path("reference"))) {
                throw new IllegalArgumentException("A reference configuration field needs its reference kind.");
            }
            if ("table".equals(type)) {
                JsonNode columns = field.path("columns");
                if (!columns.isArray() || columns.isEmpty()) {
                    throw new IllegalArgumentException("A table configuration field needs columns.");
                }
                for (JsonNode column : columns) {
                    if ("reference".equals(column.path("type").asString())
                            && !hasReference(column.path("reference"))) {
                        throw new IllegalArgumentException("A reference table column needs its reference kind.");
                    }
                }
            }
        }
        List<Error> errors = schema.validate(declaration);
        if (!errors.isEmpty()) {
            throw new IllegalArgumentException("Plugin declarations do not match the schema: " + errors);
        }
    }

    private boolean hasReference(JsonNode reference) {
        String kind = reference.path("kind").asString();
        return List.of("category", "pluginInstance", "custody", "role", "exportField").contains(kind);
    }

    private void requireEnglish(JsonNode texts) {
        if (!texts.isObject() || !texts.path("en").isString() || texts.path("en").asString().isBlank()) {
            throw new IllegalArgumentException("English text is required for every plugin label and help field.");
        }
    }
}
