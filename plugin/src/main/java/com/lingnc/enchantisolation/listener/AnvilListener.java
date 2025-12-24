package com.lingnc.enchantisolation.listener;

import com.lingnc.enchantisolation.EnchantIsolation;
import com.lingnc.enchantisolation.config.PluginSettings;
import com.lingnc.enchantisolation.service.NamespaceService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.GameMode;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.inventory.AnvilInventory;
import org.bukkit.inventory.ItemStack;

import java.util.Set;
import java.util.WeakHashMap;

public final class AnvilListener implements Listener {
    private final EnchantIsolation plugin;
    private NamespaceService namespaceService;
    private PluginSettings settings;

    private final WeakHashMap<Player, Long> messageCooldowns = new WeakHashMap<>();
    private static final long COOLDOWN_MS = 1500L;

    public AnvilListener(EnchantIsolation plugin, NamespaceService namespaceService, PluginSettings settings) {
        this.plugin = plugin;
        this.namespaceService = namespaceService;
        this.settings = settings;
    }

    public void updateSettings(PluginSettings settings, NamespaceService namespaceService) {
        this.settings = settings;
        this.namespaceService = namespaceService;
    }

    @EventHandler
    public void onPrepareAnvil(PrepareAnvilEvent event) {
        HumanEntity viewer = event.getView().getPlayer();
        if (viewer instanceof Player player) {
            boolean isCreative = player.getGameMode() == GameMode.CREATIVE;
            boolean hasBypassPerm = player.hasPermission("enchantisolation.bypass");
            if (isCreative || hasBypassPerm) {
                return;
            }
        }

        AnvilInventory inventory = event.getInventory();
        ItemStack left = inventory.getFirstItem();
        ItemStack right = inventory.getSecondItem();

        if (isEmpty(left) || isEmpty(right)) {
            return;
        }

        Set<String> leftSet = namespaceService.getActiveNamespaces(left);
        Set<String> rightSet = namespaceService.getActiveNamespaces(right);

        if (settings.debug()) {
            plugin.getSLF4JLogger().info("[Anvil] player={} leftNS={} rightNS={} mode={}",
                    viewer.getName(), leftSet, rightSet, settings.mode());
        }

        boolean conflict = namespaceService.checkConflict(leftSet, rightSet);
        if (!conflict) {
            return;
        }

        event.setResult(null);
        if (viewer instanceof Player player) {
            sendRateLimitedMessage(player);
        }

        if (settings.debug()) {
            plugin.getSLF4JLogger().info("[Anvil] conflict detected -> result cleared");
        }
    }

    private boolean isEmpty(ItemStack item) {
        return item == null || item.getType().isAir();
    }

    private void sendRateLimitedMessage(Player player) {
        String msgConfig = settings.conflictWarning();
        if (msgConfig == null || msgConfig.trim().isEmpty()) {
            return; // silent mode when message is empty
        }

        long now = System.currentTimeMillis();
        Long last = messageCooldowns.get(player);
        if (last == null || (now - last) > COOLDOWN_MS) {
            Component message = LegacyComponentSerializer.legacyAmpersand().deserialize(msgConfig);
            player.sendActionBar(message);
            messageCooldowns.put(player, now);
        }
    }
}
