package com.cookieevent.listeners;

import com.cookieevent.managers.CookieTracker;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

import java.io.File;
import java.io.IOException;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public class FirstJoinListener implements Listener {
    private final CookieTracker cookieTracker;
    private final Set<UUID> hasReceivedStartingCookies;
    private final File dataFile;
    
    public FirstJoinListener(CookieTracker cookieTracker, File dataFolder) {
        this.cookieTracker = cookieTracker;
        this.hasReceivedStartingCookies = new HashSet<>();
        this.dataFile = new File(dataFolder, "starting_cookies.yml");
        loadStartingCookies();
    }
    
    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        UUID playerId = event.getPlayer().getUniqueId();
        
        if (!hasReceivedStartingCookies.contains(playerId)) {
            cookieTracker.giveStartingCookies(event.getPlayer());
            hasReceivedStartingCookies.add(playerId);
            saveStartingCookies();
            event.getPlayer().sendMessage(org.bukkit.ChatColor.GREEN + "Welcome! You received 500 starting cookies!");
        }
    }
    
    private void loadStartingCookies() {
        if (!dataFile.exists()) {
            return;
        }
        
        org.bukkit.configuration.file.FileConfiguration config = 
            org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(dataFile);
        
        for (String playerStr : config.getStringList("players")) {
            if (playerStr == null || playerStr.isEmpty()) {
                continue;
            }
            try {
                hasReceivedStartingCookies.add(UUID.fromString(playerStr));
            } catch (IllegalArgumentException e) {
                // Invalid UUID, skip
            }
        }
    }
    
    private void saveStartingCookies() {
        org.bukkit.configuration.file.FileConfiguration config = 
            new org.bukkit.configuration.file.YamlConfiguration();
        
        java.util.List<String> players = new java.util.ArrayList<>();
        for (UUID playerId : hasReceivedStartingCookies) {
            players.add(playerId.toString());
        }
        config.set("players", players);
        
        try {
            if (!dataFile.getParentFile().exists()) {
                dataFile.getParentFile().mkdirs();
            }
            config.save(dataFile);
        } catch (IOException e) {
            cookieTracker.getPlugin().getLogger().severe("Could not save starting_cookies.yml: " + e.getMessage());
        }
    }
}

