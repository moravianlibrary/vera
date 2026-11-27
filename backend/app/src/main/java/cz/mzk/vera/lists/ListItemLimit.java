package cz.mzk.vera.lists;

import static cz.mzk.vera.db.tables.Tables.ROLE_GRANTS;
import static cz.mzk.vera.db.tables.Tables.ROLES;

import cz.mzk.vera.session.HeldAccessQueries;
import org.jooq.DSLContext;
import org.springframework.stereotype.Repository;

// ROLE-limits: only roles granting list.create contribute to the caller's list size.
@Repository
class ListItemLimit {
    private final DSLContext dsl;
    private final HeldAccessQueries access;

    ListItemLimit(DSLContext dsl, HeldAccessQueries access) {
        this.dsl = dsl;
        this.access = access;
    }

    Integer of(String userId) {
        var held = access.heldBy(userId);
        if (held.roleIds().isEmpty()) return 0;
        var rows = dsl.select(ROLES.LIST_ITEM_LIMIT).from(ROLES)
                .join(ROLE_GRANTS).on(ROLE_GRANTS.ROLE_ID.eq(ROLES.ID))
                .where(ROLES.ID.in(held.roleIds()))
                .and(ROLE_GRANTS.PERMISSION.eq("list.create"))
                .fetch(ROLES.LIST_ITEM_LIMIT);
        if (rows.contains(null)) return null;
        return rows.stream().filter(java.util.Objects::nonNull).mapToInt(Integer::intValue)
                .max().orElse(0);
    }
}
