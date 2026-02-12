package com.cookieevent.listeners;

import com.cookieevent.managers.ShopManager;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Map;

public class ShopListener implements Listener {
    private final ShopManager shopManager;
    
    public ShopListener(ShopManager shopManager) {
        this.shopManager = shopManager;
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

