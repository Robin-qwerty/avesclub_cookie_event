package com.cookieevent.listeners;

import com.cookieevent.CookieEventPlugin;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerBedEnterEvent;
import org.bukkit.event.player.PlayerBedLeaveEvent;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class SleepListener implements Listener {
    private final Set<UUID> sleepingPlayers;
    private final CookieEventPlugin plugin;
    
    public SleepListener(CookieEventPlugin plugin) {
        this.sleepingPlayers = new HashSet<>();
        this.plugin = plugin;
        startPeriodicCheck();
    }
    
    private void startPeriodicCheck() {
        // Check every 2 seconds if 10% of players are sleeping
        new BukkitRunnable() {
            @Override
            public void run() {
                // Check all worlds
                Set<World> checkedWorlds = new HashSet<>();
                for (Player player : new ArrayList<>(Bukkit.getOnlinePlayers())) {
                    World world = player.getWorld();
                    if (!checkedWorlds.contains(world)) {
                        checkedWorlds.add(world);
                        checkAndSkipNight(world);
                    }
                }
            }
        }.runTaskTimer(plugin, 40L, 40L); // Every 2 seconds (40 ticks)
    }
    
    @EventHandler
    public void onPlayerBedEnter(PlayerBedEnterEvent event) {
        if (event.getBedEnterResult() != PlayerBedEnterEvent.BedEnterResult.OK) {
            return; // Player couldn't enter bed
        }
        
        Player player = event.getPlayer();
        sleepingPlayers.add(player.getUniqueId());
        
        checkAndSkipNight(player.getWorld());
    }
    
    @EventHandler
    public void onPlayerBedLeave(PlayerBedLeaveEvent event) {
        Player player = event.getPlayer();
        sleepingPlayers.remove(player.getUniqueId());
    }
    
    private void checkAndSkipNight(World world) {
        // Get all online players in this world (create a copy to avoid concurrent modification)
        List<Player> onlinePlayersInWorld = new ArrayList<>();
        for (Player onlinePlayer : new ArrayList<>(Bukkit.getOnlinePlayers())) {
            if (onlinePlayer.getWorld().equals(world)) {
                onlinePlayersInWorld.add(onlinePlayer);
            }
        }
        
        if (onlinePlayersInWorld.isEmpty()) {
            return; // No players in world
        }
        
        // Count sleeping players in this world (create a copy to avoid concurrent modification)
        int sleepingInWorld = 0;
        List<UUID> sleepingPlayersCopy = new ArrayList<>(sleepingPlayers);
        for (UUID sleepingId : sleepingPlayersCopy) {
            Player sleepingPlayer = Bukkit.getPlayer(sleepingId);
            if (sleepingPlayer != null && sleepingPlayer.getWorld().equals(world) && sleepingPlayer.isSleeping()) {
                sleepingInWorld++;
            }
        }
        
        // Calculate percentage
        double percentage = (double) sleepingInWorld / onlinePlayersInWorld.size() * 100;
        
        // If 10% or more are sleeping, skip the night
        if (percentage >= 10.0) {
            // Set time to day (0 = dawn, 6000 = noon, 12000 = dusk, 18000 = midnight)
            world.setTime(0);
            
            // Wake up all sleeping players in this world (use copy to avoid concurrent modification)
            Set<UUID> toRemove = new HashSet<>();
            for (UUID sleepingId : sleepingPlayersCopy) {
                Player sleepingPlayer = Bukkit.getPlayer(sleepingId);
                if (sleepingPlayer != null && sleepingPlayer.getWorld().equals(world) && sleepingPlayer.isSleeping()) {
                    sleepingPlayer.wakeup(false); // false = don't set spawn
                    toRemove.add(sleepingId);
                }
            }
            
            // Remove woken up players from the set
            sleepingPlayers.removeAll(toRemove);
            
            // Send message to all players in the world (use copy to avoid concurrent modification)
            String message = "§a" + sleepingInWorld + " player(s) slept. Night skipped!";
            for (Player player : new ArrayList<>(world.getPlayers())) {
                player.sendMessage(message);
            }
        }
    }
}

