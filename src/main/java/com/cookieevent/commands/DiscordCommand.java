package com.cookieevent.commands;

import com.cookieevent.managers.ConfigManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;

public class DiscordCommand implements CommandExecutor {
    private final ConfigManager configManager;
    
    public DiscordCommand(ConfigManager configManager) {
        this.configManager = configManager;
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String discordLink = configManager.getDiscordLink();
        
        Component message = Component.text()
            .append(Component.text("Join our Discord server: ", NamedTextColor.YELLOW))
            .append(Component.text(discordLink, NamedTextColor.AQUA, net.kyori.adventure.text.format.TextDecoration.UNDERLINED)
                .clickEvent(ClickEvent.openUrl(discordLink))
                .hoverEvent(HoverEvent.showText(Component.text("Click to open Discord link"))))
            .build();
        
        sender.sendMessage(message);
        return true;
    }
}

