package com.lingnc.enchantisolation;

import com.lingnc.enchantisolation.command.EnchantIsolationCommand;
import com.lingnc.enchantisolation.config.PluginSettings;
import com.lingnc.enchantisolation.listener.AnvilListener;
import com.lingnc.enchantisolation.listener.EnchantingListener;
import com.lingnc.enchantisolation.service.NamespaceService;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

public final class EnchantIsolation extends JavaPlugin {
    private PluginSettings settings;
    private NamespaceService namespaceService;
    private AnvilListener anvilListener;
    private EnchantingListener enchantingListener;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        reloadPluginSettings();

        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            Commands commands = event.registrar();
            commands.register(
                    "enchantisolation",
                    "EnchantIsolation main command",
                    List.of("ei"),
                    new EnchantIsolationCommand(this)
            );
        });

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
