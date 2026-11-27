package cz.mzk.vera.exports;

import static cz.mzk.vera.db.tables.Tables.ROLES;

import cz.mzk.vera.session.HeldAccessQueries;
import org.jooq.DSLContext;
import org.springframework.stereotype.Repository;

// ROLE-limits: the highest limit among every role held; one unlimited role makes it unlimited.
@Repository
class ExportRowLimit {
    private final DSLContext dsl;
    private final HeldAccessQueries access;

    ExportRowLimit(DSLContext dsl, HeldAccessQueries access) {
        this.dsl = dsl;
        this.access = access;
    }

    Integer of(String userId) {
        var roleIds = access.heldBy(userId).roleIds();
        if (roleIds.isEmpty()) return 0;
        var limits = dsl.select(ROLES.EXPORT_ROW_LIMIT).from(ROLES)
                .where(ROLES.ID.in(roleIds)).fetch(ROLES.EXPORT_ROW_LIMIT);
        if (limits.contains(null)) return null;
        return limits.stream().filter(java.util.Objects::nonNull).mapToInt(Integer::intValue).max().orElse(0);
    }
}
