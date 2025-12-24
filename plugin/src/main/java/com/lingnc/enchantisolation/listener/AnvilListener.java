package com.lingnc.enchantisolation.listener;

import com.lingnc.enchantisolation.EnchantIsolation;
import com.lingnc.enchantisolation.config.PluginSettings;
import com.lingnc.enchantisolation.service.NamespaceService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Material;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.inventory.AnvilInventory;
import org.bukkit.inventory.ItemStack;

public final class AnvilListener implements Listener {
    private final EnchantIsolation plugin;
    private final NamespaceService namespaceService;
    private final PluginSettings settings;

    public AnvilListener(EnchantIsolation plugin, NamespaceService namespaceService, PluginSettings settings) {
        this.plugin = plugin;
        this.namespaceService = namespaceService;
        this.settings = settings;
    }

    @EventHandler
    public void onPrepareAnvil(PrepareAnvilEvent event) {
        HumanEntity viewer = event.getView().getPlayer();
        if (viewer instanceof Player player && player.hasPermission("enchantisolation.bypass")) {
            return;
        }

        AnvilInventory inventory = event.getInventory();
        ItemStack left = inventory.getFirstItem();
        ItemStack right = inventory.getSecondItem();

        if (isEmpty(left) || isEmpty(right)) {
            return;
        }

        String leftNamespace = namespaceService.findDominantNamespace(left);
        String rightNamespace = namespaceService.findDominantNamespace(right);

        if (settings.debug()) {
            plugin.getLogger().info(String.format("[Anvil] left=%s right=%s mode=%s",
                    leftNamespace == null ? "none" : leftNamespace,
                    rightNamespace == null ? "none" : rightNamespace,
                    settings.mode()));
        }

        boolean shouldBlock = namespaceService.shouldBlockAnvil(leftNamespace, rightNamespace);
        if (!shouldBlock) {
            return;
        }

        event.setResult(null);
        if (settings.debug()) {
            plugin.getLogger().info(String.format("Blocked anvil merge: left=%s, right=%s, mode=%s", leftNamespace, rightNamespace, settings.mode()));
        }

        if (viewer instanceof Player player) {
            Component message = LegacyComponentSerializer.legacyAmpersand().deserialize(settings.conflictWarning());
            player.sendActionBar(message);
        }
    }

    private boolean isEmpty(ItemStack item) {
        return item == null || item.getType().isAir();
    }
}
