package com.cookieevent.managers;

import com.cookieevent.CookieEventPlugin;

import java.io.File;
import java.io.IOException;
import java.util.*;

public class BadWordsManager {
    private final CookieEventPlugin plugin;
    private final Set<String> badWords;
    private final Map<UUID, Integer> violationCounts; // Player UUID -> violation count
    
    public BadWordsManager(CookieEventPlugin plugin) {
        this.plugin = plugin;
        this.badWords = new HashSet<>();
        this.violationCounts = new HashMap<>();
        loadBadWords();
    }
    
    public void loadBadWords() {
        File file = new File(plugin.getDataFolder(), "badwords.yml");
        
        // Create example file if it doesn't exist
        if (!file.exists()) {
            createExampleBadWords(file);
        }
        
        badWords.clear();
        
        // Read file line by line (one word per line)
        try {
            java.io.BufferedReader reader = new java.io.BufferedReader(
                new java.io.FileReader(file)
            );
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                // Skip empty lines and comments
                if (!line.isEmpty() && !line.startsWith("#")) {
                    badWords.add(line.toLowerCase());
                }
            }
            reader.close();
        } catch (IOException e) {
            plugin.getLogger().severe("Could not read badwords.yml: " + e.getMessage());
        }
        
        plugin.getLogger().info("Loaded " + badWords.size() + " bad words");
    }
    
    private void createExampleBadWords(File file) {
        try {
            if (!plugin.getDataFolder().exists()) {
                plugin.getDataFolder().mkdirs();
            }
            
            java.io.FileWriter writer = new java.io.FileWriter(file);
            writer.write("# Bad Words List\n");
            writer.write("# One word per line\n");
            writer.write("# Lines starting with # are comments\n");
            writer.write("example1\n");
            writer.write("example2\n");
            writer.close();
            
            plugin.getLogger().info("Created example badwords.yml");
        } catch (IOException e) {
            plugin.getLogger().severe("Could not create badwords.yml: " + e.getMessage());
        }
    }
    
    public boolean containsBadWord(String message) {
        String lowerMessage = message.toLowerCase();
        
        // Check if message contains any bad word
        for (String badWord : badWords) {
            if (lowerMessage.contains(badWord)) {
                return true;
            }
        }
        
        return false;
    }
    
    public int getViolationCount(UUID playerId) {
        return violationCounts.getOrDefault(playerId, 0);
    }
    
    public int incrementViolation(UUID playerId) {
        int count = violationCounts.getOrDefault(playerId, 0) + 1;
        violationCounts.put(playerId, count);
        return count;
    }
    
    public void resetViolation(UUID playerId) {
        violationCounts.remove(playerId);
    }
    
    public Set<String> getBadWords() {
        return new HashSet<>(badWords);
    }
    
    public CookieEventPlugin getPlugin() {
        return plugin;
    }
}

