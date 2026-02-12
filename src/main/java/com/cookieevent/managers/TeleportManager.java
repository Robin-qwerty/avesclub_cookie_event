package com.cookieevent.managers;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class TeleportManager {
    private final Map<UUID, BukkitTask> teleportTasks;
    private final Map<UUID, Location> teleportLocations;
    
    public TeleportManager() {
        this.teleportTasks = new HashMap<>();
        this.teleportLocations = new HashMap<>();
    }
    
    public void startTeleport(Player player, Location destination, com.cookieevent.CookieEventPlugin plugin) {
        UUID playerId = player.getUniqueId();
        
        // Cancel any existing teleport
        cancelTeleport(player);
        
        // Store destination
        teleportLocations.put(playerId, destination);
        
        // Start 5 second delay with countdown
        player.sendMessage("§aTeleporting in 5 seconds... Don't move or take damage!");
        
        final int[] seconds = {5};
        BukkitTask countdownTask = new BukkitRunnable() {
            @Override
            public void run() {
                if (!teleportLocations.containsKey(playerId)) {
                    cancel();
                    return;
                }
                
                if (seconds[0] > 0) {
                    // Show countdown above hotbar using action bar
                    player.sendActionBar(Component.text("§e§lTeleporting in §6§l" + seconds[0] + " §e§lseconds... Don't move!"));
                    seconds[0]--;
                } else {
                    cancel();
                }
            }
        }.runTaskTimer(plugin, 0L, 20L); // Every second
        
        BukkitTask task = new BukkitRunnable() {
            @Override
            public void run() {
                countdownTask.cancel();
                if (teleportLocations.containsKey(playerId)) {
                    Location dest = teleportLocations.get(playerId);
                    if (dest != null) {
                        player.teleport(dest);
                        player.sendMessage("§aTeleported to team home!");
                        player.sendActionBar(Component.text(""));
                    }
                    teleportLocations.remove(playerId);
                    teleportTasks.remove(playerId);
                }
            }
        }.runTaskLater(plugin, 100L); // 5 seconds = 100 ticks
        
        teleportTasks.put(playerId, task);
    }
    
    public void cancelTeleport(Player player) {
        UUID playerId = player.getUniqueId();
        
        BukkitTask task = teleportTasks.remove(playerId);
        if (task != null) {
            task.cancel();
            player.sendMessage("§cTeleport cancelled!");
            player.sendActionBar(Component.text(""));
        }
        
        teleportLocations.remove(playerId);
    }
    
    public boolean isTeleporting(Player player) {
        return teleportTasks.containsKey(player.getUniqueId());
    }
}

