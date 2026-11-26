package cz.mzk.vera.db;

import java.util.UUID;
import org.jooq.Converter;

// DEC-0024: ids are stored as uuid and read as String throughout the backend.
public final class UuidStringConverter implements Converter<UUID, String> {
    @Override
    public String from(UUID databaseObject) {
        return databaseObject == null ? null : databaseObject.toString();
    }

    @Override
    public UUID to(String userObject) {
        return userObject == null ? null : UUID.fromString(userObject);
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
