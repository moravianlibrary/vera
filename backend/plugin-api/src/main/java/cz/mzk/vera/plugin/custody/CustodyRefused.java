package cz.mzk.vera.plugin.custody;

import cz.mzk.vera.plugin.PluginRefused;

// PLG-api-outcome; PLG-api-kinds: Custody.
public final class CustodyRefused extends PluginRefused {
    private static final long serialVersionUID = 1L;
    private final String code;

    public CustodyRefused(String code, String message) {
        super(message);
        this.code = code;
    }

    @Override
    public String code() {
        return code;
    }
}
