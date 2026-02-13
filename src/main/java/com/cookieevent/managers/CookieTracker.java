package com.cookieevent.managers;

import com.cookieevent.CookieEventPlugin;
import com.cookieevent.models.Team;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class CookieTracker {
    private final CookieEventPlugin plugin;
    private final TeamManager teamManager;
    private final Map<String, Integer> teamCookies; // Team name -> cookie count
    private final Map<UUID, Integer> playerCookies; // Player UUID -> cookie count (for players not in teams)
    private final Map<UUID, Map<String, Integer>> playerTeamContributions; // Player UUID -> Team Name -> cookies contributed
    private final Map<UUID, Integer> totalCookiesFarmed; // Player UUID -> total cookies ever farmed (never decreases)
    private ScoreboardManager scoreboardManager; // Will be set after initialization
    
    public CookieTracker(CookieEventPlugin plugin, TeamManager teamManager) {
        this.plugin = plugin;
        this.teamManager = teamManager;
        this.teamCookies = new HashMap<>();
        this.playerCookies = new HashMap<>();
        this.playerTeamContributions = new HashMap<>();
        this.totalCookiesFarmed = new HashMap<>();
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
            playerTeamContributions.computeIfAbsent(player.getUniqueId(), k -> new HashMap<>())
                    .merge(teamName, cookieCount, Integer::sum);
            
            // Remove cookies from player inventory
            removeCookiesFromInventory(player);

            // Remove player cookies if they had any
            playerCookies.remove(player.getUniqueId());

            // Don't save immediately, batch saves
            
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
            
            // Invalidate and update scoreboard for this player
            if (scoreboardManager != null) {
                scoreboardManager.invalidateCache(player);
                scoreboardManager.updateScoreboard(player);
            }
        }
    }
    
    public void onPlayerJoinTeam(Player player, Team team) {
        // Transfer player cookies to team
        int playerCookieCount = playerCookies.getOrDefault(player.getUniqueId(), 0);
        if (playerCookieCount > 0) {
            String teamName = team.getName();
            int currentTeamCookies = teamCookies.getOrDefault(teamName, 0);
            teamCookies.put(teamName, currentTeamCookies + playerCookieCount);
            playerCookies.remove(player.getUniqueId());
            saveCookies();
        }
    }
    
    public void onPlayerLeaveTeam(Player player) {
        // Player leaves team - set their cookies to 0
        playerCookies.put(player.getUniqueId(), 0);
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
        
        FileConfiguration config = YamlConfiguration.loadConfiguration(file);
        teamCookies.clear();
        playerCookies.clear();
        totalCookiesFarmed.clear();
        playerTeamContributions.clear();
        
        if (config.contains("teams")) {
            for (String teamName : config.getConfigurationSection("teams").getKeys(false)) {
                int count = config.getInt("teams." + teamName);
                teamCookies.put(teamName, count);
            }
        }
        
        if (config.contains("players")) {
            for (String playerStr : config.getConfigurationSection("players").getKeys(false)) {
                UUID player = UUID.fromString(playerStr);
                int count = config.getInt("players." + playerStr);
                playerCookies.put(player, count);
            }
        }
        
        if (config.contains("total_farmed")) {
            for (String playerStr : config.getConfigurationSection("total_farmed").getKeys(false)) {
                UUID player = UUID.fromString(playerStr);
                int count = config.getInt("total_farmed." + playerStr);
                totalCookiesFarmed.put(player, count);
            }
        }
        
        if (config.contains("contributions")) {
            for (String playerStr : config.getConfigurationSection("contributions").getKeys(false)) {
                UUID player = UUID.fromString(playerStr);
                Map<String, Integer> contributions = new HashMap<>();
                if (config.getConfigurationSection("contributions." + playerStr) != null) {
                    for (String teamName : config.getConfigurationSection("contributions." + playerStr).getKeys(false)) {
                        int count = config.getInt("contributions." + playerStr + "." + teamName);
                        contributions.put(teamName, count);
                    }
                }
                if (!contributions.isEmpty()) {
                    playerTeamContributions.put(player, contributions);
                }
            }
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
    
    public Map<UUID, Integer> getAllTotalCookiesFarmed() {
        return new HashMap<>(totalCookiesFarmed);
    }
    
    public TeamManager getTeamManager() {
        return teamManager;
    }
    
    public int getPlayerTeamContribution(Player player) {
        Team team = teamManager.getPlayerTeam(player);
        if (team != null) {
            Map<String, Integer> contributions = playerTeamContributions.getOrDefault(player.getUniqueId(), new HashMap<>());
            return contributions.getOrDefault(team.getName(), 0);
        }
        return 0;
    }
    
    public void addCookiesToTeam(String teamName, int amount) {
        int current = teamCookies.getOrDefault(teamName, 0);
        teamCookies.put(teamName, current + amount);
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
    
    public boolean removeCookiesFromTeam(String teamName, int amount) {
        int current = teamCookies.getOrDefault(teamName, 0);
        if (current < amount) {
            return false;
        }
        teamCookies.put(teamName, current - amount);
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
    
    public void giveStartingCookies(Player player) {
        // Give 500 cookies to new players
        int current = playerCookies.getOrDefault(player.getUniqueId(), 0);
        playerCookies.put(player.getUniqueId(), current + 500);
        saveCookies();
    }
}

