package com.cookieevent.managers;

import com.cookieevent.CookieEventPlugin;
import com.cookieevent.models.Team;
import net.kyori.adventure.text.Component;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class CookieTracker {
    private final CookieEventPlugin plugin;
    private final TeamManager teamManager;
    private final Map<String, Integer> teamCookies; // Team name -> cookie count
    private final Map<UUID, Integer> playerCookies; // Player UUID -> cookie count (for players not in teams)
    private final Map<UUID, Map<String, Integer>> playerTeamContributions; // Player UUID -> Team Name -> cookies contributed
    private final Map<UUID, Integer> totalCookiesFarmed; // Player UUID -> total cookies ever farmed (never decreases)
    private ScoreboardManager scoreboardManager; // Will be set after initialization
    private CookieLogManager cookieLogManager; // Will be set after initialization
    private final Set<UUID> playersWhoTransferredCookies; // Track players who already transferred cookies to prevent double-counting
    private final Set<UUID> playersWithShopOpen; // Track players with shop menu open to prevent cookie collection
    
    public CookieTracker(CookieEventPlugin plugin, TeamManager teamManager) {
        this.plugin = plugin;
        this.teamManager = teamManager;
        // These maps/sets are accessed from both the main thread and async save tasks.
        // Use concurrent collections to avoid ConcurrentModificationException.
        this.teamCookies = new ConcurrentHashMap<>();
        this.playerCookies = new ConcurrentHashMap<>();
        this.playerTeamContributions = new ConcurrentHashMap<>();
        this.totalCookiesFarmed = new ConcurrentHashMap<>();
        this.playersWhoTransferredCookies = ConcurrentHashMap.newKeySet();
        this.playersWithShopOpen = ConcurrentHashMap.newKeySet();
        startSaveTask(); // Start batch save task
    }
    
    private void startSaveTask() {
        // Save cookies every 30 seconds instead of every update (async to not block main thread)
        new org.bukkit.scheduler.BukkitRunnable() {
            @Override
            public void run() {
                saveCookies();
            }
        }.runTaskTimerAsynchronously(plugin, 600L, 600L); // Every 30 seconds (600 ticks), async
    }
    
    public int countCookiesInInventory(Player player) {
        int count = 0;
        for (ItemStack item : player.getInventory().getContents()) {
            if (item != null && item.getType() == Material.COOKIE) {
                count += item.getAmount();
            }
        }
        return count;
    }
    
    public void updateCookies(Player player) {
        // Don't collect cookies if player has shop menu open
        if (playersWithShopOpen.contains(player.getUniqueId())) {
            return; // Wait until shop is closed
        }
        
        int cookieCount = countCookiesInInventory(player);
        if (cookieCount == 0) {
            return; // No cookies to process
        }
        
        Team team = teamManager.getPlayerTeam(player);
        
        // Always track total cookies farmed (never decreases, separate from team/player cookies)
        int currentTotal = totalCookiesFarmed.getOrDefault(player.getUniqueId(), 0);
        totalCookiesFarmed.put(player.getUniqueId(), currentTotal + cookieCount);
        
        if (team != null) {
            // Player is in a team - add to team cookies
            String teamName = team.getName();
            int currentTeamCookies = teamCookies.getOrDefault(teamName, 0);
            teamCookies.put(teamName, currentTeamCookies + cookieCount);
            
            // Track player contribution to team
            playerTeamContributions.computeIfAbsent(player.getUniqueId(), k -> new ConcurrentHashMap<>())
                    .merge(teamName, cookieCount, Integer::sum);
            
            // Log cookie collection
            if (cookieLogManager != null) {
                cookieLogManager.logCookieCollection(teamName, player.getName(), cookieCount);
            }
            
            // Remove cookies from player inventory
            removeCookiesFromInventory(player);

            // Remove player cookies if they had any
            playerCookies.remove(player.getUniqueId());

            // Don't save immediately, batch saves
            
            // Send notifications to player and all team members
            String message = ChatColor.GREEN + player.getName() + ChatColor.YELLOW + " has collected " + 
                           ChatColor.GOLD + cookieCount + ChatColor.YELLOW + " cookies";
            Component actionBarMessage = Component.text(ChatColor.GREEN + player.getName() + 
                                                       ChatColor.YELLOW + " has collected " + 
                                                       ChatColor.GOLD + cookieCount + 
                                                       ChatColor.YELLOW + " cookies");
            
            // Notify player
            player.sendMessage(message);
            player.sendActionBar(actionBarMessage);
            
            // Notify all team members
            for (UUID memberId : team.getMembers()) {
                if (!memberId.equals(player.getUniqueId())) {
                    Player member = org.bukkit.Bukkit.getPlayer(memberId);
                    if (member != null && member.isOnline()) {
                        member.sendMessage(message);
                        member.sendActionBar(actionBarMessage);
                    }
                }
            }
            
            // Invalidate scoreboard cache for this player and all team members
            if (scoreboardManager != null) {
                scoreboardManager.invalidateCache(player);
                // Also invalidate for all team members since team cookies changed
                for (UUID memberId : team.getMembers()) {
                    Player member = org.bukkit.Bukkit.getPlayer(memberId);
                    if (member != null) {
                        scoreboardManager.invalidateCache(member);
                    }
                }
                // Update scoreboards for affected players
                scoreboardManager.updateScoreboard(player);
                for (UUID memberId : team.getMembers()) {
                    Player member = org.bukkit.Bukkit.getPlayer(memberId);
                    if (member != null && member.isOnline()) {
                        scoreboardManager.updateScoreboard(member);
                    }
                }
            }
        } else {
            // Player is not in a team - add to player cookies
            int currentPlayerCookies = playerCookies.getOrDefault(player.getUniqueId(), 0);
            playerCookies.put(player.getUniqueId(), currentPlayerCookies + cookieCount);

            // Remove cookies from player inventory
            removeCookiesFromInventory(player);

            // Don't save immediately, batch saves
            
            // Send notification only to player
            String message = ChatColor.GREEN + player.getName() + ChatColor.YELLOW + " has collected " + 
                           ChatColor.GOLD + cookieCount + ChatColor.YELLOW + " cookies";
            Component actionBarMessage = Component.text(ChatColor.GREEN + player.getName() + 
                                                       ChatColor.YELLOW + " has collected " + 
                                                       ChatColor.GOLD + cookieCount + 
                                                       ChatColor.YELLOW + " cookies");
            
            player.sendMessage(message);
            player.sendActionBar(actionBarMessage);
            
            // Invalidate and update scoreboard for this player
            if (scoreboardManager != null) {
                scoreboardManager.invalidateCache(player);
                scoreboardManager.updateScoreboard(player);
            }
        }
    }
    
    public void onPlayerJoinTeam(Player player, Team team) {
        // Prevent double-counting: only transfer once per player per team join
        UUID playerUuid = player.getUniqueId();
        String teamName = team.getName();
        
        // Check if we already transferred for this player
        // This prevents double-counting if the method is called multiple times
        if (playersWhoTransferredCookies.contains(playerUuid)) {
            // Already transferred, skip to prevent double-counting
            return;
        }
        
        // Transfer player cookies to team
        int playerCookieCount = playerCookies.getOrDefault(playerUuid, 0);
        if (playerCookieCount > 0) {
            int currentTeamCookies = teamCookies.getOrDefault(teamName, 0);
            teamCookies.put(teamName, currentTeamCookies + playerCookieCount);
            playerCookies.remove(playerUuid);
            
            // Log the transfer
            if (cookieLogManager != null) {
                cookieLogManager.logPlayerJoinTeam(teamName, player.getName(), playerCookieCount);
            }
            
            // Mark as transferred
            playersWhoTransferredCookies.add(playerUuid);
            
            saveCookies();
        } else {
            // Even if no cookies to transfer, mark as processed to prevent issues
            playersWhoTransferredCookies.add(playerUuid);
        }
    }
    
    public void onPlayerLeaveTeam(Player player) {
        // Player leaves team - set their cookies to 0
        UUID playerUuid = player.getUniqueId();
        playerCookies.put(playerUuid, 0);
        
        // Clear the transfer flag so they can transfer again if they rejoin a team
        playersWhoTransferredCookies.remove(playerUuid);
        
        saveCookies();
    }
    
    private void removeCookiesFromInventory(Player player) {
        for (int i = 0; i < player.getInventory().getSize(); i++) {
            ItemStack item = player.getInventory().getItem(i);
            if (item != null && item.getType() == Material.COOKIE) {
                player.getInventory().setItem(i, null);
            }
        }
    }
    
    public int getTeamCookies(String teamName) {
        return teamCookies.getOrDefault(teamName, 0);
    }
    
    public int getPlayerCookies(Player player) {
        Team team = teamManager.getPlayerTeam(player);
        if (team != null) {
            return getTeamCookies(team.getName());
        }
        return playerCookies.getOrDefault(player.getUniqueId(), 0);
    }
    
    public void loadCookies() {
        File file = new File(plugin.getDataFolder(), "cookies.yml");
        if (!file.exists()) {
            return;
        }
        
        try {
            FileConfiguration config = YamlConfiguration.loadConfiguration(file);
            
            // Load into temporary maps first, only clear if loading succeeds
            Map<String, Integer> newTeamCookies = new HashMap<>();
            Map<UUID, Integer> newPlayerCookies = new HashMap<>();
            Map<UUID, Integer> newTotalCookiesFarmed = new HashMap<>();
            Map<UUID, Map<String, Integer>> newPlayerTeamContributions = new HashMap<>();
            
            if (config.contains("teams")) {
                org.bukkit.configuration.ConfigurationSection teamsSection = config.getConfigurationSection("teams");
                if (teamsSection != null) {
                    for (String teamName : teamsSection.getKeys(false)) {
                        if (teamName == null) continue;
                        int count = config.getInt("teams." + teamName, 0);
                        newTeamCookies.put(teamName, count);
                    }
                }
            }
            
            if (config.contains("players")) {
                org.bukkit.configuration.ConfigurationSection playersSection = config.getConfigurationSection("players");
                if (playersSection != null) {
                    for (String playerStr : playersSection.getKeys(false)) {
                        if (playerStr == null || playerStr.isEmpty()) {
                            continue;
                        }
                        try {
                            UUID player = UUID.fromString(playerStr);
                            int count = config.getInt("players." + playerStr, 0);
                            newPlayerCookies.put(player, count);
                        } catch (IllegalArgumentException e) {
                            plugin.getLogger().warning("Invalid player UUID in cookies.yml: " + playerStr);
                        }
                    }
                }
            }

            if (config.contains("total_farmed")) {
                org.bukkit.configuration.ConfigurationSection totalSection = config.getConfigurationSection("total_farmed");
                if (totalSection != null) {
                    for (String playerStr : totalSection.getKeys(false)) {
                        if (playerStr == null || playerStr.isEmpty()) {
                            continue;
                        }
                        try {
                            UUID player = UUID.fromString(playerStr);
                            int count = config.getInt("total_farmed." + playerStr, 0);
                            newTotalCookiesFarmed.put(player, count);
                        } catch (IllegalArgumentException e) {
                            plugin.getLogger().warning("Invalid player UUID in cookies.yml (total_farmed): " + playerStr);
                        }
                    }
                }
            }

            if (config.contains("contributions")) {
                org.bukkit.configuration.ConfigurationSection contributionsSection = config.getConfigurationSection("contributions");
                if (contributionsSection != null) {
                    for (String playerStr : contributionsSection.getKeys(false)) {
                        if (playerStr == null || playerStr.isEmpty()) {
                            continue;
                        }
                        try {
                            UUID player = UUID.fromString(playerStr);
                            Map<String, Integer> contributions = new HashMap<>();
                            org.bukkit.configuration.ConfigurationSection playerContribSection = config.getConfigurationSection("contributions." + playerStr);
                            if (playerContribSection != null) {
                                for (String teamName : playerContribSection.getKeys(false)) {
                                    if (teamName == null) continue;
                                    int count = config.getInt("contributions." + playerStr + "." + teamName, 0);
                                    contributions.put(teamName, count);
                                }
                            }
                            if (!contributions.isEmpty()) {
                                newPlayerTeamContributions.put(player, contributions);
                            }
                        } catch (IllegalArgumentException e) {
                            plugin.getLogger().warning("Invalid player UUID in cookies.yml (contributions): " + playerStr);
                        }
                    }
                }
            }
            
            // Only clear and replace if we successfully loaded
            teamCookies.clear();
            playerCookies.clear();
            totalCookiesFarmed.clear();
            playerTeamContributions.clear();
            
            teamCookies.putAll(newTeamCookies);
            playerCookies.putAll(newPlayerCookies);
            totalCookiesFarmed.putAll(newTotalCookiesFarmed);
            playerTeamContributions.putAll(newPlayerTeamContributions);
        } catch (Exception e) {
            plugin.getLogger().severe("Error loading cookies.yml: " + e.getMessage());
            e.printStackTrace();
            // Don't clear existing data if loading fails
        }
    }
    
    public void saveCookies() {
        File file = new File(plugin.getDataFolder(), "cookies.yml");
        FileConfiguration config = new YamlConfiguration();
        
        for (Map.Entry<String, Integer> entry : teamCookies.entrySet()) {
            config.set("teams." + entry.getKey(), entry.getValue());
        }
        
        for (Map.Entry<UUID, Integer> entry : playerCookies.entrySet()) {
            config.set("players." + entry.getKey().toString(), entry.getValue());
        }
        
        for (Map.Entry<UUID, Integer> entry : totalCookiesFarmed.entrySet()) {
            config.set("total_farmed." + entry.getKey().toString(), entry.getValue());
        }
        
        for (Map.Entry<UUID, Map<String, Integer>> playerEntry : playerTeamContributions.entrySet()) {
            for (Map.Entry<String, Integer> teamEntry : playerEntry.getValue().entrySet()) {
                config.set("contributions." + playerEntry.getKey().toString() + "." + teamEntry.getKey(), teamEntry.getValue());
            }
        }
        
        try {
            if (!plugin.getDataFolder().exists()) {
                plugin.getDataFolder().mkdirs();
            }
            config.save(file);
        } catch (IOException e) {
            plugin.getLogger().severe("Could not save cookies.yml: " + e.getMessage());
        }
    }
    
    public CookieEventPlugin getPlugin() {
        return plugin;
    }
    
    public java.util.Set<String> getAllTeamNames() {
        return new java.util.HashSet<>(teamCookies.keySet());
    }
    
    public int getTotalCookies() {
        int total = 0;
        for (Integer count : teamCookies.values()) {
            total += count;
        }
        for (Integer count : playerCookies.values()) {
            total += count;
        }
        return total;
    }
    
    public int getTotalCookiesFarmed(Player player) {
        return totalCookiesFarmed.getOrDefault(player.getUniqueId(), 0);
    }
    
    public int getTotalCookiesFarmed(UUID playerUuid) {
        return totalCookiesFarmed.getOrDefault(playerUuid, 0);
    }
    
    public Map<UUID, Integer> getAllTotalCookiesFarmed() {
        return new java.util.HashMap<>(totalCookiesFarmed);
    }
    
    public TeamManager getTeamManager() {
        return teamManager;
    }
    
    public int getPlayerTeamContribution(Player player) {
        Team team = teamManager.getPlayerTeam(player);
        if (team != null) {
            Map<String, Integer> contributions = playerTeamContributions.getOrDefault(player.getUniqueId(), new java.util.HashMap<>());
            return contributions.getOrDefault(team.getName(), 0);
        }
        return 0;
    }
    
    public int getPlayerTeamContribution(UUID playerUuid, String teamName) {
        Map<String, Integer> contributions = playerTeamContributions.getOrDefault(playerUuid, new java.util.HashMap<>());
        return contributions.getOrDefault(teamName, 0);
    }
    
    public void addCookiesToTeam(String teamName, int amount, String adminName) {
        int current = teamCookies.getOrDefault(teamName, 0);
        teamCookies.put(teamName, current + amount);
        
        // Log admin action
        if (cookieLogManager != null) {
            cookieLogManager.logAdminAdd(teamName, adminName, amount);
        }
        
        // Invalidate scoreboards for all team members
        if (scoreboardManager != null) {
            com.cookieevent.models.Team team = teamManager.getTeam(teamName);
            if (team != null) {
                for (UUID memberId : team.getMembers()) {
                    Player member = org.bukkit.Bukkit.getPlayer(memberId);
                    if (member != null && member.isOnline()) {
                        scoreboardManager.invalidateCache(member);
                        scoreboardManager.updateScoreboard(member);
                    }
                }
            }
        }
    }
    
    public boolean removeCookiesFromTeam(String teamName, int amount, String adminName) {
        int current = teamCookies.getOrDefault(teamName, 0);
        if (current < amount) {
            return false;
        }
        teamCookies.put(teamName, current - amount);
        
        // Log admin action
        if (cookieLogManager != null) {
            cookieLogManager.logAdminRemove(teamName, adminName, amount);
        }
        
        // Invalidate scoreboards for all team members
        if (scoreboardManager != null) {
            com.cookieevent.models.Team team = teamManager.getTeam(teamName);
            if (team != null) {
                for (UUID memberId : team.getMembers()) {
                    Player member = org.bukkit.Bukkit.getPlayer(memberId);
                    if (member != null && member.isOnline()) {
                        scoreboardManager.invalidateCache(member);
                        scoreboardManager.updateScoreboard(member);
                    }
                }
            }
        }
        return true;
    }
    
    public void setScoreboardManager(ScoreboardManager scoreboardManager) {
        this.scoreboardManager = scoreboardManager;
    }
    
    public void setCookieLogManager(CookieLogManager cookieLogManager) {
        this.cookieLogManager = cookieLogManager;
    }
    
    public void setShopOpen(Player player) {
        playersWithShopOpen.add(player.getUniqueId());
    }
    
    public void setShopClosed(Player player) {
        playersWithShopOpen.remove(player.getUniqueId());
    }
    
    public void giveStartingCookies(Player player) {
        // Give 500 cookies to new players
        int current = playerCookies.getOrDefault(player.getUniqueId(), 0);
        playerCookies.put(player.getUniqueId(), current + 500);
        saveCookies();
    }
}

