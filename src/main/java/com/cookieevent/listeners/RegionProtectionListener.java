package com.cookieevent.listeners;

import com.cookieevent.managers.ConfigManager;
import com.cookieevent.managers.RegionManager;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.entity.EntityType;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.inventory.InventoryHolder;

public class RegionProtectionListener implements Listener {
    private final RegionManager regionManager;
    private final ConfigManager configManager;

    public RegionProtectionListener(RegionManager regionManager, ConfigManager configManager) {
        this.regionManager = regionManager;
        this.configManager = configManager;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onBlockPlace(BlockPlaceEvent event) {
        if (!(event.getPlayer() instanceof Player)) {
            return;
        }

        Player player = (Player) event.getPlayer();
        Block block = event.getBlock();
        Material blockType = block.getType();

        // First check if player can interact in this region
        if (!regionManager.canInteract(block.getLocation(), player)) {
            // Player cannot interact - block all block placement
            event.setCancelled(true);
            player.sendMessage(ChatColor.RED + "You cannot place blocks in claimed land!");
            return;
        }
        
        // If player can interact, still block lava and water specifically
        if (blockType == Material.LAVA || blockType == Material.WATER || 
            blockType == Material.LAVA_CAULDRON || blockType == Material.WATER_CAULDRON) {
            if (regionManager.isInClaimedRegion(block.getLocation())) {
                event.setCancelled(true);
                player.sendMessage(ChatColor.RED + "You cannot place lava or water in claimed land!");
                return;
            }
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
        org.bukkit.entity.Entity entity = event.getEntity();
        
        // Check if entity is in claimed region
        if (!regionManager.isInClaimedRegion(entity.getLocation())) {
            return; // Not in claimed region, allow damage
        }
        
        // Check if player can interact (is team member of the region owner)
        if (regionManager.canInteract(entity.getLocation(), player)) {
            // Player is in the team that owns the region - they can damage mobs
            // Check if entity is protected (villagers, sheep, cows, etc.)
            String entityType = entity.getType().name();
            java.util.List<String> protectedEntities = configManager.getProtectedEntities();
            
            if (protectedEntities != null && protectedEntities.contains(entityType)) {
                // Entity is protected, block damage
                event.setCancelled(true);
                player.sendMessage(ChatColor.RED + "You cannot attack " + entityType.toLowerCase() + " in claimed land!");
                return;
            }
            // Entity is not protected, allow damage (team members can damage all non-protected mobs)
            return;
        }
        
        // Player is not in the team that owns the region
        // Always allow damage to hostile mobs (Monster interface) - zombies, creepers, skeletons, etc.
        if (entity instanceof Monster) {
            return; // Allow damage to hostile mobs even if not team member
        }
        
        // Block damage to peaceful entities for non-team members
        event.setCancelled(true);
        player.sendMessage(ChatColor.RED + "You cannot attack entities in claimed land!");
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
                type.name().endsWith("_SHULKER_BOX")) { // Handle all shulker box variants

                if (!regionManager.canInteract(block.getLocation(), player)) {
                    event.setCancelled(true);
                    player.sendMessage(ChatColor.RED + "You cannot open containers in claimed land!");
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerBucketEmpty(PlayerBucketEmptyEvent event) {
        if (!(event.getPlayer() instanceof Player)) {
            return;
        }

        Player player = (Player) event.getPlayer();
        Material bucketType = event.getBucket();

        // Check if it's lava or water
        if (bucketType == Material.LAVA_BUCKET || bucketType == Material.WATER_BUCKET) {
            // Get the block where the liquid will be placed (adjacent to clicked block)
            Block clickedBlock = event.getBlockClicked();
            Block placedBlock = clickedBlock.getRelative(event.getBlockFace());
            
            // Check if the placed block is in a claimed region
            if (regionManager.isInClaimedRegion(placedBlock.getLocation())) {
                // Check if player can interact (is team member of the region owner)
                if (!regionManager.canInteract(placedBlock.getLocation(), player)) {
                    event.setCancelled(true);
                    player.sendMessage(ChatColor.RED + "You cannot place lava or water in claimed land!");
                }
            }
        }
    }

    // Button and lever protection is now handled by WorldGuard

    @EventHandler(priority = EventPriority.HIGH)
    public void onEntityExplode(EntityExplodeEvent event) {
        // Check if it's a creeper explosion
        if (event.getEntity() == null || event.getEntityType() != EntityType.CREEPER) {
            return;
        }

        // Check if explosion is in a claimed region
        org.bukkit.Location explosionLocation = event.getLocation();
        if (!regionManager.isInClaimedRegion(explosionLocation)) {
            return; // Not in claimed region, allow explosion
        }

        // In claimed region - cancel the explosion to prevent damage
        event.setCancelled(true);
        
        // Optionally, remove the creeper entity
        event.getEntity().remove();
    }
}

