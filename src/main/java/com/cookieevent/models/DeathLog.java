package com.cookieevent.models;

import org.bukkit.Location;
import org.bukkit.inventory.ItemStack;

import java.util.UUID;

public class DeathLog {
    private final String deathId;
    private final UUID playerUuid;
    private final String playerName;
    private final Location deathLocation;
    private final ItemStack[] inventory;
    private final long timestamp;
    private final String deathCause;
    
    public DeathLog(String deathId, UUID playerUuid, String playerName, Location deathLocation, ItemStack[] inventory, long timestamp, String deathCause) {
        this.deathId = deathId;
        this.playerUuid = playerUuid;
        this.playerName = playerName;
        this.deathLocation = deathLocation;
        this.inventory = inventory;
        this.timestamp = timestamp;
        this.deathCause = deathCause;
    }
    
    public String getDeathId() {
        return deathId;
    }
    
    public UUID getPlayerUuid() {
        return playerUuid;
    }
    
    public String getPlayerName() {
        return playerName;
    }
    
    public Location getDeathLocation() {
        return deathLocation;
    }
    
    public ItemStack[] getInventory() {
        return inventory;
    }
    
    public long getTimestamp() {
        return timestamp;
    }
    
    public String getDeathCause() {
        return deathCause;
    }
}

