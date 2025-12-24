package com.lingnc.enchantisolation.command;

import com.lingnc.enchantisolation.EnchantIsolation;
import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Collections;

public final class EnchantIsolationCommand implements BasicCommand {
    private final EnchantIsolation plugin;

    public EnchantIsolationCommand(EnchantIsolation plugin) {
        this.plugin = plugin;
    }

    @Override
    public void execute(@NotNull CommandSourceStack stack, @NotNull String[] args) {
        CommandSender sender = stack.getSender();

        if (!sender.hasPermission("enchantisolation.admin")) {
            sender.sendMessage(Component.text("Permission denied.", NamedTextColor.RED));
            return;
        }

        if (args.length > 0 && args[0].equalsIgnoreCase("reload")) {
            plugin.reloadPluginSettings();
            sender.sendMessage(Component.text("EnchantIsolation configuration reloaded.", NamedTextColor.GREEN));
            return;
        }

        sender.sendMessage(Component.text("Usage: /enchantisolation reload", NamedTextColor.YELLOW));
    }

    @Override
    public @NotNull Collection<String> suggest(@NotNull CommandSourceStack stack, @NotNull String[] args) {
        if (args.length <= 1) {
            return Collections.singletonList("reload");
        }
        return Collections.emptyList();
    }
}
