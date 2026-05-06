package com.cookieevent.commands;

import com.cookieevent.CookieEventPlugin;
import com.cookieevent.managers.ConfigManager;
import com.cookieevent.managers.TeleportManager;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class SpawnCommand implements CommandExecutor {
    private final TeleportManager teleportManager;
    private final ConfigManager configManager;
    private final CookieEventPlugin plugin;
    
    public SpawnCommand(TeleportManager teleportManager, ConfigManager configManager, CookieEventPlugin plugin) {
        this.teleportManager = teleportManager;
        this.configManager = configManager;
        this.plugin = plugin;
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + "This command can only be used by players!");
            return true;
        }
        
        Player player = (Player) sender;
        
        // Check if player is already teleporting
        if (teleportManager.isTeleporting(player)) {
            player.sendMessage(ChatColor.RED + "You are already teleporting! Please wait.");
            return true;
        }
        
        // Get spawn location from config
        org.bukkit.Location spawnLocation = configManager.getSpawnLocation();
        
        if (spawnLocation == null || spawnLocation.getWorld() == null) {
            player.sendMessage(ChatColor.RED + "Spawn location is not configured! Please contact an administrator.");
            return true;
        }
        
        // Start teleport with 5 second delay
        // TeleportManager will send the message
        teleportManager.startTeleport(player, spawnLocation, plugin);
        
        return true;
    }
}

