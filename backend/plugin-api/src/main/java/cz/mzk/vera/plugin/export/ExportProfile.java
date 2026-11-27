package cz.mzk.vera.plugin.export;

import cz.mzk.vera.plugin.PluginContext;

// PLG-api-kinds: Export profile.
public interface ExportProfile {
    ExportAnswer export(PluginContext context, ExportInput input);
}
