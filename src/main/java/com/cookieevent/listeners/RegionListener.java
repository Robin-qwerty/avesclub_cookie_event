package com.cookieevent.listeners;

import com.cookieevent.managers.RegionManager;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.inventory.InventoryHolder;

public class RegionListener implements Listener {
    private final RegionManager regionManager;

    public RegionListener(RegionManager regionManager) {
        this.regionManager = regionManager;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onBlockPlace(BlockPlaceEvent event) {
        if (!(event.getPlayer() instanceof Player)) {
            return;
        }

        Player player = (Player) event.getPlayer();
        Block block = event.getBlock();

        if (!regionManager.canInteract(block.getLocation(), player)) {
            event.setCancelled(true);
            player.sendMessage(ChatColor.RED + "You cannot place blocks in claimed land!");
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onBlockBreak(BlockBreakEvent event) {
        if (!(event.getPlayer() instanceof Player)) {
            return;
        }

        Player player = (Player) event.getPlayer();
        Block block = event.getBlock();

        if (!regionManager.canInteract(block.getLocation(), player)) {
            event.setCancelled(true);
            player.sendMessage(ChatColor.RED + "You cannot break blocks in claimed land!");
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onEntityDamage(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player)) {
            return;
        }

        Player player = (Player) event.getDamager();

        if (!regionManager.canInteract(event.getEntity().getLocation(), player)) {
            event.setCancelled(true);
            player.sendMessage(ChatColor.RED + "You cannot attack entities in claimed land!");
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInventoryOpen(InventoryOpenEvent event) {
        if (!(event.getPlayer() instanceof Player)) {
            return;
        }

        Player player = (Player) event.getPlayer();
        InventoryHolder holder = event.getInventory().getHolder();

        if (holder instanceof org.bukkit.block.BlockState) {
            org.bukkit.block.BlockState blockState = (org.bukkit.block.BlockState) holder;
            Block block = blockState.getBlock();

            // Check if it's a container (chest, furnace, etc.)
            Material type = block.getType();
            if (type == Material.CHEST || type == Material.TRAPPED_CHEST ||
                type == Material.FURNACE || type == Material.BLAST_FURNACE ||
                type == Material.SMOKER || type == Material.BARREL ||
                type == Material.DISPENSER || type == Material.DROPPER ||
                type == Material.HOPPER || type == Material.SHULKER_BOX ||
                type.name().endsWith("_SHULKER_BOX")) { // All shulker box variants

                if (!regionManager.canInteract(block.getLocation(), player)) {
                    event.setCancelled(true);
                    player.sendMessage(ChatColor.RED + "You cannot open containers in claimed land!");
                }
            }
        }
    }
}

