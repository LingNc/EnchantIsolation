package com.lingnc.enchantisolation.config;

import org.bukkit.configuration.file.FileConfiguration;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class PluginSettings {
    private final Mode mode;
    private final boolean debug;
    private final Set<String> whitelistedNamespaces;
    private final String conflictWarning;

    public PluginSettings(Mode mode, boolean debug, Set<String> whitelistedNamespaces, String conflictWarning) {
        this.mode = mode;
        this.debug = debug;
        this.whitelistedNamespaces = whitelistedNamespaces;
        this.conflictWarning = conflictWarning;
    }

    public Mode mode() {
        return mode;
    }

    public boolean debug() {
        return debug;
    }

    public Set<String> whitelistedNamespaces() {
        return whitelistedNamespaces;
    }

    public String conflictWarning() {
        return conflictWarning;
    }

    public static PluginSettings fromConfig(FileConfiguration config) {
        Mode mode = Mode.fromConfig(config.getString("settings.mode"));
        boolean debug = config.getBoolean("settings.debug", false);
        List<String> whitelistList = config.getStringList("whitelisted-namespaces");
        Set<String> whitelist = new HashSet<>();
        if (whitelistList != null) {
            for (String entry : whitelistList) {
                if (entry != null && !entry.isBlank()) {
                    whitelist.add(entry.toLowerCase());
                }
            }
        }
        String conflictWarning = config.getString("messages.conflict-warning", "&c[EnchantIsolation] 无法融合不同法术源的附魔！");
        return new PluginSettings(mode, debug, Collections.unmodifiableSet(whitelist), conflictWarning);
    }
}
