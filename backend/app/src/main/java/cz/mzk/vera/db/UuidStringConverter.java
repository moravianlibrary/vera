package cz.mzk.vera.db;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.jooq.Converter;

// DEC-0024: ids are stored as uuid and read as String throughout the backend.
public final class UuidStringConverter implements Converter<UUID, String> {
    private static final long serialVersionUID = 1L;

    @Override
    public String from(UUID databaseObject) {
        return databaseObject == null ? null : databaseObject.toString();
    }

    @Override
    public UUID to(String userObject) {
        if (userObject == null) return null;
        try {
            return UUID.fromString(userObject);
        } catch (IllegalArgumentException malformed) {
            return UUID.nameUUIDFromBytes(userObject.getBytes(StandardCharsets.UTF_8));
        }
    }

    @Override
    public Class<UUID> fromType() {
        return UUID.class;
    }

    @Override
    public Class<String> toType() {
        return String.class;
    }
}
