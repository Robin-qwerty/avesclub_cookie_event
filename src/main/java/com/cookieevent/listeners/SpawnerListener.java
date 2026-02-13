package com.cookieevent.listeners;

import com.cookieevent.managers.SpawnerManager;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.ItemStack;

public class SpawnerListener implements Listener {
    private final SpawnerManager spawnerManager;
    
    public SpawnerListener(SpawnerManager spawnerManager) {
        this.spawnerManager = spawnerManager;
    }
    
    @EventHandler(priority = EventPriority.HIGH)
    public void onBlockPlace(BlockPlaceEvent event) {
        if (event.getBlock().getType() == Material.SPAWNER) {
            spawnerManager.registerPlayerPlacedSpawner(event.getBlock().getLocation());
        }
    }
    
    @EventHandler(priority = EventPriority.HIGH)
    public void onBlockBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        if (block.getType() == Material.SPAWNER) {
            if (spawnerManager.isPlayerPlacedSpawner(block.getLocation())) {
                Player player = event.getPlayer();
                ItemStack itemInHand = player.getInventory().getItemInMainHand();
                
                // Check if player has silk touch
                if (itemInHand != null && itemInHand.getType() != Material.AIR) {
                    if (itemInHand.getEnchantments().containsKey(org.bukkit.enchantments.Enchantment.SILK_TOUCH)) {
                        // Drop spawner
                        block.getWorld().dropItemNaturally(block.getLocation(), new ItemStack(Material.SPAWNER));
                    }
                }
                
                // Remove spawner from tracking
                spawnerManager.removeSpawner(block.getLocation());
            }
        }
    }
    
    @EventHandler
    public void onPlayerInteract(org.bukkit.event.player.PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        
        Block block = event.getClickedBlock();
        if (block == null || block.getType() != Material.SPAWNER) {
            return;
        }
        
        if (spawnerManager.isPlayerPlacedSpawner(block.getLocation())) {
            event.setCancelled(true);
            Player player = event.getPlayer();
            org.bukkit.inventory.Inventory inv = spawnerManager.getSpawnerInventory(block.getLocation());
            if (inv != null) {
                player.openInventory(inv);
            }
        }
    }
    
    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (event.getView().getTitle().equals("Skeleton Spawner")) {
            // Only allow taking items out, not putting items in
            if (event.getClickedInventory() != null && event.getClickedInventory().equals(event.getView().getTopInventory())) {
                // Player clicked in the spawner inventory
                ItemStack cursor = event.getCursor();
                ItemStack current = event.getCurrentItem();
                
                // If player has an item in cursor and is trying to put it in, cancel
                if (cursor != null && cursor.getType() != Material.AIR) {
                    event.setCancelled(true);
                    return;
                }
                
                // If clicking on empty slot with item in hand, cancel
                if (event.getWhoClicked() instanceof Player) {
                    Player player = (Player) event.getWhoClicked();
                    ItemStack itemInHand = player.getInventory().getItemInMainHand();
                    if (itemInHand != null && itemInHand.getType() != Material.AIR && 
                        (current == null || current.getType() == Material.AIR)) {
                        event.setCancelled(true);
                        return;
                    }
                }
                
                // Allow taking items out (shift-click or normal click to take)
                // Only cancel if trying to put something in
            }
            
            // Prevent shift-clicking items from player inventory into spawner
            if (event.isShiftClick() && event.getClickedInventory() != null && 
                event.getClickedInventory().equals(event.getView().getBottomInventory())) {
                // Player is shift-clicking from their inventory, prevent it
                event.setCancelled(true);
            }
        }
    }
    
    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (event.getView().getTitle().equals("Skeleton Spawner")) {
            // Save spawner inventory when closed (async to not block)
            org.bukkit.Bukkit.getScheduler().runTaskAsynchronously(
                spawnerManager.getPlugin(),
                () -> spawnerManager.saveSpawners()
            );
        }
    }
}

