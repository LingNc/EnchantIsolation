package com.lingnc.enchantisolation.service;

import com.lingnc.enchantisolation.config.Mode;
import com.lingnc.enchantisolation.config.PluginSettings;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

public final class NamespaceService {
    private final PluginSettings settings;

    public NamespaceService(PluginSettings settings) {
        this.settings = settings;
    }

    public String findDominantNamespace(ItemStack item) {
        if (item == null || item.getType() == Material.AIR || !item.hasItemMeta()) {
            return null;
        }

        Map<Enchantment, Integer> allEnchants = new HashMap<>(item.getEnchantments());
        ItemMeta meta = item.getItemMeta();
        if (meta instanceof EnchantmentStorageMeta storageMeta && storageMeta.hasStoredEnchants()) {
            allEnchants.putAll(storageMeta.getStoredEnchants());
        }

        if (settings.debug()) {
            System.out.println("[EnchantIsolation DEBUG] Checking item: " + item.getType());
            System.out.println("[EnchantIsolation DEBUG] Enchants found: " + allEnchants.size());
        }

        if (allEnchants.isEmpty()) {
            return null;
        }
        return findDominantNamespace(allEnchants.keySet());
    }

    public String findDominantNamespace(Map<Enchantment, Integer> enchantments) {
        if (enchantments == null || enchantments.isEmpty()) {
            return null;
        }
        return findDominantNamespace(enchantments.keySet());
    }

    public String findDominantNamespace(Collection<Enchantment> enchantments) {
        if (enchantments == null || enchantments.isEmpty()) {
            return null;
        }
        for (Enchantment enchantment : enchantments) {
            String namespace = enchantment.getKey().getNamespace().toLowerCase();
            if (!isWhitelisted(namespace)) {
                if (settings.debug()) {
                    System.out.println("[EnchantIsolation DEBUG] Dominant namespace identified: " + namespace);
                }
                return namespace;
            }
        }
        return null;
    }

    public boolean isWhitelisted(String namespace) {
        if (namespace == null) {
            return true;
        }
        return settings.whitelistedNamespaces().contains(namespace.toLowerCase());
    }

    public boolean shouldBlockAnvil(String leftNamespace, String rightNamespace) {
        Mode mode = settings.mode();
        if (mode == Mode.MIXED) {
            return leftNamespace != null && rightNamespace != null && !leftNamespace.equals(rightNamespace);
        }
        if (mode == Mode.STRICT) {
            // If the base item already has a namespace, only the same namespace is allowed (even vanilla is blocked)
            if (leftNamespace != null) {
                return rightNamespace == null || !leftNamespace.equals(rightNamespace);
            }
            return false;
        }
        return false;
    }
}
