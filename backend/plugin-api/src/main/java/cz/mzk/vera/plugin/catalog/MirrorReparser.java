package cz.mzk.vera.plugin.catalog;

import cz.mzk.vera.plugin.PluginContext;

// PLG-api-kinds: Catalog adapter.
public interface MirrorReparser {
    SyncAnswer.Keep reparse(PluginContext context, ReparseInput input);
}
