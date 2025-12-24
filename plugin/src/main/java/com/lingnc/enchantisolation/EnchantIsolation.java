package com.lingnc.enchantisolation;

import com.lingnc.enchantisolation.command.EnchantIsolationCommand;
import com.lingnc.enchantisolation.config.PluginSettings;
import com.lingnc.enchantisolation.listener.AnvilListener;
import com.lingnc.enchantisolation.listener.EnchantingListener;
import com.lingnc.enchantisolation.service.NamespaceService;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class EnchantIsolation extends JavaPlugin {
    private PluginSettings settings;
    private NamespaceService namespaceService;
    private AnvilListener anvilListener;
    private EnchantingListener enchantingListener;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        reloadPluginSettings();

        PluginCommand command = getCommand("enchantisolation");
        if (command != null) {
            command.setExecutor(new EnchantIsolationCommand(this));
        }

        this.anvilListener = new AnvilListener(this, namespaceService, settings);
        this.enchantingListener = new EnchantingListener(this, namespaceService, settings);

        getServer().getPluginManager().registerEvents(anvilListener, this);
        getServer().getPluginManager().registerEvents(enchantingListener, this);

        getSLF4JLogger().info("EnchantIsolation enabled. Mode: {}", settings.mode());
    }

    public void reloadPluginSettings() {
        reloadConfig();
        this.settings = PluginSettings.fromConfig(getConfig());
        this.namespaceService = new NamespaceService(settings);

        if (anvilListener != null) {
            anvilListener.updateSettings(settings, namespaceService);
        }
        if (enchantingListener != null) {
            enchantingListener.updateSettings(settings, namespaceService);
        }

        getSLF4JLogger().info("Configuration reloaded.");
    }

    public PluginSettings settings() {
        return settings;
    }

    public NamespaceService namespaceService() {
        return namespaceService;
    }
}
