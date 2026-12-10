package cz.mzk.vera.plugin.link;

import cz.mzk.vera.plugin.PluginContext;

// PLG-api-kinds: Link; PLG-api-outcome.
public interface Link {
    CanonicalAnswer canonical(PluginContext context, CanonicalInput input);
}
