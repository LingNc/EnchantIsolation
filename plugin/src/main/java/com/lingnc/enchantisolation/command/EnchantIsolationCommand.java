package com.lingnc.enchantisolation.command;

import com.lingnc.enchantisolation.EnchantIsolation;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

public final class EnchantIsolationCommand implements CommandExecutor {
    private final EnchantIsolation plugin;

    public EnchantIsolationCommand(EnchantIsolation plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!sender.hasPermission("enchantisolation.admin")) {
            sender.sendMessage(Component.text("Permission denied.", NamedTextColor.RED));
            return true;
        }

        if (args.length > 0 && args[0].equalsIgnoreCase("reload")) {
            plugin.reloadPluginSettings();
            sender.sendMessage(Component.text("EnchantIsolation configuration reloaded.", NamedTextColor.GREEN));
            return true;
        }

        sender.sendMessage(Component.text("Usage: /enchantisolation reload", NamedTextColor.YELLOW));
        return true;
    }
}
