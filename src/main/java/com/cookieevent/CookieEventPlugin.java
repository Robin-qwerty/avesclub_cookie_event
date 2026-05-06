package com.cookieevent;

import com.cookieevent.commands.AcceptCommand;
import com.cookieevent.commands.AcceptTabCompleter;
import com.cookieevent.commands.AdminCommand;
import com.cookieevent.commands.AdminTabCompleter;
import com.cookieevent.commands.CookieCommand;
import com.cookieevent.commands.CookieTabCompleter;
import com.cookieevent.commands.DiscordCommand;
import com.cookieevent.commands.HelpCommand;
import com.cookieevent.commands.ShopCommand;
import com.cookieevent.commands.SpawnCommand;
import com.cookieevent.commands.TeamCommand;
import com.cookieevent.commands.TeamTabCompleter;
import com.cookieevent.listeners.ChatListener;
import com.cookieevent.listeners.CookieListener;
import com.cookieevent.listeners.FirstJoinListener;
import com.cookieevent.listeners.PlayerJoinListener;
import com.cookieevent.listeners.ShopListener;
import com.cookieevent.listeners.SpawnProtectionListener;
import com.cookieevent.listeners.SpawnerListener;
import com.cookieevent.listeners.TeleportListener;
import com.cookieevent.managers.BadWordsManager;
import com.cookieevent.managers.BossbarManager;
import com.cookieevent.managers.ConfigManager;
import com.cookieevent.managers.CookieLogManager;
import com.cookieevent.managers.CookieTracker;
import com.cookieevent.managers.InviteManager;
import com.cookieevent.managers.ScoreboardManager;
import com.cookieevent.managers.ShopManager;
import com.cookieevent.managers.SpawnProtectionManager;
import com.cookieevent.managers.SpawnerManager;
import com.cookieevent.managers.TeamManager;
import com.cookieevent.managers.TeleportManager;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public class CookieEventPlugin extends JavaPlugin {
    
    private TeamManager teamManager;
    private CookieTracker cookieTracker;
    private TeleportManager teleportManager;
    private InviteManager inviteManager;
    private ScoreboardManager scoreboardManager;
    private BossbarManager bossbarManager;
    private com.cookieevent.managers.DisplayNameManager displayNameManager;
    private ShopManager shopManager;
    private ConfigManager configManager;
    private BadWordsManager badWordsManager;
    private SpawnProtectionManager spawnProtectionManager;
    private SpawnerManager spawnerManager;
    private com.cookieevent.managers.NightVisionManager nightVisionManager;
    private com.cookieevent.managers.DeathLogManager deathLogManager;
    private com.cookieevent.managers.RegionManager regionManager;
    private CookieLogManager cookieLogManager;
    private com.cookieevent.listeners.RegionMoveListener regionMoveListener;
    
    @Override
    public void onEnable() {
        // Initialize config manager first
        configManager = new ConfigManager(this);
        
        // Initialize managers
        teamManager = new TeamManager(this);
        cookieLogManager = new CookieLogManager(this);
        cookieTracker = new CookieTracker(this, teamManager);
        cookieTracker.setCookieLogManager(cookieLogManager); // Link cookie log manager
        teleportManager = new TeleportManager();
        inviteManager = new InviteManager(teamManager);
        scoreboardManager = new ScoreboardManager(teamManager, cookieTracker);
        scoreboardManager.setConfigManager(configManager); // Link config manager
        cookieTracker.setScoreboardManager(scoreboardManager); // Link for cookie change updates
        bossbarManager = new BossbarManager(this, cookieTracker, configManager);
        displayNameManager = new com.cookieevent.managers.DisplayNameManager(teamManager);
        shopManager = new ShopManager(this, cookieTracker, teamManager);
        badWordsManager = new BadWordsManager(this);
        spawnProtectionManager = new SpawnProtectionManager(this, configManager);
        spawnerManager = new SpawnerManager(this, configManager);
        spawnerManager.setTeamManager(teamManager); // Link team manager for spawner protection
        nightVisionManager = new com.cookieevent.managers.NightVisionManager(this);
        deathLogManager = new com.cookieevent.managers.DeathLogManager(this);
        regionManager = new com.cookieevent.managers.RegionManager(this, teamManager);
        regionManager.setConfigManager(configManager); // Link config manager for spawn distance check
        
        // Register commands
        TeamCommand teamCommand = new TeamCommand(teamManager, cookieTracker, teleportManager, inviteManager, this);
        teamCommand.setRegionManager(regionManager);
        getCommand("team").setExecutor(teamCommand);
        TeamTabCompleter teamTabCompleter = new TeamTabCompleter();
        teamTabCompleter.setTeamManager(teamManager);
        getCommand("team").setTabCompleter(teamTabCompleter);
        getCommand("cookie").setExecutor(new CookieCommand(teamManager, cookieTracker));
        getCommand("cookie").setTabCompleter(new CookieTabCompleter());
        getCommand("accept").setExecutor(new AcceptCommand(teamManager, cookieTracker, inviteManager));
        getCommand("accept").setTabCompleter(new AcceptTabCompleter(inviteManager, teamManager));
        getCommand("cookieadmin").setExecutor(new AdminCommand(teamManager, cookieTracker, bossbarManager, this));
        getCommand("cookieadmin").setTabCompleter(new AdminTabCompleter(teamManager));
        getCommand("shop").setExecutor(new ShopCommand(shopManager));
        getCommand("help").setExecutor(new HelpCommand(configManager));
        getCommand("rules").setExecutor(new com.cookieevent.commands.RulesCommand(configManager));
        getCommand("discord").setExecutor(new DiscordCommand(configManager));
        getCommand("spawn").setExecutor(new SpawnCommand(teleportManager, configManager, this));
        getCommand("nv").setExecutor(new com.cookieevent.commands.NightVisionCommand(nightVisionManager));
        getCommand("gamma").setExecutor(new com.cookieevent.commands.NightVisionCommand(nightVisionManager));
        getCommand("helpme").setExecutor(new com.cookieevent.commands.HelpMeCommand());
        getCommand("deadlogs").setExecutor(new com.cookieevent.commands.DeadLogsCommand(deathLogManager));
        getCommand("deadlogs").setTabCompleter(new com.cookieevent.commands.DeadLogsTabCompleter(deathLogManager));
        getCommand("undo").setExecutor(new com.cookieevent.commands.UndoCommand(deathLogManager));
        getCommand("spec").setExecutor(new com.cookieevent.commands.SpecCommand());
        
        // Register listeners
        getServer().getPluginManager().registerEvents(new CookieListener(cookieTracker, teamManager), this);
        getServer().getPluginManager().registerEvents(new TeleportListener(teleportManager), this);
        getServer().getPluginManager().registerEvents(new PlayerJoinListener(scoreboardManager, bossbarManager, displayNameManager, nightVisionManager, configManager), this);
        getServer().getPluginManager().registerEvents(new com.cookieevent.listeners.NightVisionListener(nightVisionManager), this);
        getServer().getPluginManager().registerEvents(new FirstJoinListener(cookieTracker, getDataFolder()), this);
        getServer().getPluginManager().registerEvents(new ShopListener(shopManager), this);
        getServer().getPluginManager().registerEvents(new com.cookieevent.listeners.TeamInfoListener(cookieTracker), this);
        getServer().getPluginManager().registerEvents(new ChatListener(badWordsManager), this);
        getServer().getPluginManager().registerEvents(new SpawnProtectionListener(spawnProtectionManager, this), this);
        getServer().getPluginManager().registerEvents(new SpawnerListener(spawnerManager), this);
        getServer().getPluginManager().registerEvents(new com.cookieevent.listeners.DeathListener(deathLogManager), this);
        regionMoveListener = new com.cookieevent.listeners.RegionMoveListener(regionManager);
        getServer().getPluginManager().registerEvents(regionMoveListener, this);
        getServer().getPluginManager().registerEvents(new com.cookieevent.listeners.RegionProtectionListener(regionManager, configManager), this);
        
        // Load data
        teamManager.loadTeams();
        cookieTracker.loadCookies();
        
        // Initialize scoreboards, bossbars, and display names for online players
        for (Player player : getServer().getOnlinePlayers()) {
            scoreboardManager.updateScoreboard(player);
            bossbarManager.addPlayer(player);
            displayNameManager.updateDisplayName(player);
        }
        
        // Start periodic cookie checking (every 2 seconds)
        getServer().getScheduler().runTaskTimer(this, () -> {
            for (Player player : getServer().getOnlinePlayers()) {
                cookieTracker.updateCookies(player);
            }
        }, 40L, 40L); // 2 seconds = 40 ticks
        
        // Update bossbar periodically (every 5 seconds) - this is fine as it's just a progress bar
        getServer().getScheduler().runTaskTimer(this, () -> {
            bossbarManager.updateBossBar();
        }, 100L, 100L); // 5 seconds = 100 ticks
        
        // Update scoreboards periodically (every 20 seconds) to ensure they stay updated
        // This ensures players who don't receive cookies still see updated leaderboards
        // Instant updates still happen when cookies are received
        // Only update if scoreboard is enabled in config
        getServer().getScheduler().runTaskTimer(this, () -> {
            if (configManager.isScoreboardEnabled()) {
                for (Player player : getServer().getOnlinePlayers()) {
                    scoreboardManager.invalidateCache(player);
                    scoreboardManager.updateScoreboard(player);
                }
            }
        }, 400L, 400L); // 20 seconds = 400 ticks
        
        // Action bar updates are now only triggered on region entry/exit, not periodically
        // This prevents overwriting other action bar messages (like teleport countdowns)
        
        // Register PlaceholderAPI expansion if available
        if (getServer().getPluginManager().getPlugin("PlaceholderAPI") != null) {
            com.cookieevent.placeholders.CookiePlaceholders placeholders = 
                new com.cookieevent.placeholders.CookiePlaceholders(this, teamManager, cookieTracker);
            if (placeholders.register()) {
                getLogger().info("PlaceholderAPI expansion registered successfully!");
            } else {
                getLogger().warning("Failed to register PlaceholderAPI expansion!");
            }
        } else {
            getLogger().info("PlaceholderAPI not found, placeholders will not be available.");
        }
        
        getLogger().info("CookieEvent plugin has been enabled!");
    }
    
    @Override
    public void onDisable() {
        // Save data
        if (teamManager != null) {
            teamManager.saveTeams();
        }
        if (cookieTracker != null) {
            cookieTracker.saveCookies();
        }
        if (spawnerManager != null) {
            spawnerManager.saveSpawners();
        }
        if (nightVisionManager != null) {
            nightVisionManager.saveNightVision();
        }
        if (deathLogManager != null) {
            deathLogManager.saveDeathLogs();
        }
        
        getLogger().info("CookieEvent plugin has been disabled!");
    }
    
    public TeamManager getTeamManager() {
        return teamManager;
    }
    
    public CookieTracker getCookieTracker() {
        return cookieTracker;
    }
    
    public ScoreboardManager getScoreboardManager() {
        return scoreboardManager;
    }
    
    public BossbarManager getBossbarManager() {
        return bossbarManager;
    }
    
    public com.cookieevent.managers.DisplayNameManager getDisplayNameManager() {
        return displayNameManager;
    }
    
    public ConfigManager getConfigManager() {
        return configManager;
    }
    
    public BadWordsManager getBadWordsManager() {
        return badWordsManager;
    }
    
    public ShopManager getShopManager() {
        return shopManager;
    }
    
    public com.cookieevent.managers.DeathLogManager getDeathLogManager() {
        return deathLogManager;
    }
    
    public com.cookieevent.managers.RegionManager getRegionManager() {
        return regionManager;
    }
    
    public TeleportManager getTeleportManager() {
        return teleportManager;
    }
    
    public CookieLogManager getCookieLogManager() {
        return cookieLogManager;
    }
}

