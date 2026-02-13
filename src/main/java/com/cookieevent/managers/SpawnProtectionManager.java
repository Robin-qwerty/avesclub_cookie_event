package com.cookieevent.managers;

import com.cookieevent.CookieEventPlugin;
import org.bukkit.Location;

public class SpawnProtectionManager {
    private final CookieEventPlugin plugin;
    private final ConfigManager configManager;
    private Location corner1;
    private Location corner2;
    
    public SpawnProtectionManager(CookieEventPlugin plugin, ConfigManager configManager) {
        this.plugin = plugin;
        this.configManager = configManager;
        loadSpawnProtection();
    }
    
    public void loadSpawnProtection() {
        org.bukkit.configuration.file.FileConfiguration config = configManager.getConfig();
        
        if (config.contains("spawn.corner1") && config.contains("spawn.corner2")) {
            String world1 = config.getString("spawn.corner1.world");
            double x1 = config.getDouble("spawn.corner1.x");
            double y1 = config.getDouble("spawn.corner1.y");
            double z1 = config.getDouble("spawn.corner1.z");
            
            String world2 = config.getString("spawn.corner2.world");
            double x2 = config.getDouble("spawn.corner2.x");
            double y2 = config.getDouble("spawn.corner2.y");
            double z2 = config.getDouble("spawn.corner2.z");
            
            if (world1 != null && world2 != null) {
                org.bukkit.World worldObj1 = plugin.getServer().getWorld(world1);
                org.bukkit.World worldObj2 = plugin.getServer().getWorld(world2);
                
                if (worldObj1 != null && worldObj2 != null && worldObj1.equals(worldObj2)) {
                    corner1 = new Location(worldObj1, x1, y1, z1);
                    corner2 = new Location(worldObj2, x2, y2, z2);
                    plugin.getLogger().info("Spawn protection loaded: " + corner1 + " to " + corner2);
                } else {
                    plugin.getLogger().warning("Spawn protection worlds are invalid or don't match!");
                }
            }
        }
    }
    
    public boolean isInSpawn(Location location) {
        if (corner1 == null || corner2 == null) {
            return false;
        }
        
        // Check if location is in same world
        if (!location.getWorld().equals(corner1.getWorld())) {
            return false;
        }
        
        // Get min/max coordinates
        double minX = Math.min(corner1.getX(), corner2.getX());
        double maxX = Math.max(corner1.getX(), corner2.getX());
        double minY = Math.min(corner1.getY(), corner2.getY());
        double maxY = Math.max(corner1.getY(), corner2.getY());
        double minZ = Math.min(corner1.getZ(), corner2.getZ());
        double maxZ = Math.max(corner1.getZ(), corner2.getZ());
        
        double x = location.getX();
        double y = location.getY();
        double z = location.getZ();
        
        return x >= minX && x <= maxX &&
               y >= minY && y <= maxY &&
               z >= minZ && z <= maxZ;
    }
    
    public Location getCorner1() {
        return corner1;
    }
    
    public Location getCorner2() {
        return corner2;
    }
}

