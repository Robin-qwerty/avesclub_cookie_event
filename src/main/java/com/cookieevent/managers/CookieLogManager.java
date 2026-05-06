package com.cookieevent.managers;

import com.cookieevent.CookieEventPlugin;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.*;

public class CookieLogManager {
    private final CookieEventPlugin plugin;
    // Map: Team name -> List of log entries (newest first)
    private final Map<String, List<CookieLogEntry>> teamLogs;
    private final SimpleDateFormat dateFormat;
    
    public CookieLogManager(CookieEventPlugin plugin) {
        this.plugin = plugin;
        this.teamLogs = new HashMap<>();
        this.dateFormat = new SimpleDateFormat("MM-dd HH:mm:ss"); // No year
        loadLogs();
    }
    
    public void logPlayerJoinTeam(String teamName, String playerName, int cookiesTransferred) {
        if (cookiesTransferred <= 0) return;
        
        CookieLogEntry entry = new CookieLogEntry(
            System.currentTimeMillis(),
            CookieLogType.PLAYER_JOIN,
            playerName,
            cookiesTransferred,
            "Player joined team"
        );
        
        addLogEntry(teamName, entry);
    }
    
    public void logCookieCollection(String teamName, String playerName, int cookiesCollected) {
        if (cookiesCollected <= 0) return;
        
        CookieLogEntry entry = new CookieLogEntry(
            System.currentTimeMillis(),
            CookieLogType.COOKIE_COLLECT,
            playerName,
            cookiesCollected,
            "Cookie collection"
        );
        
        addLogEntry(teamName, entry);
    }
    
    public void logAdminAdd(String teamName, String adminName, int cookiesAdded) {
        CookieLogEntry entry = new CookieLogEntry(
            System.currentTimeMillis(),
            CookieLogType.ADMIN_ADD,
            adminName,
            cookiesAdded,
            "Admin added"
        );
        
        addLogEntry(teamName, entry);
    }
    
    public void logAdminRemove(String teamName, String adminName, int cookiesRemoved) {
        CookieLogEntry entry = new CookieLogEntry(
            System.currentTimeMillis(),
            CookieLogType.ADMIN_REMOVE,
            adminName,
            cookiesRemoved,
            "Admin removed"
        );
        
        addLogEntry(teamName, entry);
    }
    
    private void addLogEntry(String teamName, CookieLogEntry entry) {
        teamLogs.computeIfAbsent(teamName, k -> new ArrayList<>()).add(0, entry); // Add to front (newest first)
        
        // Keep only last 1000 entries per team to prevent memory issues
        List<CookieLogEntry> logs = teamLogs.get(teamName);
        if (logs.size() > 1000) {
            logs.subList(1000, logs.size()).clear();
        }
        
        saveLogs();
    }
    
    public List<CookieLogEntry> getTeamLogs(String teamName) {
        return new ArrayList<>(teamLogs.getOrDefault(teamName, new ArrayList<>()));
    }
    
