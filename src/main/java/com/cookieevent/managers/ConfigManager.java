package com.cookieevent.managers;

import com.cookieevent.CookieEventPlugin;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;

public class ConfigManager {
    private final CookieEventPlugin plugin;
    private FileConfiguration config;
    private File configFile;
    
    public ConfigManager(CookieEventPlugin plugin) {
        this.plugin = plugin;
        this.configFile = new File(plugin.getDataFolder(), "config.yml");
        loadConfig();
    }
    
    public void loadConfig() {
        if (!plugin.getDataFolder().exists()) {
            plugin.getDataFolder().mkdirs();
        }
        
        if (!configFile.exists()) {
            plugin.saveResource("config.yml", false);
        }
        
        config = YamlConfiguration.loadConfiguration(configFile);
        ensureDefaults();
        saveConfig();
    }
    
    private void ensureDefaults() {
        // Goal
        if (!config.contains("goal")) {
            config.set("goal", 10000);
        }
        
        // Discord link
        if (!config.contains("discord")) {
            config.set("discord", "https://discord.gg/example");
        }
        
        // Help message
        if (!config.contains("help")) {
            config.set("help", new String[]{
                "&6=== Cookie Event Help ===",
                "&eCollect as many cookies as possible!",
                "&7Cookies in your inventory are automatically counted.",
                "",
                "&aCommands:",
                "&e/team create <name> &7- Create a team",
                "&e/team join <name> &7- Join a team",
                "&e/team info &7- View team information",
                "&e/shop &7- Open the cookie shop",
                "&e/cookie &7- Check your cookie count",
                "&e/discord &7- Join our Discord server"
            });
        }
        
        // Spawn protection
        if (!config.contains("spawn.corner1")) {
            config.set("spawn.corner1.world", "world");
            config.set("spawn.corner1.x", 0);
            config.set("spawn.corner1.y", 0);
            config.set("spawn.corner1.z", 0);
        }
        if (!config.contains("spawn.corner2")) {
            config.set("spawn.corner2.world", "world");
            config.set("spawn.corner2.x", 10);
            config.set("spawn.corner2.y", 256);
            config.set("spawn.corner2.z", 10);
        }
        
        // Skeleton spawner settings
        if (!config.contains("spawner.bones_per_minute")) {
            config.set("spawner.bones_per_minute", 10);
        }
    }
    
    public void saveConfig() {
        try {
            config.save(configFile);
        } catch (IOException e) {
            plugin.getLogger().severe("Could not save config.yml: " + e.getMessage());
        }
    }
    
    public FileConfiguration getConfig() {
        return config;
    }
    
    public String getDiscordLink() {
        return config.getString("discord", "https://discord.gg/example");
    }
    
    public String[] getHelpMessage() {
        if (config.isList("help")) {
            return config.getStringList("help").toArray(new String[0]);
        } else if (config.isString("help")) {
            return new String[]{config.getString("help")};
        } else {
            return new String[]{"Help message not configured"};
        }
    }
}

