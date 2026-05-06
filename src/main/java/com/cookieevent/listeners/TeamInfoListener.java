package com.cookieevent.listeners;

import com.cookieevent.managers.CookieTracker;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;

public class TeamInfoListener implements Listener {
    private final CookieTracker cookieTracker;
    
    public TeamInfoListener(CookieTracker cookieTracker) {
        this.cookieTracker = cookieTracker;
    }
    
    @EventHandler
    public void onInventoryOpen(InventoryOpenEvent event) {
        if (!(event.getPlayer() instanceof Player)) {
            return;
        }
        
        Player player = (Player) event.getPlayer();
        // Use Adventure API for title comparison
        net.kyori.adventure.text.Component titleComponent = event.getView().title();
        String title = net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection().serialize(titleComponent);
        
        // Check if it's the team info menu
        if (title != null && title.startsWith(ChatColor.GOLD + "Team Info: ")) {
            // Mark player as having team info menu open
            cookieTracker.setShopOpen(player); // Reuse the same method name for consistency
        }
    }
    
    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player)) {
            return;
        }
        
        Player player = (Player) event.getPlayer();
        // Use Adventure API for title comparison
        net.kyori.adventure.text.Component titleComponent = event.getView().title();
        String title = net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection().serialize(titleComponent);
        
        // Check if it was the team info menu
        if (title != null && title.startsWith(ChatColor.GOLD + "Team Info: ")) {
            // Mark player as having team info menu closed
            cookieTracker.setShopClosed(player); // Reuse the same method name for consistency
            
            // Process any cookies that were in inventory while menu was open
            org.bukkit.Bukkit.getScheduler().runTaskLater(
                cookieTracker.getPlugin(),
                () -> cookieTracker.updateCookies(player),
                1L // Small delay to ensure inventory is fully closed
            );
        }
    }
    
    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        // Use Adventure API for title comparison
        net.kyori.adventure.text.Component titleComponent = event.getView().title();
        String title = net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection().serialize(titleComponent);
        
        // Check if it's the team info menu
        if (title != null && title.startsWith(ChatColor.GOLD + "Team Info: ")) {
            // Prevent taking items out - make it read-only
            // Cancel all clicks (both top and bottom inventory)
            event.setCancelled(true);
        }
    }
}

