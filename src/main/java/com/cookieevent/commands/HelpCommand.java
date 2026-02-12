package com.cookieevent.commands;

import com.cookieevent.managers.ConfigManager;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;

public class HelpCommand implements CommandExecutor {
    private final ConfigManager configManager;
    
    public HelpCommand(ConfigManager configManager) {
        this.configManager = configManager;
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String[] helpLines = configManager.getHelpMessage();
        
        for (String line : helpLines) {
            sender.sendMessage(ChatColor.translateAlternateColorCodes('&', line));
        }
        
        return true;
    }
}

