package com.cookieevent.commands;

import com.cookieevent.managers.NightVisionManager;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class NightVisionCommand implements CommandExecutor {
    private final NightVisionManager nightVisionManager;
    
    public NightVisionCommand(NightVisionManager nightVisionManager) {
        this.nightVisionManager = nightVisionManager;
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + "This command can only be used by players!");
            return true;
        }
        
        Player player = (Player) sender;
        boolean enabled = nightVisionManager.toggleNightVision(player);
        
        if (enabled) {
            player.sendMessage(ChatColor.GREEN + "Night vision enabled!");
        } else {
            player.sendMessage(ChatColor.RED + "Night vision disabled!");
        }
        
        return true;
    }
}

