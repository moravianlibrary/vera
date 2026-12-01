package cz.mzk.vera.plugins;

import cz.mzk.vera.pluginhost.InstalledPlugins;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

// PLG-contract; B6: load installed package versions once when this VERA process starts. This runs
// after every bean (the migrations included) exists but before the web server opens its port, so no
// request arrives while a plugin is still missing.
@Component
public class PluginPackageInstallation implements SmartInitializingSingleton {
    private final JdbcTemplate jdbc;
    private final InstalledPlugins installed;

    public PluginPackageInstallation(JdbcTemplate jdbc, InstalledPlugins installed) {
        this.jdbc = jdbc;
        this.installed = installed;
    }

    @Override
    public void afterSingletonsInstantiated() {
        jdbc.query("SELECT jar FROM plugin_packages ORDER BY implementation_id, version", result -> {
            while (result.next()) {
                installed.install(result.getBytes(1));
            }
            return null;
        });
    }
}
