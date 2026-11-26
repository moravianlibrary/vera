package cz.mzk.vera.events;

import cz.mzk.vera.ids.Ids;
import java.util.UUID;

// LOG-one-act-one-story.
public final class Correlation {
    private Correlation() {}

    public static String newId() {
        return Ids.next();
    }
}
