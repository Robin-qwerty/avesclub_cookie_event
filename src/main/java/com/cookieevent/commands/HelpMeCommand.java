package com.cookieevent.commands;

import org.bukkit.ChatColor;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class HelpMeCommand implements CommandExecutor {
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + "This command can only be used by players!");
            return true;
        }
        
        Player player = (Player) sender;
        String playerName = player.getName();
        String playerLocation = String.format("%.0f, %.0f, %.0f", 
            player.getLocation().getX(),
            player.getLocation().getY(),
            player.getLocation().getZ());
        
        // Build help message
        String helpMessage = ChatColor.RED + "" + ChatColor.BOLD + "[HELP REQUEST] " + 
                           ChatColor.YELLOW + playerName + 
                           ChatColor.WHITE + " needs help at " + 
                           ChatColor.GREEN + playerLocation +
                           ChatColor.WHITE + " in " + 
                           ChatColor.AQUA + player.getWorld().getName();
        
        // Send message and play sound to all online players with the permission
        int notifiedCount = 0;
        for (Player onlinePlayer : org.bukkit.Bukkit.getOnlinePlayers()) {
            if (onlinePlayer.hasPermission("cookieevent.help.respond")) {
                onlinePlayer.sendMessage(helpMessage);
                onlinePlayer.playSound(onlinePlayer.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1.0f, 1.0f);
                notifiedCount++;
            }
        }
        
        if (notifiedCount > 0) {
            player.sendMessage(ChatColor.GREEN + "Your help request has been sent to " + notifiedCount + " staff member(s)!");
        } else {
            player.sendMessage(ChatColor.YELLOW + "No staff members are currently online. Please try again later.");
        }
        
        return true;
    }
}

