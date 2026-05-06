package com.cookieevent.listeners;

import com.cookieevent.managers.RegionManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class RegionMoveListener implements Listener {
    private final RegionManager regionManager;
    // Track which region each player is currently in (chunk key)
    private final Map<UUID, String> playerCurrentRegion;
    // Track last action bar message to avoid constant updates
    private final Map<UUID, String> lastActionBarMessage;

    public RegionMoveListener(RegionManager regionManager) {
        this.regionManager = regionManager;
        this.playerCurrentRegion = new HashMap<>();
        this.lastActionBarMessage = new HashMap<>();
    }

    @EventHandler
    public void onPlayerMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        org.bukkit.Location from = event.getFrom();
        org.bukkit.Location to = event.getTo();

        if (to == null) return;

        // Only check if player moved to a different chunk
        if (from.getChunk().getX() == to.getChunk().getX() &&
            from.getChunk().getZ() == to.getChunk().getZ() &&
            from.getWorld().equals(to.getWorld())) {
            // Same chunk, don't update action bar constantly - only on region change
            return;
        }

        // Check if entering/leaving a claimed region
        String fromTeam = regionManager.getClaimingTeam(from);
        String toTeam = regionManager.getClaimingTeam(to);

        String toChunkKey = to.getWorld().getName() + ":" + to.getChunk().getX() + ":" + to.getChunk().getZ();

        // Entering a claimed region
        if (toTeam != null && (fromTeam == null || !fromTeam.equals(toTeam))) {
            if (regionManager.isInOwnRegion(to, player)) {
                // Entering own team's region
                player.sendMessage(ChatColor.GREEN + "You entered your claimed land!");
            } else {
                // Entering another team's region
                player.sendMessage(ChatColor.RED + "You entered claimed land! You cannot interact here.");
            }
            playerCurrentRegion.put(player.getUniqueId(), toChunkKey);
        }
        // Leaving a claimed region
        else if (fromTeam != null && toTeam == null) {
            player.sendMessage(ChatColor.YELLOW + "You left claimed land.");
            playerCurrentRegion.remove(player.getUniqueId());
        }
        // Moving between different claimed regions
        else if (fromTeam != null && toTeam != null && !fromTeam.equals(toTeam)) {
            if (regionManager.isInOwnRegion(to, player)) {
                player.sendMessage(ChatColor.GREEN + "You entered your claimed land!");
            } else {
                player.sendMessage(ChatColor.RED + "You entered claimed land! You cannot interact here.");
            }
            playerCurrentRegion.put(player.getUniqueId(), toChunkKey);
        }
        // Same region or both unclaimed
        else {
            if (toTeam != null) {
                playerCurrentRegion.put(player.getUniqueId(), toChunkKey);
            } else {
                playerCurrentRegion.remove(player.getUniqueId());
            }
        }

        // Update action bar
        updateActionBar(player, to);
    }

    private void updateActionBar(Player player, org.bukkit.Location location) {
        updateActionBarForPlayer(player, location);
    }
    
    private void updateActionBarForPlayer(Player player, org.bukkit.Location location) {
        // Don't update action bar if player is teleporting (spawn countdown is showing)
        com.cookieevent.managers.TeleportManager teleportManager = 
            ((com.cookieevent.CookieEventPlugin) org.bukkit.Bukkit.getPluginManager().getPlugin("CookieEvent")).getTeleportManager();
        if (teleportManager != null && teleportManager.isTeleporting(player)) {
            return; // Don't overwrite teleport countdown
        }
        
        String claimingTeam = regionManager.getClaimingTeam(location);
        String newMessage = null;
        
        if (claimingTeam == null) {
            // Not in claimed region, clear action bar
            newMessage = "";
        } else if (regionManager.isInOwnRegion(location, player)) {
            // In own region, no need to show warning
            newMessage = "";
        } else {
            // In another team's claimed region - show warning
            newMessage = "You are in claimed land, you cannot do anything here";
        }
        
        // Only update if message changed to avoid constant updates
        String lastMessage = lastActionBarMessage.get(player.getUniqueId());
        if (lastMessage == null || !lastMessage.equals(newMessage)) {
            lastActionBarMessage.put(player.getUniqueId(), newMessage);
            if (newMessage == null || newMessage.isEmpty()) {
                // Clear action bar only if we had a message before
                if (lastMessage != null && !lastMessage.isEmpty()) {
                    player.sendActionBar(Component.empty());
                }
            } else {
                // Set persistent message - it will stay until we clear it
                player.sendActionBar(Component.text(newMessage, NamedTextColor.RED));
            }
        }
        // If message hasn't changed, don't update - let it persist
    }
}

