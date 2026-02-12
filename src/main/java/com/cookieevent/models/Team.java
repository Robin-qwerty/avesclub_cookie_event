package com.cookieevent.models;

import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.*;

public class Team {
    private final String name;
    private UUID owner;
    private final Set<UUID> members;
    private Location home;
    private boolean isGhostTeam;
    private boolean isPrivate;
    private final Set<UUID> pendingInvites; // Players who have been invited
    
    public Team(String name, UUID owner) {
        this.name = name;
        this.owner = owner;
        this.members = new HashSet<>();
        this.members.add(owner);
        this.isGhostTeam = false;
        this.isPrivate = true; // Default to private
        this.pendingInvites = new HashSet<>();
    }
    
    public String getName() {
        return name;
    }
    
    public UUID getOwner() {
        return owner;
    }
    
    public void setOwner(UUID owner) {
        this.owner = owner;
    }
    
    public Set<UUID> getMembers() {
        return new HashSet<>(members);
    }
    
    public boolean addMember(UUID player) {
        if (isGhostTeam) {
            return false;
        }
        return members.add(player);
    }
    
    public boolean removeMember(UUID player) {
        boolean removed = members.remove(player);
        
        if (removed && members.isEmpty()) {
            isGhostTeam = true;
        } else if (removed && owner.equals(player)) {
            // Transfer ownership to next member
            if (!members.isEmpty()) {
                owner = members.iterator().next();
            }
        }
        
        return removed;
    }
    
    public boolean isMember(UUID player) {
        return members.contains(player);
    }
    
    public boolean isOwner(UUID player) {
        return owner.equals(player);
    }
    
    public Location getHome() {
        return home;
    }
    
    public void setHome(Location home) {
        this.home = home;
    }
    
    public boolean hasHome() {
        return home != null;
    }
    
    public boolean isGhostTeam() {
        return isGhostTeam;
    }
    
    public void setGhostTeam(boolean ghostTeam) {
        this.isGhostTeam = ghostTeam;
    }
    
    public int getMemberCount() {
        return members.size();
    }
    
    public boolean isPrivate() {
        return isPrivate;
    }
    
    public void setPrivate(boolean isPrivate) {
        this.isPrivate = isPrivate;
    }
    
    public boolean hasInvite(UUID player) {
        return pendingInvites.contains(player);
    }
    
    public void addInvite(UUID player) {
        pendingInvites.add(player);
    }
    
    public void removeInvite(UUID player) {
        pendingInvites.remove(player);
    }
    
    public Set<UUID> getPendingInvites() {
        return new HashSet<>(pendingInvites);
    }
}

