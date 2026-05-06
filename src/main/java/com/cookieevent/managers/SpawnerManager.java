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
import java.util.concurrent.ConcurrentHashMap;

public class SpawnerManager {
    private final CookieEventPlugin plugin;
    private final ConfigManager configManager;
    private final Map<String, Inventory> spawnerInventories; // Location string -> Inventory
    private final Set<String> playerPlacedSpawners; // Location strings of player-placed spawners
    private final Map<String, UUID> spawnerOwners; // Location string -> Player UUID who placed it
    private TeamManager teamManager; // Will be set after initialization
    private int lastMinute = -1; // Track last minute on server clock
    
    public SpawnerManager(CookieEventPlugin plugin, ConfigManager configManager) {
        this.plugin = plugin;
        this.configManager = configManager;
        // Accessed from main thread (events + generation) and async save scheduling
        this.spawnerInventories = new ConcurrentHashMap<>();
        this.playerPlacedSpawners = ConcurrentHashMap.newKeySet();
        this.spawnerOwners = new ConcurrentHashMap<>();
        loadSpawners();
        startGenerationTask();
        startSaveTask(); // Batch save task
    }
    
    public void setTeamManager(TeamManager teamManager) {
        this.teamManager = teamManager;
    }
    
    private void startSaveTask() {
        // Save spawners every 5 minutes.
        // IMPORTANT: Snapshot inventory contents on the main thread, then write YAML asynchronously.
        new org.bukkit.scheduler.BukkitRunnable() {
            @Override
            public void run() {
                requestSave();
            }
        }.runTaskTimer(plugin, 6000L, 6000L); // Every 5 minutes, sync snapshot scheduling
    }

