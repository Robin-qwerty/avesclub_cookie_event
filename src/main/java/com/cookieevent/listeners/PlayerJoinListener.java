package com.cookieevent.listeners;

import com.cookieevent.managers.BossbarManager;
import com.cookieevent.managers.ConfigManager;
import com.cookieevent.managers.DisplayNameManager;
import com.cookieevent.managers.ScoreboardManager;
import org.bukkit.ChatColor;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

public class PlayerJoinListener implements Listener {
    private final ScoreboardManager scoreboardManager;
    private final BossbarManager bossbarManager;
    private final DisplayNameManager displayNameManager;
    private final com.cookieevent.managers.NightVisionManager nightVisionManager;
    private final ConfigManager configManager;
    
    public PlayerJoinListener(ScoreboardManager scoreboardManager, BossbarManager bossbarManager, DisplayNameManager displayNameManager, com.cookieevent.managers.NightVisionManager nightVisionManager, ConfigManager configManager) {
        this.scoreboardManager = scoreboardManager;
        this.bossbarManager = bossbarManager;
        this.displayNameManager = displayNameManager;
        this.nightVisionManager = nightVisionManager;
        this.configManager = configManager;
    }
    
    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        // Send welcome message
        String welcomeMessage = configManager.getWelcomeMessage();
        if (welcomeMessage != null && !welcomeMessage.isEmpty()) {
            // Replace \n with actual newlines and translate color codes
            String[] lines = welcomeMessage.split("\\\\n");
            for (String line : lines) {
                event.getPlayer().sendMessage(ChatColor.translateAlternateColorCodes('&', line));
            }
        }
        
        // Always set scoreboard for new player (ensure it's visible)
        scoreboardManager.updateScoreboard(event.getPlayer());
        
        // Add player to bossbar
        bossbarManager.addPlayer(event.getPlayer());
        
        // Update all display names so the new player sees everyone's teams
        // and everyone sees the new player's team
        displayNameManager.updateAllDisplayNames();
        
        // Reapply night vision if player had it enabled
        nightVisionManager.onPlayerJoin(event.getPlayer());
        
        // Check for pending inventory restore
        com.cookieevent.managers.DeathLogManager deathLogManager = 
            ((com.cookieevent.CookieEventPlugin) org.bukkit.Bukkit.getPluginManager().getPlugin("CookieEvent")).getDeathLogManager();
        if (deathLogManager != null && deathLogManager.hasPendingRestore(event.getPlayer().getUniqueId())) {
            event.getPlayer().sendMessage(ChatColor.GREEN + "You have a pending inventory restore! Use /undo to get it back.");
        }
        
        // Update other players' scoreboards to include the new player in top players list
        for (org.bukkit.entity.Player otherPlayer : org.bukkit.Bukkit.getOnlinePlayers()) {
            if (!otherPlayer.equals(event.getPlayer())) {
                scoreboardManager.invalidateCache(otherPlayer);
                scoreboardManager.updateScoreboard(otherPlayer);
            }
        }
    }
}

