package com.cookieevent.listeners;

import com.cookieevent.CookieEventPlugin;
import com.cookieevent.managers.SpawnProtectionManager;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.scheduler.BukkitRunnable;

public class SpawnProtectionListener implements Listener {
    private final SpawnProtectionManager spawnProtectionManager;
    private final CookieEventPlugin plugin;
    
    public SpawnProtectionListener(SpawnProtectionManager spawnProtectionManager, CookieEventPlugin plugin) {
        this.spawnProtectionManager = spawnProtectionManager;
        this.plugin = plugin;
        startMobCheckTask();
    }
    
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onEntityTarget(EntityTargetLivingEntityEvent event) {
        // Prevent mobs from targeting players in spawn
        if (event.getTarget() instanceof Player) {
            Player target = (Player) event.getTarget();
            if (spawnProtectionManager.isInSpawn(target.getLocation())) {
                event.setCancelled(true);
                return;
            }
        }
        
        // Prevent mobs in spawn from targeting anyone
        if (event.getEntity() instanceof Monster) {
            if (spawnProtectionManager.isInSpawn(event.getEntity().getLocation())) {
                event.setCancelled(true);
            }
        }
    }
    
    private void startMobCheckTask() {
        // Check every 2 seconds for mobs in spawn and teleport them out, and clear targets
        // Optimized: Only check monsters, cache spawn boundaries
        new BukkitRunnable() {
            @Override
            public void run() {
                // Cache spawn boundaries to avoid repeated calls
                org.bukkit.Location corner1 = spawnProtectionManager.getCorner1();
                org.bukkit.Location corner2 = spawnProtectionManager.getCorner2();
                
                if (corner1 == null || corner2 == null) {
                    return; // No spawn protection configured
                }
                
                // Only iterate through living entities (monsters) once, more efficient than all entities
                for (org.bukkit.World world : plugin.getServer().getWorlds()) {
                    for (org.bukkit.entity.LivingEntity entity : world.getLivingEntities()) {
                        if (entity instanceof Monster) {
                            Monster monster = (Monster) entity;
                            
                            // Clear target if player is in spawn
                            if (monster.getTarget() instanceof Player) {
                                Player target = (Player) monster.getTarget();
                                if (spawnProtectionManager.isInSpawn(target.getLocation())) {
                                    monster.setTarget(null);
                                }
                            }
                            
                            // Teleport mobs out of spawn
                            if (spawnProtectionManager.isInSpawn(entity.getLocation())) {
                                org.bukkit.Location safeLoc = findSafeLocation(entity.getLocation());
                                if (safeLoc != null) {
                                    entity.teleport(safeLoc);
                                }
                            }
                        }
                    }
                }
            }
        }.runTaskTimer(plugin, 40L, 40L); // Every 2 seconds (40 ticks) - reduced frequency
    }
    
    private org.bukkit.Location findSafeLocation(org.bukkit.Location location) {
        // Try to find a location outside spawn by moving away from center
        org.bukkit.Location corner1 = spawnProtectionManager.getCorner1();
        org.bukkit.Location corner2 = spawnProtectionManager.getCorner2();
        
        if (corner1 == null || corner2 == null) {
            return null;
        }
        
        // Calculate center of spawn
        double centerX = (corner1.getX() + corner2.getX()) / 2;
        double centerZ = (corner1.getZ() + corner2.getZ()) / 2;
        
        // Calculate direction away from center
        double dx = location.getX() - centerX;
        double dz = location.getZ() - centerZ;
        double distance = Math.sqrt(dx * dx + dz * dz);
        
        if (distance < 0.1) {
            // At center, move in a random direction
            dx = 1;
            dz = 0;
        }
        
        // Normalize direction
        double length = Math.sqrt(dx * dx + dz * dz);
        dx /= length;
        dz /= length;
        
        // Move 2 blocks away from spawn boundary
        double newX = location.getX() + dx * 2;
        double newZ = location.getZ() + dz * 2;
        
        org.bukkit.Location safeLoc = new org.bukkit.Location(
            location.getWorld(),
            newX,
            location.getY(),
            newZ
        );
        
        // Check if this location is safe (not in spawn)
        if (!spawnProtectionManager.isInSpawn(safeLoc)) {
            return safeLoc;
        }
        
        // If still in spawn, try moving further
        safeLoc = new org.bukkit.Location(
            location.getWorld(),
            location.getX() + dx * 5,
            location.getY(),
            location.getZ() + dz * 5
        );
        
        return safeLoc;
    }
}

