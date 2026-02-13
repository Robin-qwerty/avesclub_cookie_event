package com.cookieevent.listeners;

import com.cookieevent.managers.BadWordsManager;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;

public class ChatListener implements Listener {
    private final BadWordsManager badWordsManager;
    
    public ChatListener(BadWordsManager badWordsManager) {
        this.badWordsManager = badWordsManager;
    }
    
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        
        // Skip if player has permission to bypass
        if (player.hasPermission("cookieevent.badwords.bypass")) {
            return;
        }
        
        String message = event.getMessage();
        
        // Check for bad words
        if (badWordsManager.containsBadWord(message)) {
            // Cancel the message
            event.setCancelled(true);
            
            // Increment violation count
            int violations = badWordsManager.incrementViolation(player.getUniqueId());
            
            // Warn player
            player.sendMessage(ChatColor.RED + "You cannot use that word!");
            
            // If 3rd violation, mute the player
            if (violations >= 3) {
                String cmd = "tempmute " + player.getName() + " #Badwords @Badwords";
                org.bukkit.Bukkit.getScheduler().runTask(
                    badWordsManager.getPlugin(),
                    () -> org.bukkit.Bukkit.dispatchCommand(
                        org.bukkit.Bukkit.getConsoleSender(), 
                        cmd
                    )
                );
                
                player.sendMessage(ChatColor.RED + "You have been muted for using bad words!");
                badWordsManager.resetViolation(player.getUniqueId()); // Reset after mute
            }
        }
    }
}