    /**
     * Request a save: capture a safe snapshot on the main thread, then write to disk async.
     */
    public void requestSave() {
        // Ensure snapshot is taken on the main thread (Inventory access is not thread-safe).
        if (!Bukkit.isPrimaryThread()) {
            Bukkit.getScheduler().runTask(plugin, this::requestSave);
            return;
        }

        final Map<String, UUID> ownersSnapshot = new HashMap<>(spawnerOwners);
        final Set<String> placedSnapshot = new HashSet<>(playerPlacedSpawners);
        final Map<String, List<ItemStack>> inventorySnapshot = new HashMap<>();

        for (String locStr : placedSnapshot) {
            Inventory inv = spawnerInventories.get(locStr);
            if (inv == null) continue;
            List<ItemStack> items = new ArrayList<>(54);
            for (int i = 0; i < 54; i++) {
                ItemStack item = inv.getItem(i);
                items.add(item != null ? item.clone() : null);
            }
            inventorySnapshot.put(locStr, items);
        }

        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> saveSpawnersSnapshot(placedSnapshot, ownersSnapshot, inventorySnapshot));
    }
    
    public void registerPlayerPlacedSpawner(Location location, org.bukkit.entity.Player player) {
        String locStr = locationToString(location);
        playerPlacedSpawners.add(locStr);
        spawnerOwners.put(locStr, player.getUniqueId());
        spawnerInventories.put(locStr, Bukkit.createInventory(null, 54, "Skeleton Spawner")); // Double chest = 54 slots
        // Don't save immediately, batch saves
    }
    
    public boolean isPlayerPlacedSpawner(Location location) {
        return playerPlacedSpawners.contains(locationToString(location));
    }
    
    public void removeSpawner(Location location) {
        String locStr = locationToString(location);
        playerPlacedSpawners.remove(locStr);
        spawnerOwners.remove(locStr);
        spawnerInventories.remove(locStr);
        // Don't save immediately, batch saves
    }
    
    public boolean canAccessSpawner(Location location, org.bukkit.entity.Player player) {
        String locStr = locationToString(location);
        UUID ownerUuid = spawnerOwners.get(locStr);
        
        // If spawner is not player-placed, anyone can access it
        if (ownerUuid == null || !playerPlacedSpawners.contains(locStr)) {
            return true;
        }
        
        // Admin bypass
        if (player.hasPermission("cookieevent.admin.spawner") || player.isOp()) {
            return true;
        }
        
        // Owner can always access
        if (ownerUuid.equals(player.getUniqueId())) {
            return true;
        }
        
        // Check if player is in the same team as owner
        if (teamManager != null) {
            com.cookieevent.models.Team playerTeam = teamManager.getPlayerTeam(player);
            com.cookieevent.models.Team ownerTeam = teamManager.getPlayerTeam(ownerUuid);
            
            if (playerTeam != null && ownerTeam != null && playerTeam.getName().equals(ownerTeam.getName())) {
                return true;
            }
        }
        
        return false;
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
                
                int defaultBonesPerMinute = configManager.getConfig().getInt("spawner.bones_per_minute", 10);
                boolean teamSizeBased = configManager.getConfig().getBoolean("spawner.teamsizebasedgenerating", false);
                
                // Cache online players list to avoid repeated calls
                java.util.List<Player> onlinePlayers = new java.util.ArrayList<>(Bukkit.getOnlinePlayers());
                
                // Group spawners by team and limit to first 20 per team
                Map<String, java.util.List<String>> teamSpawners = new HashMap<>(); // teamName -> list of spawner location strings
                java.util.List<String> noTeamSpawners = new java.util.ArrayList<>(); // Spawners for players not in teams
                
                // First pass: group spawners by team
                for (String locStr : new HashSet<>(playerPlacedSpawners)) {
                    UUID ownerUuid = spawnerOwners.get(locStr);
                    if (ownerUuid != null && teamManager != null) {
                        com.cookieevent.models.Team ownerTeam = teamManager.getPlayerTeam(ownerUuid);
                        if (ownerTeam != null) {
                            String teamName = ownerTeam.getName();
                            teamSpawners.computeIfAbsent(teamName, k -> new java.util.ArrayList<>()).add(locStr);
                        } else {
                            // Player not in a team - treat as individual (limit 20 per player)
                            noTeamSpawners.add(locStr);
                        }
                    } else {
                        // No owner or team manager - treat as no team
                        noTeamSpawners.add(locStr);
                    }
                }
                
                // Second pass: for each team, only keep first 20 spawners
                Set<String> activeSpawners = new HashSet<>();
                for (Map.Entry<String, java.util.List<String>> entry : teamSpawners.entrySet()) {
                    java.util.List<String> spawners = entry.getValue();
                    // Sort by location string for consistent ordering (first 20 will always be the same)
                    Collections.sort(spawners);
                    // Take only first 20
                    int limit = Math.min(20, spawners.size());
                    for (int i = 0; i < limit; i++) {
                        activeSpawners.add(spawners.get(i));
                    }
                }
                
                // For players not in teams, group by owner and limit to 20 per player
                Map<UUID, java.util.List<String>> playerSpawners = new HashMap<>();
                for (String locStr : noTeamSpawners) {
                    UUID ownerUuid = spawnerOwners.get(locStr);
                    if (ownerUuid != null) {
                        playerSpawners.computeIfAbsent(ownerUuid, k -> new java.util.ArrayList<>()).add(locStr);
                    }
                }
                // Limit to 20 per player
                for (Map.Entry<UUID, java.util.List<String>> entry : playerSpawners.entrySet()) {
                    java.util.List<String> spawners = entry.getValue();
                    Collections.sort(spawners);
                    int limit = Math.min(20, spawners.size());
                    for (int i = 0; i < limit; i++) {
                        activeSpawners.add(spawners.get(i));
                    }
                }
                
                // Generate bones only for active spawners (first 20 per team/player)
                for (String locStr : activeSpawners) {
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
                    
                    // Determine bones per minute based on team size if enabled
                    int bonesPerMinute = defaultBonesPerMinute;
                    if (teamSizeBased && teamManager != null) {
                        UUID ownerUuid = spawnerOwners.get(locStr);
                        if (ownerUuid != null) {
                            com.cookieevent.models.Team ownerTeam = teamManager.getPlayerTeam(ownerUuid);
                            if (ownerTeam != null) {
                                int teamSize = ownerTeam.getMemberCount();
                                // Get bones per minute for this team size from config
                                String configKey = "spawner.teamsize." + teamSize;
                                if (configManager.getConfig().contains(configKey)) {
                                    String configValue = configManager.getConfig().getString(configKey, String.valueOf(defaultBonesPerMinute));
                                    
                                    // Check if it's a percentage modifier (e.g., "-10%" or "+5%")
                                    if (configValue != null && configValue.trim().endsWith("%")) {
                                        try {
                                            double percentage = Double.parseDouble(configValue.trim().replace("%", ""));
                                            // Calculate: base * (1 + percentage/100)
                                            // e.g., -10% = base * 0.9, +5% = base * 1.05
                                            double result = defaultBonesPerMinute * (1.0 + percentage / 100.0);
                                            bonesPerMinute = Math.max(1, (int) Math.round(result)); // Ensure at least 1
                                        } catch (NumberFormatException e) {
                                            // Invalid percentage format, use default
                                            bonesPerMinute = defaultBonesPerMinute;
                                        }
                                    } else {
                                        // Direct number value
                                        bonesPerMinute = configManager.getConfig().getInt(configKey, defaultBonesPerMinute);
                                        // Ensure at least 1
                                        if (bonesPerMinute < 1) {
                                            bonesPerMinute = 1;
                                        }
                                    }
                                } else {
                                    // Fallback to default if team size not configured
                                    bonesPerMinute = defaultBonesPerMinute;
                                }
                            }
                        }
                    }
                    
                    // Final safety check: ensure bonesPerMinute is at least 1
                    if (bonesPerMinute < 1) {
                        bonesPerMinute = 1;
                    }
                    
                    // Check for hopper below spawner
                    Location hopperLocation = location.clone().add(0, -1, 0);
                    Block hopperBlock = hopperLocation.getBlock();
                    boolean bonesAddedToHopper = false;
                    
                    if (hopperBlock.getType() == Material.HOPPER) {
                        org.bukkit.block.Hopper hopper = (org.bukkit.block.Hopper) hopperBlock.getState();
                        org.bukkit.inventory.Inventory hopperInv = hopper.getInventory();
                        
                        // Check if hopper has space
                        if (hasSpace(hopperInv)) {
                            ItemStack bones = new ItemStack(Material.BONE, bonesPerMinute);
                            java.util.HashMap<Integer, ItemStack> leftover = hopperInv.addItem(bones);
                            
                            if (leftover.isEmpty() || leftover.get(0).getAmount() < bonesPerMinute) {
                                // Successfully added to hopper (all or some)
                                bonesAddedToHopper = true;
                                
                                // If there's leftover, add remaining to spawner inventory
                                if (!leftover.isEmpty() && leftover.get(0).getAmount() > 0) {
                                    Inventory inv = spawnerInventories.get(locStr);
                                    if (inv != null && hasSpace(inv)) {
                                        inv.addItem(leftover.get(0));
                                    }
                                }
                            }
                        }
                    }
                    
                    // If bones weren't added to hopper, add to spawner inventory
                    if (!bonesAddedToHopper) {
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
        spawnerOwners.clear();
        
        if (config.contains("spawners")) {
            org.bukkit.configuration.ConfigurationSection spawnersSection = config.getConfigurationSection("spawners");
            if (spawnersSection != null) {
                for (String locStr : spawnersSection.getKeys(false)) {
                    if (locStr == null) continue;
                    Location loc = stringToLocation(locStr);
                    if (loc == null) continue;
                    
                    playerPlacedSpawners.add(locStr);
                    
                    // Load owner UUID
                    if (config.contains("spawners." + locStr + ".owner")) {
                        String ownerUuidStr = config.getString("spawners." + locStr + ".owner");
                        if (ownerUuidStr != null && !ownerUuidStr.isEmpty()) {
                            try {
                                UUID ownerUuid = UUID.fromString(ownerUuidStr);
                                spawnerOwners.put(locStr, ownerUuid);
                            } catch (IllegalArgumentException e) {
                                plugin.getLogger().warning("Invalid UUID in spawners.yml for " + locStr + ": " + ownerUuidStr);
                            }
                        } else {
                            plugin.getLogger().warning("Empty UUID in spawners.yml for " + locStr + ", skipping owner.");
                        }
                    }
                    
                    // Load inventory
                    Inventory inv = Bukkit.createInventory(null, 54, "Skeleton Spawner");
                    if (config.contains("spawners." + locStr + ".inventory")) {
                        List<?> itemsList = config.getList("spawners." + locStr + ".inventory");
                        if (itemsList != null) {
                            for (int i = 0; i < Math.min(itemsList.size(), 54); i++) {
                                Object itemObj = itemsList.get(i);
                                if (itemObj instanceof ItemStack) {
                                    inv.setItem(i, (ItemStack) itemObj);
                                }
                            }
                        }
                    }
                    spawnerInventories.put(locStr, inv);
                }
            }
        }
        
        // Initialize last minute to current minute
        lastMinute = (int) (System.currentTimeMillis() / 60000);
    }
    
    public void saveSpawners() {
        // Backwards-compatible entry point: do a safe snapshot + async write.
        requestSave();
    }

    private void saveSpawnersSnapshot(Set<String> placedSnapshot, Map<String, UUID> ownersSnapshot, Map<String, List<ItemStack>> inventorySnapshot) {
        File file = new File(plugin.getDataFolder(), "spawners.yml");
        FileConfiguration config = new YamlConfiguration();
        
        for (String locStr : placedSnapshot) {
            // Save owner UUID
            UUID ownerUuid = ownersSnapshot.get(locStr);
            if (ownerUuid != null) {
                config.set("spawners." + locStr + ".owner", ownerUuid.toString());
            }
            
            List<ItemStack> items = inventorySnapshot.get(locStr);
            if (items != null) {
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

