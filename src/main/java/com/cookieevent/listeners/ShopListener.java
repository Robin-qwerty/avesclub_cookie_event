package com.cookieevent.listeners;

import com.cookieevent.managers.ShopManager;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Map;

public class ShopListener implements Listener {
    private final ShopManager shopManager;
    
    public ShopListener(ShopManager shopManager) {
        this.shopManager = shopManager;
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
        
        // Check if it's the shop menu
        if (title != null && title.equals(ChatColor.GOLD + "Cookie Shop")) {
            // Mark player as having shop open
            shopManager.getCookieTracker().setShopOpen(player);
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
        
        // Check if it was the shop menu
        if (title != null && title.equals(ChatColor.GOLD + "Cookie Shop")) {
            // Mark player as having shop closed
            shopManager.getCookieTracker().setShopClosed(player);
            
            // Process any cookies that were in inventory while shop was open
            org.bukkit.Bukkit.getScheduler().runTaskLater(
                shopManager.getPlugin(),
                () -> shopManager.getCookieTracker().updateCookies(player),
                1L // Small delay to ensure inventory is fully closed
            );
        }
    }
    
    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        String title = event.getView().getTitle();
        if (title != null && title.equals(ChatColor.GOLD + "Cookie Shop")) {
            event.setCancelled(true);
            
            if (!(event.getWhoClicked() instanceof org.bukkit.entity.Player)) {
                return;
            }
            
            org.bukkit.entity.Player player = (org.bukkit.entity.Player) event.getWhoClicked();
            ItemStack clicked = event.getCurrentItem();
            
            if (clicked == null || clicked.getType() == Material.AIR || clicked.getType() == Material.COOKIE) {
                return; // Don't process info item or empty slots
            }
            
            // Find which shop item was clicked
            Map<String, ShopManager.ShopItem> items = shopManager.getAllShopItems();
            for (Map.Entry<String, ShopManager.ShopItem> entry : items.entrySet()) {
                if (clicked.getType() == entry.getValue().material) {
                    boolean success = shopManager.buyItem(player, entry.getKey());
                    if (success) {
                        // Close and reopen to refresh
                        player.closeInventory();
                        org.bukkit.Bukkit.getScheduler().runTaskLater(
                            shopManager.getPlugin(), 
                            () -> shopManager.openShopGUI(player), 
                            1L
                        );
                    }
                    break;
                }
            }
        }
    }
}

