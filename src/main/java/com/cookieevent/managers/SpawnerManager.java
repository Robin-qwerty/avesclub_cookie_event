package com.cookieevent.managers;

import com.cookieevent.CookieEventPlugin;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.util.*;

public class SpawnerManager {
    private final CookieEventPlugin plugin;
    private final ConfigManager configManager;
    private final Map<String, Inventory> spawnerInventories; // Location string -> Inventory
    private final Set<String> playerPlacedSpawners; // Location strings of player-placed spawners
    private int lastMinute = -1; // Track last minute on server clock
    
    public SpawnerManager(CookieEventPlugin plugin, ConfigManager configManager) {
        this.plugin = plugin;
        this.configManager = configManager;
        this.spawnerInventories = new HashMap<>();
        this.playerPlacedSpawners = new HashSet<>();
        loadSpawners();
        startGenerationTask();
        startSaveTask(); // Batch save task
    }
    
    private void startSaveTask() {
        // Save spawners every 5 minutes instead of every generation
        new org.bukkit.scheduler.BukkitRunnable() {
            @Override
            public void run() {
                saveSpawners();
            }
        }.runTaskTimerAsynchronously(plugin, 6000L, 6000L); // Every 5 minutes, async
    }
    
    public void registerPlayerPlacedSpawner(Location location) {
        String locStr = locationToString(location);
        playerPlacedSpawners.add(locStr);
        spawnerInventories.put(locStr, Bukkit.createInventory(null, 54, "Skeleton Spawner")); // Double chest = 54 slots
        // Don't save immediately, batch saves
    }
    
    public boolean isPlayerPlacedSpawner(Location location) {
        return playerPlacedSpawners.contains(locationToString(location));
    }
    
    public void removeSpawner(Location location) {
        String locStr = locationToString(location);
        playerPlacedSpawners.remove(locStr);
        spawnerInventories.remove(locStr);
        // Don't save immediately, batch saves
    }
    
    public Inventory getSpawnerInventory(Location location) {
        String locStr = locationToString(location);
        return spawnerInventories.get(locStr);
    }
    
    public CookieEventPlugin getPlugin() {
        return plugin;
    }
    
    private void startGenerationTask() {
        // Check every 10 seconds to see if a new minute has started on the server clock
        new org.bukkit.scheduler.BukkitRunnable() {
            @Override
            public void run() {
                // Get current minute on server clock
                long currentTime = System.currentTimeMillis();
                int currentMinute = (int) (currentTime / 60000); // Minutes since epoch
                
                // Only generate if we've moved to a new minute
                if (currentMinute == lastMinute) {
                    return; // Same minute, skip
                }
                
                lastMinute = currentMinute;
                
                int bonesPerMinute = configManager.getConfig().getInt("spawner.bones_per_minute", 10);
                
                // Cache online players list to avoid repeated calls
                java.util.List<Player> onlinePlayers = new java.util.ArrayList<>(Bukkit.getOnlinePlayers());
                
                // Generate bones for all spawners at once
                for (String locStr : new HashSet<>(playerPlacedSpawners)) {
                    Location location = stringToLocation(locStr);
                    if (location == null) continue;
                    
                    Block block = location.getBlock();
                    if (block.getType() != Material.SPAWNER) {
                        // Spawner was broken, remove it
                        removeSpawner(location);
                        continue;
                    }
                    
                    // Check if any player is nearby (within 16 blocks) - optimized
                    boolean playerNearby = false;
                    for (Player player : onlinePlayers) {
                        if (player.getWorld().equals(location.getWorld())) {
                            // Use squared distance to avoid sqrt calculation
                            double distanceSquared = player.getLocation().distanceSquared(location);
                            if (distanceSquared <= 1024) { // 16^2 = 256
                                playerNearby = true;
                                break;
                            }
                        }
                    }
                    
                    if (!playerNearby) continue; // Skip if no player nearby
                    
                    // Generate bones for this spawner
                    Inventory inv = spawnerInventories.get(locStr);
                    if (inv != null) {
                        // Check if inventory has space
                        if (hasSpace(inv)) {
                            // Add bones
                            ItemStack bones = new ItemStack(Material.BONE, bonesPerMinute);
                            inv.addItem(bones); // Add bones, ignore leftover
                        }
                    }
                }
            }
        }.runTaskTimer(plugin, 200L, 200L); // Check every 10 seconds (200 ticks) for minute change
    }
    
    private boolean hasSpace(Inventory inv) {
        for (ItemStack item : inv.getContents()) {
            if (item == null || item.getType() == Material.AIR) {
                return true;
            }
        }
        return false;
    }
    
    private String locationToString(Location loc) {
        return loc.getWorld().getName() + ":" + loc.getBlockX() + ":" + loc.getBlockY() + ":" + loc.getBlockZ();
    }
    
    private Location stringToLocation(String str) {
        String[] parts = str.split(":");
        if (parts.length != 4) return null;
        org.bukkit.World world = Bukkit.getWorld(parts[0]);
        if (world == null) return null;
        try {
            return new Location(world, Integer.parseInt(parts[1]), Integer.parseInt(parts[2]), Integer.parseInt(parts[3]));
        } catch (NumberFormatException e) {
            return null;
        }
    }
    
    public void loadSpawners() {
        File file = new File(plugin.getDataFolder(), "spawners.yml");
        if (!file.exists()) {
            return;
        }
        
        FileConfiguration config = YamlConfiguration.loadConfiguration(file);
        spawnerInventories.clear();
        playerPlacedSpawners.clear();
        
        if (config.contains("spawners")) {
            for (String locStr : config.getConfigurationSection("spawners").getKeys(false)) {
                Location loc = stringToLocation(locStr);
                if (loc == null) continue;
                
                playerPlacedSpawners.add(locStr);
                
                // Load inventory
                Inventory inv = Bukkit.createInventory(null, 54, "Skeleton Spawner");
                if (config.contains("spawners." + locStr + ".inventory")) {
                    List<ItemStack> items = (List<ItemStack>) config.getList("spawners." + locStr + ".inventory");
                    if (items != null) {
                        for (int i = 0; i < Math.min(items.size(), 54); i++) {
                            if (items.get(i) != null) {
                                inv.setItem(i, items.get(i));
                            }
                        }
                    }
                }
                spawnerInventories.put(locStr, inv);
            }
        }
        
        // Initialize last minute to current minute
        lastMinute = (int) (System.currentTimeMillis() / 60000);
    }
    
    public void saveSpawners() {
        File file = new File(plugin.getDataFolder(), "spawners.yml");
        FileConfiguration config = new YamlConfiguration();
        
        for (String locStr : playerPlacedSpawners) {
            Inventory inv = spawnerInventories.get(locStr);
            if (inv != null) {
                List<ItemStack> items = new ArrayList<>();
                for (int i = 0; i < 54; i++) {
                    ItemStack item = inv.getItem(i);
                    items.add(item != null ? item.clone() : null);
                }
                config.set("spawners." + locStr + ".inventory", items);
            }
        }
        
        try {
            if (!plugin.getDataFolder().exists()) {
                plugin.getDataFolder().mkdirs();
            }
            config.save(file);
        } catch (IOException e) {
            plugin.getLogger().severe("Could not save spawners.yml: " + e.getMessage());
        }
    }
}

