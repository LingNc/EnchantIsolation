package com.lingnc.enchantisolation.listener;

import com.lingnc.enchantisolation.EnchantIsolation;
import com.lingnc.enchantisolation.config.Mode;
import com.lingnc.enchantisolation.config.PluginSettings;
import com.lingnc.enchantisolation.service.NamespaceService;
import org.bukkit.GameMode;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.enchantment.EnchantItemEvent;

import java.util.Iterator;
import java.util.Map;

public final class EnchantingListener implements Listener {
    private final EnchantIsolation plugin;
    private NamespaceService namespaceService;
    private PluginSettings settings;

    public EnchantingListener(EnchantIsolation plugin, NamespaceService namespaceService, PluginSettings settings) {
        this.plugin = plugin;
        this.namespaceService = namespaceService;
        this.settings = settings;
    }

    public void updateSettings(PluginSettings settings, NamespaceService namespaceService) {
        this.settings = settings;
        this.namespaceService = namespaceService;
    }

    @EventHandler
    public void onEnchantItem(EnchantItemEvent event) {
        Player player = event.getEnchanter();
        if (player != null) {
            boolean isCreative = player.getGameMode() == GameMode.CREATIVE;
            boolean hasBypassPerm = player.hasPermission("enchantisolation.bypass");
            if (isCreative || hasBypassPerm) {
                return;
            }
        }

        Map<Enchantment, Integer> enchantsToAdd = event.getEnchantsToAdd();
        if (enchantsToAdd == null || enchantsToAdd.isEmpty()) {
            return;
        }

        String dominant = namespaceService.findDominantNamespace(enchantsToAdd);
        if (dominant == null) {
            return; // Only whitelisted/vanilla enchants are present
        }

        boolean changed = false;
        Iterator<Map.Entry<Enchantment, Integer>> iterator = enchantsToAdd.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<Enchantment, Integer> entry = iterator.next();
            String currentNamespace = entry.getKey().getKey().getNamespace().toLowerCase();

            boolean allowed;
            if (settings.mode() == Mode.MIXED) {
                allowed = currentNamespace.equals(dominant) || namespaceService.isWhitelisted(currentNamespace);
            } else { // STRICT
                allowed = currentNamespace.equals(dominant);
            }

            if (!allowed) {
                iterator.remove();
                changed = true;
                if (settings.debug()) {
                    plugin.getLogger().info(String.format("Removed enchant %s:%s from table roll (kept %s)",
                            currentNamespace, entry.getKey().getKey().getKey(), dominant));
                }
            }
        }

        if (changed && settings.debug()) {
            plugin.getLogger().info(String.format("Sanitized enchanting table roll with dominant namespace %s", dominant));
        }
    }
}
