package com.cookieevent.managers;

import com.cookieevent.CookieEventPlugin;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.io.File;
import java.io.IOException;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class NightVisionManager {
    private final CookieEventPlugin plugin;
    private final Set<UUID> nightVisionEnabled;
    private final File dataFile;
    private volatile boolean needsSave = false;
    
    public NightVisionManager(CookieEventPlugin plugin) {
        this.plugin = plugin;
        // Accessed from main thread and async save task
        this.nightVisionEnabled = ConcurrentHashMap.newKeySet();
        this.dataFile = new File(plugin.getDataFolder(), "nightvision.yml");
        loadNightVision();
        startSaveTask();
        startEffectTask();
    }
    
    public boolean toggleNightVision(Player player) {
        UUID playerId = player.getUniqueId();
        if (nightVisionEnabled.contains(playerId)) {
            // Disable night vision
            nightVisionEnabled.remove(playerId);
            player.removePotionEffect(PotionEffectType.NIGHT_VISION);
            needsSave = true;
            return false; // Now disabled
        } else {
            // Enable night vision
            nightVisionEnabled.add(playerId);
            applyNightVision(player);
            needsSave = true;
            return true; // Now enabled
        }
    }
    
    public boolean hasNightVision(Player player) {
        return nightVisionEnabled.contains(player.getUniqueId());
    }
    
    public void applyNightVision(Player player) {
        if (nightVisionEnabled.contains(player.getUniqueId())) {
            // Apply night vision with infinite duration (999999 seconds = ~11.5 days)
            player.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, 999999, 0, true, false));
        }
    }
    
    public void removeNightVision(Player player) {
        UUID playerId = player.getUniqueId();
        nightVisionEnabled.remove(playerId);
        player.removePotionEffect(PotionEffectType.NIGHT_VISION);
        needsSave = true;
    }
    
    private void loadNightVision() {
        if (!dataFile.exists()) {
            return;
        }
        
        FileConfiguration config = YamlConfiguration.loadConfiguration(dataFile);
        nightVisionEnabled.clear();
        
        if (config.contains("players")) {
            java.util.List<String> playerList = config.getStringList("players");
            if (playerList != null) {
                for (String playerStr : playerList) {
                    if (playerStr == null || playerStr.isEmpty()) {
                        continue;
                    }
                    try {
                        UUID playerId = UUID.fromString(playerStr);
                        nightVisionEnabled.add(playerId);
                    } catch (IllegalArgumentException e) {
                        plugin.getLogger().warning("Invalid UUID in nightvision.yml: " + playerStr);
                    }
                }
            }
        }
    }
    
    public void saveNightVision() {
        if (!needsSave) return;
        
        FileConfiguration config = new YamlConfiguration();
        
        java.util.List<String> playerList = new java.util.ArrayList<>();
        // Snapshot to avoid CME if toggled while saving
        for (UUID playerId : new HashSet<>(nightVisionEnabled)) {
            playerList.add(playerId.toString());
        }
        config.set("players", playerList);
        
        try {
            if (!plugin.getDataFolder().exists()) {
                plugin.getDataFolder().mkdirs();
            }
            config.save(dataFile);
            needsSave = false;
        } catch (IOException e) {
            plugin.getLogger().severe("Could not save nightvision.yml: " + e.getMessage());
        }
    }
    
    private void startSaveTask() {
        // Save every 30 seconds asynchronously
        plugin.getServer().getScheduler().runTaskTimerAsynchronously(plugin, () -> {
            saveNightVision();
        }, 600L, 600L); // 30 seconds = 600 ticks
    }
    
    private void startEffectTask() {
        // Reapply effects every 20 seconds to ensure they persist
        plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            for (UUID playerId : new HashSet<>(nightVisionEnabled)) {
                Player player = plugin.getServer().getPlayer(playerId);
                if (player != null && player.isOnline()) {
                    applyNightVision(player);
                }
            }
        }, 400L, 400L); // 20 seconds = 400 ticks
    }
    
    public void onPlayerJoin(Player player) {
        // Reapply night vision if player had it enabled
        if (nightVisionEnabled.contains(player.getUniqueId())) {
            applyNightVision(player);
        }
    }
    
    public void onPlayerDeath(Player player) {
        // Reapply night vision after death if enabled
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (nightVisionEnabled.contains(player.getUniqueId()) && player.isOnline()) {
                applyNightVision(player);
            }
        }, 20L); // 1 second delay after death
    }
    
    public CookieEventPlugin getPlugin() {
        return plugin;
    }
}

