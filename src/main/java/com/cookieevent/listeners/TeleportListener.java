package com.cookieevent.listeners;

import com.cookieevent.managers.TeamManager;
import com.cookieevent.managers.TeleportManager;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public class TeleportListener implements Listener {
    private final TeleportManager teleportManager;
    
    public TeleportListener(TeleportManager teleportManager) {
        this.teleportManager = teleportManager;
    }
    
    @EventHandler
    public void onPlayerMove(PlayerMoveEvent event) {
        // Cancel teleport if player moves
        if (event.getFrom().getBlockX() != event.getTo().getBlockX() ||
            event.getFrom().getBlockY() != event.getTo().getBlockY() ||
            event.getFrom().getBlockZ() != event.getTo().getBlockZ()) {
            teleportManager.cancelTeleport(event.getPlayer());
        }
    }
    
    @EventHandler
    public void onPlayerDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player) {
            Player player = (Player) event.getEntity();
            teleportManager.cancelTeleport(player);
        }
    }
    
    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        teleportManager.cancelTeleport(event.getPlayer());
    }
}

