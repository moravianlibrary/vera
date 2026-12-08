package cz.mzk.vera.listing;

import static cz.mzk.vera.db.tables.Tables.DIGITIZATION_LISTS;

import org.jooq.SortField;

// LIST-order: wherever a set of digitization lists is read, open ones first, each newest first.
// Here rather than in lists, so intentions and projects can use it without a module cycle.
public final class ListOrder {
    private ListOrder() {}

    public static SortField<?>[] digitizationLists() {
        return new SortField<?>[] {DIGITIZATION_LISTS.DONE_AT.isNotNull().asc(),
            DIGITIZATION_LISTS.CREATED_AT.desc(), DIGITIZATION_LISTS.ID.desc()};
    }
}
