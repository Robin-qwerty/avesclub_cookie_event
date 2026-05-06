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
        
        // Rules message
        if (!config.contains("rules")) {
            config.set("rules", new String[]{
                "&6=== Server Rules ===",
                "&e1. Be respectful to other players",
                "&e2. No cheating or exploiting",
                "&e3. No griefing or stealing",
                "&e4. Follow staff instructions",
                "&e5. Have fun and enjoy the event!"
            });
        }
        
        // Welcome message
        if (!config.contains("welcome_message")) {
            config.set("welcome_message", "&aHallo, stelle sicher, dass du die &e/regels &abefolgst und sammle so viele Cookies wie möglich!\n&aAuch &e/help &afür Hilfe");
        }
        
        // Spawn location
        if (!config.contains("spawn.location")) {
            config.set("spawn.location.world", "world");
            config.set("spawn.location.x", 0.5);
            config.set("spawn.location.y", 64);
            config.set("spawn.location.z", 0.5);
            config.set("spawn.location.yaw", 0.0);
            config.set("spawn.location.pitch", 0.0);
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
        
        // Team size based generation
        if (!config.contains("spawner.teamsizebasedgenerating")) {
            config.set("spawner.teamsizebasedgenerating", false);
        }
        
        // Default team size generation rates (if teamsizebasedgenerating is enabled)
        if (!config.contains("spawner.teamsize.1")) {
            config.set("spawner.teamsize.1", 5);
        }
        if (!config.contains("spawner.teamsize.2")) {
            config.set("spawner.teamsize.2", 8);
        }
        if (!config.contains("spawner.teamsize.3")) {
            config.set("spawner.teamsize.3", 10);
        }
        if (!config.contains("spawner.teamsize.4")) {
            // Example: Use "-10%" for 10% reduction, or a number like "12" for fixed amount
            config.set("spawner.teamsize.4", "-10%");
        }
        if (!config.contains("spawner.teamsize.5")) {
            config.set("spawner.teamsize.5", 15);
        }
        if (!config.contains("spawner.teamsize.6")) {
            config.set("spawner.teamsize.6", 18);
        }
        
        // Scoreboard enabled/disabled
        if (!config.contains("scoreboard.enabled")) {
            config.set("scoreboard.enabled", true);
        }
        
        // Protected entities in claimed regions (entities that cannot be killed)
        if (!config.contains("region.protected_entities")) {
            config.set("region.protected_entities", new String[]{
                "VILLAGER",
                "SHEEP",
                "COW"
            });
        }
    }
    
    public java.util.List<String> getProtectedEntities() {
        return config.getStringList("region.protected_entities");
    }
    
    public boolean isScoreboardEnabled() {
        return config.getBoolean("scoreboard.enabled", true);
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
    
    public String[] getRulesMessage() {
        if (config.isList("rules")) {
            return config.getStringList("rules").toArray(new String[0]);
        } else if (config.isString("rules")) {
            return new String[]{config.getString("rules")};
        } else {
            return new String[]{"Rules not configured"};
        }
    }
    
    public String getWelcomeMessage() {
        return config.getString("welcome_message", "&aWillkommen!");
    }
    
    public org.bukkit.Location getSpawnLocation() {
        String worldName = config.getString("spawn.location.world", "world");
        org.bukkit.World world = plugin.getServer().getWorld(worldName);
        if (world == null) {
            world = plugin.getServer().getWorlds().get(0); // Fallback to first world
        }
        
        double x = config.getDouble("spawn.location.x", 0.5);
        double y = config.getDouble("spawn.location.y", 64);
        double z = config.getDouble("spawn.location.z", 0.5);
        float yaw = (float) config.getDouble("spawn.location.yaw", 0.0);
        float pitch = (float) config.getDouble("spawn.location.pitch", 0.0);
        
        return new org.bukkit.Location(world, x, y, z, yaw, pitch);
    }
}

