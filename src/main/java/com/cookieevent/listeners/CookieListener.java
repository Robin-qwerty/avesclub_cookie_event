package com.cookieevent.listeners;

import com.cookieevent.managers.CookieTracker;
import com.cookieevent.managers.TeamManager;
import com.cookieevent.models.Team;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;

public class CookieListener implements Listener {
    private final CookieTracker cookieTracker;
    private final TeamManager teamManager;
    
    public CookieListener(CookieTracker cookieTracker, TeamManager teamManager) {
        this.cookieTracker = cookieTracker;
        this.teamManager = teamManager;
    }
    
    @EventHandler
    public void onCraftItem(CraftItemEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) {
            return;
        }
        
        Player player = (Player) event.getWhoClicked();
        ItemStack result = event.getRecipe().getResult();
        
        if (result.getType() == Material.COOKIE) {
            // Schedule cookie update after crafting
            org.bukkit.Bukkit.getScheduler().runTaskLater(
                cookieTracker.getPlugin(),
                () -> cookieTracker.updateCookies(player),
                1L
            );
        }
    }
    
    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) {
            return;
        }
        
        Player player = (Player) event.getWhoClicked();
        ItemStack current = event.getCurrentItem();
        ItemStack cursor = event.getCursor();
        
        boolean hasCookie = false;
        if (current != null && current.getType() == Material.COOKIE) {
            hasCookie = true;
        }
        if (cursor != null && cursor.getType() == Material.COOKIE) {
            hasCookie = true;
        }
        
        // Check if player inventory has cookies after this event
        if (hasCookie) {
            org.bukkit.Bukkit.getScheduler().runTaskLater(
                cookieTracker.getPlugin(),
                () -> cookieTracker.updateCookies(player),
                1L
            );
        }
    }
    
    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        // Check inventory for cookies when player joins
        org.bukkit.Bukkit.getScheduler().runTaskLater(
            cookieTracker.getPlugin(),
            () -> cookieTracker.updateCookies(event.getPlayer()),
            20L
        );
    }
}

