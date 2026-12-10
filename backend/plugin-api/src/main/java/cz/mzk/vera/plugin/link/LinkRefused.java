package cz.mzk.vera.plugin.link;

import cz.mzk.vera.plugin.PluginRefused;
import java.util.Set;

// PLG-api-kinds: Link; PLG-api-outcome.
public final class LinkRefused extends PluginRefused {
    private static final long serialVersionUID = 1L;
    private static final Set<String> CODES = Set.of("not_this_registry", "malformed");
    private final String code;

    public LinkRefused(String code, String message) {
        super(message);
        if (!CODES.contains(code)) {
            throw new IllegalArgumentException("Unknown Link refusal code: " + code);
        }
        this.code = code;
    }

    @Override public String code() { return code; }
}
