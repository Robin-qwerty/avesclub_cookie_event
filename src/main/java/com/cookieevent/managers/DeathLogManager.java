package com.cookieevent.managers;

import com.cookieevent.CookieEventPlugin;
import com.cookieevent.models.DeathLog;
import org.bukkit.Location;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class DeathLogManager {
    private final CookieEventPlugin plugin;
    private final Map<String, DeathLog> deathLogs;
    // Map: Player UUID -> Pending restore inventory (from /deadlogs inv command)
    private final Map<UUID, ItemStack[]> pendingRestores;
    private int nextDeathId = 1;
    private volatile boolean needsSave = false;
    
    public DeathLogManager(CookieEventPlugin plugin) {
        this.plugin = plugin;
        // These maps are accessed from the main thread and async save tasks.
        // Use concurrent maps to avoid ConcurrentModificationException.
        this.deathLogs = new ConcurrentHashMap<>();
        this.pendingRestores = new ConcurrentHashMap<>();
        loadDeathLogs();
        loadPendingRestores();
        startSaveTask();
    }
    
    public void setPendingRestore(UUID playerUuid, ItemStack[] inventory) {
        // Clone inventory to avoid reference issues
        ItemStack[] clonedInventory = new ItemStack[inventory.length];
        for (int i = 0; i < inventory.length; i++) {
            if (inventory[i] != null) {
                clonedInventory[i] = inventory[i].clone();
            }
        }
        pendingRestores.put(playerUuid, clonedInventory);
        savePendingRestores();
    }
    
    public ItemStack[] getPendingRestore(UUID playerUuid) {
        return pendingRestores.get(playerUuid);
    }
    
    public boolean hasPendingRestore(UUID playerUuid) {
        return pendingRestores.containsKey(playerUuid);
    }
    
    public void clearPendingRestore(UUID playerUuid) {
        pendingRestores.remove(playerUuid);
        savePendingRestores();
    }
    
    public void logDeath(UUID playerUuid, String playerName, Location deathLocation, ItemStack[] inventory, String deathCause) {
        // Generate sequential death ID (001, 002, etc.)
        String deathId = String.format("%03d", nextDeathId++);
        long timestamp = System.currentTimeMillis();
        
        // Clone inventory to avoid reference issues
        ItemStack[] clonedInventory = new ItemStack[inventory.length];
        for (int i = 0; i < inventory.length; i++) {
            if (inventory[i] != null) {
                clonedInventory[i] = inventory[i].clone();
            }
        }
        
        DeathLog deathLog = new DeathLog(deathId, playerUuid, playerName, deathLocation.clone(), clonedInventory, timestamp, deathCause);
        deathLogs.put(deathId, deathLog);
        needsSave = true;
    }
    
    public DeathLog getDeathLog(String deathId) {
        // Try exact match first
        DeathLog log = deathLogs.get(deathId);
        if (log != null) {
            return log;
        }
        
        // Try to parse as number and format as 3-digit string (e.g., "1" -> "001")
        try {
            int id = Integer.parseInt(deathId);
            String formattedId = String.format("%03d", id);
            return deathLogs.get(formattedId);
        } catch (NumberFormatException e) {
            // Not a number, return null
            return null;
        }
    }
    
    public List<DeathLog> getAllDeathLogs() {
        return new ArrayList<>(deathLogs.values());
    }
    
    public List<DeathLog> getDeathLogsByPlayer(UUID playerUuid) {
        List<DeathLog> playerLogs = new ArrayList<>();
        for (DeathLog log : deathLogs.values()) {
            if (log.getPlayerUuid().equals(playerUuid)) {
                playerLogs.add(log);
            }
        }
        return playerLogs;
    }
    
    private void loadDeathLogs() {
        File file = new File(plugin.getDataFolder(), "deathlogs.yml");
        if (!file.exists()) {
            return;
        }
        
        FileConfiguration config = YamlConfiguration.loadConfiguration(file);
        deathLogs.clear();
        
        // Load next death ID
        nextDeathId = config.getInt("next_death_id", 1);
        
        if (config.contains("deaths")) {
            org.bukkit.configuration.ConfigurationSection deathsSection = config.getConfigurationSection("deaths");
            if (deathsSection != null) {
                for (String deathId : deathsSection.getKeys(false)) {
                    if (deathId == null) continue;
                    String path = "deaths." + deathId;
                    
                    String playerUuidStr = config.getString(path + ".player_uuid");
                    if (playerUuidStr == null || playerUuidStr.isEmpty()) {
                        plugin.getLogger().warning("Empty player UUID in deathlogs.yml for death " + deathId + ", skipping.");
                        continue;
                    }
                    
                    try {
                        UUID playerUuid = UUID.fromString(playerUuidStr);
                        String playerName = config.getString(path + ".player_name");
                        long timestamp = config.getLong(path + ".timestamp");
                        String deathCause = config.getString(path + ".death_cause", "Unknown");
                        
                        // Load location
                        String worldName = config.getString(path + ".location.world");
                        double x = config.getDouble(path + ".location.x");
                        double y = config.getDouble(path + ".location.y");
                        double z = config.getDouble(path + ".location.z");
                        float yaw = (float) config.getDouble(path + ".location.yaw", 0.0);
                        float pitch = (float) config.getDouble(path + ".location.pitch", 0.0);
                        Location location = new Location(
                            org.bukkit.Bukkit.getWorld(worldName),
                            x, y, z, yaw, pitch
                        );
                        
                        // Load inventory
                        ItemStack[] inventory = new ItemStack[41]; // 36 inventory + 4 armor + 1 offhand
                        if (config.contains(path + ".inventory")) {
                            List<?> invList = config.getList(path + ".inventory");
                            if (invList != null) {
                                for (int i = 0; i < Math.min(invList.size(), inventory.length); i++) {
                                    Object itemObj = invList.get(i);
                                    if (itemObj != null) {
                                        inventory[i] = (ItemStack) itemObj;
                                    }
                                }
                            }
                        }
                        
                        DeathLog deathLog = new DeathLog(deathId, playerUuid, playerName, location, inventory, timestamp, deathCause);
                        deathLogs.put(deathId, deathLog);
                    } catch (IllegalArgumentException e) {
                        plugin.getLogger().warning("Invalid player UUID in deathlogs.yml for death " + deathId + ": " + playerUuidStr);
                    } catch (Exception e) {
                        plugin.getLogger().warning("Error loading death log " + deathId + ": " + e.getMessage());
                    }
                }
            }
        }
    }
    
    public void saveDeathLogs() {
        if (!needsSave) return;
        
        File file = new File(plugin.getDataFolder(), "deathlogs.yml");
        FileConfiguration config = new YamlConfiguration();
        
        // Save next death ID
        config.set("next_death_id", nextDeathId);
        
        for (DeathLog log : deathLogs.values()) {
            String path = "deaths." + log.getDeathId();
            
            config.set(path + ".player_uuid", log.getPlayerUuid().toString());
            config.set(path + ".player_name", log.getPlayerName());
            config.set(path + ".timestamp", log.getTimestamp());
            config.set(path + ".death_cause", log.getDeathCause());
            
            // Save location
            Location loc = log.getDeathLocation();
            config.set(path + ".location.world", loc.getWorld() != null ? loc.getWorld().getName() : "world");
            config.set(path + ".location.x", loc.getX());
            config.set(path + ".location.y", loc.getY());
            config.set(path + ".location.z", loc.getZ());
            config.set(path + ".location.yaw", loc.getYaw());
            config.set(path + ".location.pitch", loc.getPitch());
            
            // Save inventory
            List<ItemStack> invList = new ArrayList<>();
            for (ItemStack item : log.getInventory()) {
                invList.add(item);
            }
            config.set(path + ".inventory", invList);
        }
        
        try {
            if (!plugin.getDataFolder().exists()) {
                plugin.getDataFolder().mkdirs();
            }
            config.save(file);
            needsSave = false;
        } catch (IOException e) {
            plugin.getLogger().severe("Could not save deathlogs.yml: " + e.getMessage());
        }
    }
    
    private void startSaveTask() {
        // Save death logs every 30 seconds asynchronously
        new BukkitRunnable() {
            @Override
            public void run() {
                saveDeathLogs();
            }
        }.runTaskTimerAsynchronously(plugin, 600L, 600L); // Every 30 seconds (600 ticks)
    }
    
    private void loadPendingRestores() {
        File file = new File(plugin.getDataFolder(), "pending_restores.yml");
        if (!file.exists()) {
            return;
        }
        
        FileConfiguration config = YamlConfiguration.loadConfiguration(file);
        pendingRestores.clear();
        
        if (config.contains("restores")) {
            org.bukkit.configuration.ConfigurationSection restoresSection = config.getConfigurationSection("restores");
            if (restoresSection != null) {
                for (String uuidStr : restoresSection.getKeys(false)) {
                    if (uuidStr == null || uuidStr.isEmpty()) {
                        continue;
                    }
                    try {
                        UUID playerUuid = UUID.fromString(uuidStr);
                        String path = "restores." + uuidStr;
                        
                        // Load inventory
                        ItemStack[] inventory = new ItemStack[41]; // 36 inventory + 4 armor + 1 offhand
                        if (config.contains(path + ".inventory")) {
                            List<?> invList = config.getList(path + ".inventory");
                            if (invList != null) {
                                for (int i = 0; i < Math.min(invList.size(), inventory.length); i++) {
                                    Object itemObj = invList.get(i);
                                    if (itemObj != null) {
                                        inventory[i] = (ItemStack) itemObj;
                                    }
                                }
                            }
                        }
                        
                        pendingRestores.put(playerUuid, inventory);
                    } catch (IllegalArgumentException e) {
                        plugin.getLogger().warning("Invalid UUID in pending_restores.yml: " + uuidStr);
                    }
                }
            }
        }
    }
    
    public void savePendingRestores() {
        File file = new File(plugin.getDataFolder(), "pending_restores.yml");
        FileConfiguration config = new YamlConfiguration();
        
        for (Map.Entry<UUID, ItemStack[]> entry : pendingRestores.entrySet()) {
            String path = "restores." + entry.getKey().toString();
            
            // Save inventory
            List<ItemStack> invList = new ArrayList<>();
            for (ItemStack item : entry.getValue()) {
                invList.add(item);
            }
            config.set(path + ".inventory", invList);
        }
        
        try {
            if (!plugin.getDataFolder().exists()) {
                plugin.getDataFolder().mkdirs();
            }
            config.save(file);
        } catch (IOException e) {
            plugin.getLogger().severe("Could not save pending_restores.yml: " + e.getMessage());
        }
    }
}

