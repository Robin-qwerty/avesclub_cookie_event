package com.cookieevent.managers;

import com.cookieevent.CookieEventPlugin;
import com.cookieevent.models.Team;
import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldguard.WorldGuard;
import com.sk89q.worldguard.protection.regions.ProtectedCuboidRegion;
import com.sk89q.worldguard.protection.regions.ProtectedRegion;
import com.sk89q.worldguard.protection.regions.RegionContainer;
import com.sk89q.worldguard.protection.flags.Flags;
import com.sk89q.worldguard.protection.flags.RegionGroup;
import com.sk89q.worldguard.protection.flags.StateFlag;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class RegionManager {
    private final CookieEventPlugin plugin;
    private final TeamManager teamManager;
    private ConfigManager configManager;
    // Map: teamName -> WorldGuard region name
    private final Map<String, String> teamRegionNames;
    // Map: teamName -> center location of claim
    private final Map<String, Location> teamClaimCenters;
    private volatile boolean needsSave = false;
    private boolean worldGuardAvailable = false;
    
    public RegionManager(CookieEventPlugin plugin, TeamManager teamManager) {
        this.plugin = plugin;
        this.teamManager = teamManager;
        // Accessed from main thread (claim/unclaim) and async save task
        this.teamRegionNames = new ConcurrentHashMap<>();
        this.teamClaimCenters = new ConcurrentHashMap<>();
        
        // Check if WorldGuard is available
        if (plugin.getServer().getPluginManager().getPlugin("WorldGuard") != null) {
            try {
                WorldGuard.getInstance(); // Test if API is accessible
                worldGuardAvailable = true;
                plugin.getLogger().info("WorldGuard integration enabled!");
            } catch (Exception e) {
                plugin.getLogger().warning("WorldGuard plugin found but API not accessible: " + e.getMessage());
                worldGuardAvailable = false;
            }
        } else {
            plugin.getLogger().warning("WorldGuard not found! Region protection will not work properly.");
            worldGuardAvailable = false;
        }
        
        loadRegions();
        startSaveTask();
    }
    
    public void setConfigManager(ConfigManager configManager) {
        this.configManager = configManager;
    }
    
    public boolean isWorldGuardAvailable() {
        return worldGuardAvailable;
    }

    /**
     * Claim a 7x7 chunk region centered on the player's current chunk using WorldGuard
     */
    public boolean claimRegion(Player player) {
        if (!worldGuardAvailable) {
            return false;
        }
        
        Team team = teamManager.getPlayerTeam(player);
        if (team == null) {
            return false; // Player not in a team
        }

        if (!team.isOwner(player.getUniqueId())) {
            return false; // Only team owner can claim
        }

        Location loc = player.getLocation();
        
        // Check if player is within 500 blocks of spawn
        if (configManager != null) {
            Location spawnLocation = configManager.getSpawnLocation();
            if (spawnLocation != null && spawnLocation.getWorld() != null) {
                if (loc.getWorld().equals(spawnLocation.getWorld())) {
                    double distance = loc.distance(spawnLocation);
                    if (distance < 500) {
                        return false; // Too close to spawn
                    }
                }
            }
        }
        
        Chunk centerChunk = loc.getChunk();
        int centerX = centerChunk.getX();
        int centerZ = centerChunk.getZ();
        String worldName = loc.getWorld().getName();
        String teamName = team.getName();
        
        // Check if team already has a claim
        if (teamRegionNames.containsKey(teamName)) {
            return false; // Team already has a claim
        }
        
        // Check distance to other team's claim centers (prevent claiming too close)
        double minDistance = 200.0; // Minimum distance between claim centers in blocks
        Location newCenter = new Location(loc.getWorld(), centerX * 16 + 8, loc.getY(), centerZ * 16 + 8);
        
        for (Map.Entry<String, Location> entry : teamClaimCenters.entrySet()) {
            String otherTeamName = entry.getKey();
            if (otherTeamName.equals(teamName)) {
                continue; // Skip own team
            }
            
            Location otherCenter = entry.getValue();
            if (otherCenter != null && otherCenter.getWorld().equals(loc.getWorld())) {
                double distance = newCenter.distance(otherCenter);
                if (distance < minDistance) {
                    return false; // Too close to another team's claim
                }
            }
        }

        // Create WorldGuard region (7x7 chunks = 112x112 blocks)
        // Calculate region bounds
        int minX = (centerX - 3) * 16;
        int maxX = (centerX + 3) * 16 + 15;
        int minZ = (centerZ - 3) * 16;
        int maxZ = (centerZ + 3) * 16 + 15;
        int minY = 0; // From bedrock
        int maxY = 320; // To build limit
        
        try {
            RegionContainer container = WorldGuard.getInstance().getPlatform().getRegionContainer();
            com.sk89q.worldedit.world.World wgWorld = BukkitAdapter.adapt(loc.getWorld());
            com.sk89q.worldguard.protection.managers.RegionManager regions = container.get(wgWorld);
            
            if (regions == null) {
                plugin.getLogger().warning("Could not get WorldGuard region manager for world: " + worldName);
                return false;
            }
            
            // Check for overlapping regions
            BlockVector3 min = BlockVector3.at(minX, minY, minZ);
            BlockVector3 max = BlockVector3.at(maxX, maxY, maxZ);
            
            for (ProtectedRegion existingRegion : regions.getRegions().values()) {
                BlockVector3 exMin = existingRegion.getMinimumPoint();
                BlockVector3 exMax = existingRegion.getMaximumPoint();
                if (boxesIntersect(min, max, exMin, exMax)) {
                    // Check if it's another team's region
                    String existingTeam = getTeamForRegion(existingRegion.getId());
                    if (existingTeam != null && !existingTeam.equals(teamName)) {
                        return false; // Overlaps with another team's region
                    }
                }
            }
            
            // Create region name (team name with prefix to avoid conflicts)
            String regionName = "team_" + teamName.toLowerCase().replaceAll("[^a-z0-9_]", "_");
            
            // Create the region
            ProtectedCuboidRegion region = new ProtectedCuboidRegion(regionName, min, max);
            
            // Set flags - deny all for non-members, allow all for members
            // We'll use members list to allow team members
            for (UUID memberId : team.getMembers()) {
                region.getMembers().addPlayer(memberId);
            }
            
            // Set flags - deny block break/place for non-members
            region.setFlag(Flags.BLOCK_BREAK, StateFlag.State.DENY);
            region.setFlag(Flags.BLOCK_BREAK.getRegionGroupFlag(), RegionGroup.NON_MEMBERS);
            region.setFlag(Flags.BLOCK_PLACE, StateFlag.State.DENY);
            region.setFlag(Flags.BLOCK_PLACE.getRegionGroupFlag(), RegionGroup.NON_MEMBERS);
            region.setFlag(Flags.USE, StateFlag.State.DENY);
            region.setFlag(Flags.USE.getRegionGroupFlag(), RegionGroup.NON_MEMBERS);
            region.setFlag(Flags.INTERACT, StateFlag.State.DENY);
            region.setFlag(Flags.INTERACT.getRegionGroupFlag(), RegionGroup.NON_MEMBERS);
            // Don't set DAMAGE_ANIMALS flag - let our custom listener handle all entity damage
            // This allows team members to damage animals, and our listener blocks protected entities

            // Explosion protection (esp. creepers)
            region.setFlag(Flags.CREEPER_EXPLOSION, StateFlag.State.DENY);
            region.setFlag(Flags.TNT, StateFlag.State.DENY);
            region.setFlag(Flags.OTHER_EXPLOSION, StateFlag.State.DENY);
            
            // Add region to WorldGuard
            regions.addRegion(region);
            
            // Store region name and center
            teamRegionNames.put(teamName, regionName);
            teamClaimCenters.put(teamName, newCenter);
            
            needsSave = true;
            return true;
        } catch (Exception e) {
            plugin.getLogger().severe("Error creating WorldGuard region: " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }

    /**
     * Unclaim all chunks for a team
     */
    public boolean unclaimRegion(Player player) {
        if (!worldGuardAvailable) {
            return false;
        }
        
        Team team = teamManager.getPlayerTeam(player);
        if (team == null) {
            return false; // Player not in a team
        }

        if (!team.isOwner(player.getUniqueId())) {
            return false; // Only team owner can unclaim
        }

        return unclaimTeamRegion(team.getName());
    }
    
    /**
     * Unclaim a team's region (admin or team owner)
     */
    public boolean unclaimTeamRegion(String teamName) {
        if (!worldGuardAvailable) {
            return false;
        }
        
        String regionName = teamRegionNames.remove(teamName);
        if (regionName == null) {
            return false; // Team has no claim
        }
        
        Location center = teamClaimCenters.remove(teamName);
        
        try {
            // Remove the region from the world it was created in (based on stored center)
            RegionContainer container = WorldGuard.getInstance().getPlatform().getRegionContainer();
            org.bukkit.World bukkitWorld = (center != null) ? center.getWorld() : null;
            if (bukkitWorld == null) {
                // Fallback: try default world
                bukkitWorld = plugin.getServer().getWorlds().isEmpty() ? null : plugin.getServer().getWorlds().get(0);
            }
            if (bukkitWorld != null) {
                com.sk89q.worldedit.world.World wgWorld = BukkitAdapter.adapt(bukkitWorld);
                com.sk89q.worldguard.protection.managers.RegionManager regions = container.get(wgWorld);
                if (regions != null && regions.hasRegion(regionName)) {
                    regions.removeRegion(regionName);
                }
            }
            
            needsSave = true;
            return true;
        } catch (Exception e) {
            plugin.getLogger().severe("Error removing WorldGuard region: " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }

    /**
     * Unclaim all regions for a team (called when team becomes empty)
     */
    public void unclaimTeamRegions(String teamName) {
        unclaimTeamRegion(teamName);
    }
    
    /**
     * Get team name for a WorldGuard region
     */
    private String getTeamForRegion(String regionName) {
        for (Map.Entry<String, String> entry : teamRegionNames.entrySet()) {
            if (entry.getValue().equals(regionName)) {
                return entry.getKey();
            }
        }
        return null;
    }

    /**
     * Check if a location is in a claimed region
     */
    public boolean isInClaimedRegion(Location location) {
        if (!worldGuardAvailable) {
            return false;
        }
        
        try {
            RegionContainer container = WorldGuard.getInstance().getPlatform().getRegionContainer();
            com.sk89q.worldedit.world.World wgWorld = BukkitAdapter.adapt(location.getWorld());
            com.sk89q.worldguard.protection.managers.RegionManager regions = container.get(wgWorld);
            
            if (regions == null) {
                return false;
            }
            
            BlockVector3 point = BlockVector3.at(location.getBlockX(), location.getBlockY(), location.getBlockZ());
            
            for (String regionName : teamRegionNames.values()) {
                ProtectedRegion region = regions.getRegion(regionName);
                if (region != null && region.contains(point)) {
                    return true;
                }
            }
        } catch (Exception e) {
            // Error checking region, return false
        }
        
        return false;
    }

    /**
     * Get the team that owns the region at this location, or null if not claimed
     */
    public String getClaimingTeam(Location location) {
        if (!worldGuardAvailable) {
            return null;
        }
        
        try {
            RegionContainer container = WorldGuard.getInstance().getPlatform().getRegionContainer();
            com.sk89q.worldedit.world.World wgWorld = BukkitAdapter.adapt(location.getWorld());
            com.sk89q.worldguard.protection.managers.RegionManager regions = container.get(wgWorld);
            
            if (regions == null) {
                return null;
            }
            
            BlockVector3 point = BlockVector3.at(location.getBlockX(), location.getBlockY(), location.getBlockZ());
            
            for (Map.Entry<String, String> entry : teamRegionNames.entrySet()) {
                ProtectedRegion region = regions.getRegion(entry.getValue());
                if (region != null && region.contains(point)) {
                    return entry.getKey();
                }
            }
        } catch (Exception e) {
            // Error checking region, return null
        }
        
        return null;
    }

    private boolean boxesIntersect(BlockVector3 aMin, BlockVector3 aMax, BlockVector3 bMin, BlockVector3 bMax) {
        return aMin.x() <= bMax.x() && aMax.x() >= bMin.x()
            && aMin.y() <= bMax.y() && aMax.y() >= bMin.y()
            && aMin.z() <= bMax.z() && aMax.z() >= bMin.z();
    }

    /**
     * Check if a player can interact in this region (is team member or admin)
     */
    public boolean canInteract(Location location, Player player) {
        if (!worldGuardAvailable) {
            return true; // If WorldGuard not available, allow interaction
        }
        
        String claimingTeam = getClaimingTeam(location);
        if (claimingTeam == null) {
            return true; // Not claimed, anyone can interact
        }

        // Admin bypass
        if (player.hasPermission("cookieevent.admin.region") || player.isOp()) {
            return true;
        }

        Team playerTeam = teamManager.getPlayerTeam(player);
        if (playerTeam == null) {
            return false; // Player not in a team, can't interact
        }

        return playerTeam.getName().equals(claimingTeam);
    }

    /**
     * Check if a player is in their own team's claimed region
     */
    public boolean isInOwnRegion(Location location, Player player) {
        Team playerTeam = teamManager.getPlayerTeam(player);
        if (playerTeam == null) {
            return false;
        }

        String claimingTeam = getClaimingTeam(location);
        return claimingTeam != null && claimingTeam.equals(playerTeam.getName());
    }
    
    /**
     * Get the center location of a team's claim
     */
    public Location getTeamClaimCenter(String teamName) {
        return teamClaimCenters.get(teamName);
    }
    
    /**
     * Get all teams with claims
     */
    public Set<String> getTeamsWithClaims() {
        return new HashSet<>(teamRegionNames.keySet());
    }
    
    /**
     * Update WorldGuard region members when a player joins a team
     */
    public void updateRegionMembers(String teamName, com.cookieevent.models.Team team) {
        if (!worldGuardAvailable) {
            return;
        }
        
        String regionName = teamRegionNames.get(teamName);
        if (regionName == null) {
            return; // Team has no claim
        }
        
        try {
            RegionContainer container = WorldGuard.getInstance().getPlatform().getRegionContainer();
            
            // Update region in all loaded worlds
            for (org.bukkit.World bukkitWorld : plugin.getServer().getWorlds()) {
                com.sk89q.worldedit.world.World wgWorld = BukkitAdapter.adapt(bukkitWorld);
                com.sk89q.worldguard.protection.managers.RegionManager regions = container.get(wgWorld);
                if (regions != null && regions.hasRegion(regionName)) {
                    ProtectedRegion region = regions.getRegion(regionName);
                    if (region != null) {
                        // Clear existing members and add all current team members
                        // Collect existing player UUIDs first to avoid concurrent modification
                        java.util.Set<UUID> existingPlayerUuids = new java.util.HashSet<>();
                        for (String playerName : region.getMembers().getPlayers()) {
                            // Try to get UUID from player name (WorldGuard stores by name)
                            org.bukkit.OfflinePlayer offlinePlayer = plugin.getServer().getOfflinePlayer(playerName);
                            if (offlinePlayer != null) {
                                existingPlayerUuids.add(offlinePlayer.getUniqueId());
                            }
                        }
                        // Also check UUID-based members
                        for (UUID uuid : region.getMembers().getUniqueIds()) {
                            existingPlayerUuids.add(uuid);
                        }
                        // Remove all existing players
                        for (UUID uuid : existingPlayerUuids) {
                            region.getMembers().removePlayer(uuid);
                        }
                        // Add all current team members
                        for (UUID memberId : team.getMembers()) {
                            region.getMembers().addPlayer(memberId);
                        }
                    }
                }
            }
        } catch (Exception e) {
            plugin.getLogger().warning("Error updating WorldGuard region members for team " + teamName + ": " + e.getMessage());
        }
    }
    
    /**
     * Remove a player from all WorldGuard regions (when they leave a team)
     */
    public void removePlayerFromRegions(UUID playerUuid) {
        if (!worldGuardAvailable) {
            return;
        }
        
        try {
            RegionContainer container = WorldGuard.getInstance().getPlatform().getRegionContainer();
            
            // Remove player from all regions in all worlds
            for (org.bukkit.World bukkitWorld : plugin.getServer().getWorlds()) {
                com.sk89q.worldedit.world.World wgWorld = BukkitAdapter.adapt(bukkitWorld);
                com.sk89q.worldguard.protection.managers.RegionManager regions = container.get(wgWorld);
                if (regions != null) {
                    for (ProtectedRegion region : regions.getRegions().values()) {
                        if (region.getMembers().contains(playerUuid)) {
                            region.getMembers().removePlayer(playerUuid);
                        }
                    }
                }
            }
        } catch (Exception e) {
            plugin.getLogger().warning("Error removing player from WorldGuard regions: " + e.getMessage());
        }
    }

    private void startSaveTask() {
        new org.bukkit.scheduler.BukkitRunnable() {
            @Override
            public void run() {
                saveRegions();
            }
        }.runTaskTimerAsynchronously(plugin, 600L, 600L); // Every 30 seconds
    }

    public void loadRegions() {
        File file = new File(plugin.getDataFolder(), "region_claims.yml");
        if (!file.exists()) {
            return;
        }

        try {
            FileConfiguration config = YamlConfiguration.loadConfiguration(file);
            teamRegionNames.clear();
            teamClaimCenters.clear();

            // Check for old format: chunk coordinates as keys (world:chunkX:chunkZ: teamname)
            // Example: "world:132:-20: aves"
            boolean hasOldFormat = false;
            Map<String, java.util.List<Chunk>> teamChunks = new HashMap<>(); // teamName -> list of chunks
            
            for (String key : config.getKeys(false)) {
                if (key == null) continue;
                
                // Check if it's old format: contains ":" and looks like "world:chunkX:chunkZ"
                if (key.contains(":") && !key.startsWith("claims")) {
                    String[] parts = key.split(":");
                    if (parts.length >= 3) {
                        try {
                            String worldName = parts[0];
                            int chunkX = Integer.parseInt(parts[1]);
                            int chunkZ = Integer.parseInt(parts[2]);
                            String teamName = config.getString(key);
                            
                            if (teamName != null && !teamName.isEmpty()) {
                                hasOldFormat = true;
                                org.bukkit.World world = plugin.getServer().getWorld(worldName);
                                if (world != null) {
                                    Chunk chunk = world.getChunkAt(chunkX, chunkZ);
                                    teamChunks.computeIfAbsent(teamName, k -> new java.util.ArrayList<>()).add(chunk);
                                }
                            }
                        } catch (NumberFormatException e) {
                            // Not a chunk coordinate, skip
                        }
                    }
                }
            }
            
            // Migrate old format to new format
            if (hasOldFormat && !teamChunks.isEmpty()) {
                plugin.getLogger().info("Found old chunk-based claim format, migrating to new format...");
                for (Map.Entry<String, java.util.List<Chunk>> entry : teamChunks.entrySet()) {
                    String teamName = entry.getKey();
                    java.util.List<Chunk> chunks = entry.getValue();
                    
                    if (chunks.isEmpty()) continue;
                    
                    // Calculate center chunk (average of all chunks)
                    int totalX = 0, totalZ = 0;
                    String worldName = null;
                    for (Chunk chunk : chunks) {
                        totalX += chunk.getX();
                        totalZ += chunk.getZ();
                        if (worldName == null) {
                            worldName = chunk.getWorld().getName();
                        }
                    }
                    int centerChunkX = totalX / chunks.size();
                    int centerChunkZ = totalZ / chunks.size();
                    
                    // Create center location (center of center chunk)
                    org.bukkit.World world = chunks.get(0).getWorld();
                    Location center = new Location(world, centerChunkX * 16 + 8, 64, centerChunkZ * 16 + 8);
                    
                    // Migrate to WorldGuard
                    if (worldGuardAvailable) {
                        plugin.getLogger().info("Migrating " + chunks.size() + " chunks for team " + teamName + " to WorldGuard...");
                        if (migrateRegionToWorldGuard(teamName, center)) {
                            plugin.getLogger().info("Successfully migrated region for team " + teamName);
                        } else {
                            plugin.getLogger().warning("Failed to migrate region for team " + teamName);
                        }
                    }
                    
                    // Store in new format
                    teamClaimCenters.put(teamName, center);
                    String regionName = "team_" + teamName.toLowerCase().replaceAll("[^a-z0-9_]", "_");
                    teamRegionNames.put(teamName, regionName);
                }
                
                // Save migrated data
                needsSave = true;
                saveRegions();
                plugin.getLogger().info("Migration complete! Old chunk format has been converted.");
            }
            
            // Load new format: claims section with center locations
            if (config.contains("claims")) {
                org.bukkit.configuration.ConfigurationSection claimsSection = config.getConfigurationSection("claims");
                if (claimsSection != null) {
                    for (String teamName : claimsSection.getKeys(false)) {
                        if (teamName == null) continue;
                        
                        // Skip if already migrated from old format
                        if (teamClaimCenters.containsKey(teamName)) {
                            continue;
                        }
                        
                        // Load center location
                        Location center = null;
                        if (config.contains("claims." + teamName + ".center")) {
                            String worldName = config.getString("claims." + teamName + ".center.world");
                            double x = config.getDouble("claims." + teamName + ".center.x");
                            double y = config.getDouble("claims." + teamName + ".center.y");
                            double z = config.getDouble("claims." + teamName + ".center.z");
                            
                            if (worldName != null) {
                                org.bukkit.World world = plugin.getServer().getWorld(worldName);
                                if (world != null) {
                                    center = new Location(world, x, y, z);
                                    teamClaimCenters.put(teamName, center);
                                }
                            }
                        }
                        
                        // If no center, skip this claim (invalid data)
                        if (center == null) {
                            continue;
                        }
                        
                        // Get region name from config
                        String regionName = config.getString("claims." + teamName + ".region");
                        
                        // Generate expected region name
                        String expectedRegionName = "team_" + teamName.toLowerCase().replaceAll("[^a-z0-9_]", "_");
                        
                        // Check if WorldGuard region exists, if not, migrate it
                        if (worldGuardAvailable) {
                            boolean regionExists = false;
                            try {
                                RegionContainer container = WorldGuard.getInstance().getPlatform().getRegionContainer();
                                com.sk89q.worldedit.world.World wgWorld = BukkitAdapter.adapt(center.getWorld());
                                com.sk89q.worldguard.protection.managers.RegionManager regions = container.get(wgWorld);
                                if (regions != null) {
                                    // Check if the expected region name exists
                                    regionExists = regions.hasRegion(expectedRegionName);
                                    
                                    // Also check the stored region name if it exists and is different
                                    if (!regionExists && regionName != null && !regionName.isEmpty() && !regionName.equals(expectedRegionName)) {
                                        regionExists = regions.hasRegion(regionName);
                                        if (regionExists) {
                                            // Use the existing region name
                                            expectedRegionName = regionName;
                                        }
                                    }
                                }
                            } catch (Exception e) {
                                // Error checking, will try to migrate
                                plugin.getLogger().warning("Error checking WorldGuard region for team " + teamName + ": " + e.getMessage());
                            }
                            
                            if (!regionExists) {
                                // Migrate: Create WorldGuard region from center location
                                plugin.getLogger().info("Migrating region claim for team " + teamName + " to WorldGuard...");
                                if (migrateRegionToWorldGuard(teamName, center)) {
                                    plugin.getLogger().info("Successfully migrated region for team " + teamName);
                                    // After migration, use the expected region name
                                    regionName = expectedRegionName;
                                } else {
                                    plugin.getLogger().warning("Failed to migrate region for team " + teamName);
                                }
                            } else {
                                // Region exists, use the found region name
                                if (regionName == null || regionName.isEmpty()) {
                                    regionName = expectedRegionName;
                                }
                            }
                        } else {
                            // WorldGuard not available, use expected region name if none stored
                            if (regionName == null || regionName.isEmpty()) {
                                regionName = expectedRegionName;
                            }
                        }
                        
                        // Store region name
                        if (regionName != null && !regionName.isEmpty()) {
                            teamRegionNames.put(teamName, regionName);
                        }
                    }
                }
            }
        } catch (Exception e) {
            plugin.getLogger().severe("Error loading region_claims.yml: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    /**
     * Migrate an existing region claim to WorldGuard
     */
    private boolean migrateRegionToWorldGuard(String teamName, Location center) {
        if (!worldGuardAvailable) {
            return false;
        }
        
        try {
            // Get team to add members
            com.cookieevent.models.Team team = teamManager.getTeam(teamName);
            if (team == null) {
                plugin.getLogger().warning("Team " + teamName + " not found, cannot migrate region");
                return false;
            }
            
            // Calculate 7x7 chunk region bounds from center
            Chunk centerChunk = center.getChunk();
            int centerX = centerChunk.getX();
            int centerZ = centerChunk.getZ();
            
            int minX = (centerX - 3) * 16;
            int maxX = (centerX + 3) * 16 + 15;
            int minZ = (centerZ - 3) * 16;
            int maxZ = (centerZ + 3) * 16 + 15;
            int minY = 0;
            int maxY = 320;
            
            RegionContainer container = WorldGuard.getInstance().getPlatform().getRegionContainer();
            com.sk89q.worldedit.world.World wgWorld = BukkitAdapter.adapt(center.getWorld());
            com.sk89q.worldguard.protection.managers.RegionManager regions = container.get(wgWorld);
            
            if (regions == null) {
                return false;
            }
            
            // Create region name
            String regionName = "team_" + teamName.toLowerCase().replaceAll("[^a-z0-9_]", "_");
            
            // Check if region already exists
            if (regions.hasRegion(regionName)) {
                // Region already exists, just update members
                ProtectedRegion region = regions.getRegion(regionName);
                if (region != null) {
                    updateRegionMembers(teamName, team);
                }
                teamRegionNames.put(teamName, regionName);
                return true;
            }
            
            // Create the region
            BlockVector3 min = BlockVector3.at(minX, minY, minZ);
            BlockVector3 max = BlockVector3.at(maxX, maxY, maxZ);
            ProtectedCuboidRegion region = new ProtectedCuboidRegion(regionName, min, max);
            
            // Add team members
            for (UUID memberId : team.getMembers()) {
                region.getMembers().addPlayer(memberId);
            }
            
            // Set flags (same as in claimRegion)
            region.setFlag(Flags.BLOCK_BREAK, StateFlag.State.DENY);
            region.setFlag(Flags.BLOCK_BREAK.getRegionGroupFlag(), RegionGroup.NON_MEMBERS);
            region.setFlag(Flags.BLOCK_PLACE, StateFlag.State.DENY);
            region.setFlag(Flags.BLOCK_PLACE.getRegionGroupFlag(), RegionGroup.NON_MEMBERS);
            region.setFlag(Flags.USE, StateFlag.State.DENY);
            region.setFlag(Flags.USE.getRegionGroupFlag(), RegionGroup.NON_MEMBERS);
            region.setFlag(Flags.INTERACT, StateFlag.State.DENY);
            region.setFlag(Flags.INTERACT.getRegionGroupFlag(), RegionGroup.NON_MEMBERS);
            // Don't set DAMAGE_ANIMALS flag - let our custom listener handle all entity damage
            // This allows team members to damage animals, and our listener blocks protected entities
            region.setFlag(Flags.CREEPER_EXPLOSION, StateFlag.State.DENY);
            region.setFlag(Flags.TNT, StateFlag.State.DENY);
            region.setFlag(Flags.OTHER_EXPLOSION, StateFlag.State.DENY);
            region.setFlag(Flags.LAVA_FLOW, StateFlag.State.DENY);
            region.setFlag(Flags.WATER_FLOW, StateFlag.State.DENY);
            region.setFlag(Flags.BUILD, StateFlag.State.ALLOW);
            
            // Add region to WorldGuard
            regions.addRegion(region);
            
            // Store region name
            teamRegionNames.put(teamName, regionName);
            needsSave = true;
            
            return true;
        } catch (Exception e) {
            plugin.getLogger().severe("Error migrating region to WorldGuard for team " + teamName + ": " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }

    public void saveRegions() {
        if (!needsSave) return;

        File file = new File(plugin.getDataFolder(), "region_claims.yml");
        FileConfiguration config = new YamlConfiguration();

        Map<String, String> regionNamesSnapshot = new HashMap<>(teamRegionNames);
        Map<String, Location> centersSnapshot = new HashMap<>(teamClaimCenters);

        for (Map.Entry<String, String> entry : regionNamesSnapshot.entrySet()) {
            String teamName = entry.getKey();
            String regionName = entry.getValue();
            config.set("claims." + teamName + ".region", regionName);
            
            Location center = centersSnapshot.get(teamName);
            if (center != null) {
                config.set("claims." + teamName + ".center.world", center.getWorld().getName());
                config.set("claims." + teamName + ".center.x", center.getX());
                config.set("claims." + teamName + ".center.y", center.getY());
                config.set("claims." + teamName + ".center.z", center.getZ());
            }
        }

        try {
            if (!plugin.getDataFolder().exists()) {
                plugin.getDataFolder().mkdirs();
            }
            config.save(file);
            needsSave = false;
        } catch (IOException e) {
            plugin.getLogger().severe("Could not save region_claims.yml: " + e.getMessage());
        }
    }
}
