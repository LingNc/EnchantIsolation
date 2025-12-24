package com.lingnc.enchantisolation;

import com.lingnc.enchantisolation.config.PluginSettings;
import com.lingnc.enchantisolation.listener.AnvilListener;
import com.lingnc.enchantisolation.listener.EnchantingListener;
import com.lingnc.enchantisolation.service.NamespaceService;
import org.bukkit.plugin.java.JavaPlugin;

public final class EnchantIsolation extends JavaPlugin {
    private PluginSettings settings;
    private NamespaceService namespaceService;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        reloadPluginSettings();

        getServer().getPluginManager().registerEvents(new AnvilListener(this, namespaceService, settings), this);
        getServer().getPluginManager().registerEvents(new EnchantingListener(this, namespaceService, settings), this);

        getLogger().info("EnchantIsolation enabled with mode " + settings.mode());
    }

    public void reloadPluginSettings() {
        reloadConfig();
        this.settings = PluginSettings.fromConfig(getConfig());
        this.namespaceService = new NamespaceService(settings);
    }

    public PluginSettings settings() {
        return settings;
    }

    public NamespaceService namespaceService() {
        return namespaceService;
    }
}
