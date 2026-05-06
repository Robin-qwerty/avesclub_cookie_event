package com.cookieevent.commands;

import com.cookieevent.managers.ConfigManager;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;

public class RulesCommand implements CommandExecutor {
    private final ConfigManager configManager;
    
    public RulesCommand(ConfigManager configManager) {
        this.configManager = configManager;
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String[] rulesLines = configManager.getRulesMessage();
        
        for (String line : rulesLines) {
            sender.sendMessage(ChatColor.translateAlternateColorCodes('&', line));
        }
        
        return true;
    }
}

