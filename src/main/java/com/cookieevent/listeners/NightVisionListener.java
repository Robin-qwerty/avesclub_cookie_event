package com.cookieevent.listeners;

import com.cookieevent.managers.NightVisionManager;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

public class NightVisionListener implements Listener {
    private final NightVisionManager nightVisionManager;
    
    public NightVisionListener(NightVisionManager nightVisionManager) {
        this.nightVisionManager = nightVisionManager;
    }
    
    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        // Reapply night vision after death
        nightVisionManager.onPlayerDeath(player);
    }
    
    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        // Reapply night vision after respawn
        org.bukkit.Bukkit.getScheduler().runTaskLater(
            nightVisionManager.getPlugin(),
            () -> {
                if (player.isOnline()) {
                    nightVisionManager.applyNightVision(player);
                }
            },
            20L // 1 second delay after respawn
        );
    }
}
