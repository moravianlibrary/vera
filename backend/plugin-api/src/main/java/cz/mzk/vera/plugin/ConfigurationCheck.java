package cz.mzk.vera.plugin;

import java.util.List;
import java.util.Map;

// PLG-config-check: an implementation that reads something out of its configuration checks it when
// an instance is saved. Contract 1.8.
public interface ConfigurationCheck {
    // The configuration's values as saved, secrets left out; an empty list when it can work with them.
    List<ConfigurationError> check(Map<String, String> configuration);
}
