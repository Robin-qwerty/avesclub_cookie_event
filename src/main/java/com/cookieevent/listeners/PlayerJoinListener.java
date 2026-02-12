package com.cookieevent.listeners;

import com.cookieevent.managers.BossbarManager;
import com.cookieevent.managers.DisplayNameManager;
import com.cookieevent.managers.ScoreboardManager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

public class PlayerJoinListener implements Listener {
    private final ScoreboardManager scoreboardManager;
    private final BossbarManager bossbarManager;
    private final DisplayNameManager displayNameManager;
    
    public PlayerJoinListener(ScoreboardManager scoreboardManager, BossbarManager bossbarManager, DisplayNameManager displayNameManager) {
        this.scoreboardManager = scoreboardManager;
        this.bossbarManager = bossbarManager;
        this.displayNameManager = displayNameManager;
    }
    
    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        // Update scoreboard for new player
        scoreboardManager.updateScoreboard(event.getPlayer());
        
        // Add player to bossbar
        bossbarManager.addPlayer(event.getPlayer());
        
        // Update all display names so the new player sees everyone's teams
        // and everyone sees the new player's team
        displayNameManager.updateAllDisplayNames();
    }
}