    private void loadLogs() {
        File file = new File(plugin.getDataFolder(), "cookie_logs.yml");
        if (!file.exists()) {
            return;
        }
        
        try {
            FileConfiguration config = YamlConfiguration.loadConfiguration(file);
            teamLogs.clear();
            
            if (config.contains("teams")) {
                org.bukkit.configuration.ConfigurationSection teamsSection = config.getConfigurationSection("teams");
                if (teamsSection != null) {
                    for (String teamName : teamsSection.getKeys(false)) {
                        if (teamName == null) continue;
                        List<CookieLogEntry> entries = new ArrayList<>();
                        
                        if (config.contains("teams." + teamName + ".logs")) {
                            List<?> logsList = config.getList("teams." + teamName + ".logs");
                            if (logsList != null) {
                                for (Object obj : logsList) {
                                    if (obj instanceof Map) {
                                        @SuppressWarnings("unchecked")
                                        Map<String, Object> logMap = (Map<String, Object>) obj;
                                        
                                        long timestamp = ((Number) logMap.getOrDefault("timestamp", 0L)).longValue();
                                        String typeStr = (String) logMap.getOrDefault("type", "COOKIE_COLLECT");
                                        String playerName = (String) logMap.getOrDefault("player", "Unknown");
                                        int amount = ((Number) logMap.getOrDefault("amount", 0)).intValue();
                                        String description = (String) logMap.getOrDefault("description", "");
                                        
                                        CookieLogType type;
                                        try {
                                            type = CookieLogType.valueOf(typeStr);
                                        } catch (IllegalArgumentException e) {
                                            type = CookieLogType.COOKIE_COLLECT;
                                        }
                                        
                                        entries.add(new CookieLogEntry(timestamp, type, playerName, amount, description));
                                    }
                                }
                            }
                        }
                        
                        // Sort by timestamp descending (newest first)
                        entries.sort((e1, e2) -> Long.compare(e2.getTimestamp(), e1.getTimestamp()));
                        teamLogs.put(teamName, entries);
                    }
                }
            }
        } catch (Exception e) {
            plugin.getLogger().severe("Error loading cookie_logs.yml: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    private void saveLogs() {
        File file = new File(plugin.getDataFolder(), "cookie_logs.yml");
        FileConfiguration config = new YamlConfiguration();
        
        for (Map.Entry<String, List<CookieLogEntry>> entry : teamLogs.entrySet()) {
            String teamName = entry.getKey();
            List<Map<String, Object>> logsList = new ArrayList<>();
            
            for (CookieLogEntry logEntry : entry.getValue()) {
                Map<String, Object> logMap = new HashMap<>();
                logMap.put("timestamp", logEntry.getTimestamp());
                logMap.put("type", logEntry.getType().name());
                logMap.put("player", logEntry.getPlayerName());
                logMap.put("amount", logEntry.getAmount());
                logMap.put("description", logEntry.getDescription());
                logsList.add(logMap);
            }
            
            config.set("teams." + teamName + ".logs", logsList);
        }
        
        try {
            if (!plugin.getDataFolder().exists()) {
                plugin.getDataFolder().mkdirs();
            }
            config.save(file);
        } catch (IOException e) {
            plugin.getLogger().severe("Could not save cookie_logs.yml: " + e.getMessage());
        }
    }
    
    public String formatLogEntry(CookieLogEntry entry) {
        String timeStr = dateFormat.format(new Date(entry.getTimestamp()));
        String typeStr = entry.getType().getDisplayName();
        
        // Color codes for different types
        String typeColor;
        String playerColor = "§7"; // Gray for player names
        String amountColor = "§e"; // Yellow for amounts
        
        switch (entry.getType()) {
            case PLAYER_JOIN:
                typeColor = "§a"; // Green
                break;
            case COOKIE_COLLECT:
                typeColor = "§b"; // Aqua
                break;
            case ADMIN_ADD:
                typeColor = "§2"; // Dark green
                break;
            case ADMIN_REMOVE:
                typeColor = "§c"; // Red
                break;
            default:
                typeColor = "§f"; // White
        }
        
        return String.format("§8[%s] %s%s§7: %s%s §7- §f%s §7(%s%d cookies§7)", 
            timeStr, typeColor, typeStr, playerColor, entry.getPlayerName(), 
            entry.getDescription(), amountColor, entry.getAmount());
    }
    
    public enum CookieLogType {
        PLAYER_JOIN("Player Joined Team"),
        COOKIE_COLLECT("Cookie Collection"),
        ADMIN_ADD("Admin Added"),
        ADMIN_REMOVE("Admin Removed");
        
        private final String displayName;
        
        CookieLogType(String displayName) {
            this.displayName = displayName;
        }
        
        public String getDisplayName() {
            return displayName;
        }
    }
    
    public static class CookieLogEntry {
        private final long timestamp;
        private final CookieLogType type;
        private final String playerName;
        private final int amount;
        private final String description;
        
        public CookieLogEntry(long timestamp, CookieLogType type, String playerName, int amount, String description) {
            this.timestamp = timestamp;
            this.type = type;
            this.playerName = playerName;
            this.amount = amount;
            this.description = description;
        }
        
        public long getTimestamp() {
            return timestamp;
        }
        
        public CookieLogType getType() {
            return type;
        }
        
        public String getPlayerName() {
            return playerName;
        }
        
        public int getAmount() {
            return amount;
        }
        
        public String getDescription() {
            return description;
        }
    }
}

