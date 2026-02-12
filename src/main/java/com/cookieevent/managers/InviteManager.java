package com.cookieevent.managers;

import com.cookieevent.models.Team;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class InviteManager {
    private final TeamManager teamManager;
    private final Map<UUID, String> pendingInvites; // Player UUID -> Team Name
    
    public InviteManager(TeamManager teamManager) {
        this.teamManager = teamManager;
        this.pendingInvites = new HashMap<>();
    }
    
    public boolean invitePlayer(Player inviter, Player target, String teamName) {
        Team team = teamManager.getTeam(teamName);
        if (team == null || !team.isOwner(inviter.getUniqueId())) {
            return false;
        }
        
        if (teamManager.getPlayerTeam(target) != null) {
            return false; // Player is already in a team
        }
        
        if (team.isGhostTeam()) {
            return false; // Cannot invite to ghost team
        }
        
        team.addInvite(target.getUniqueId());
        pendingInvites.put(target.getUniqueId(), teamName);
        
        // Send invite message with clickable accept
        Component inviteMessage = Component.text()
            .append(Component.text(inviter.getName(), NamedTextColor.GREEN))
            .append(Component.text(" invited you to join team ", NamedTextColor.YELLOW))
            .append(Component.text(teamName, NamedTextColor.GOLD))
            .append(Component.text("! ", NamedTextColor.YELLOW))
            .append(Component.text("[Accept]", NamedTextColor.GREEN, net.kyori.adventure.text.format.TextDecoration.BOLD)
                .clickEvent(ClickEvent.runCommand("/accept " + teamName))
                .hoverEvent(HoverEvent.showText(Component.text("Click to accept the invite"))))
            .build();
        
        target.sendMessage(inviteMessage);
        inviter.sendMessage("§aInvited " + target.getName() + " to join your team!");
        
        return true;
    }
    
    public boolean acceptInvite(Player player, String teamName) {
        String invitedTeam = pendingInvites.get(player.getUniqueId());
        if (invitedTeam == null || !invitedTeam.equalsIgnoreCase(teamName)) {
            return false;
        }
        
        Team team = teamManager.getTeam(teamName);
        if (team == null || !team.hasInvite(player.getUniqueId())) {
            return false;
        }
        
        if (teamManager.joinTeam(teamName, player)) {
            team.removeInvite(player.getUniqueId());
            pendingInvites.remove(player.getUniqueId());
            return true;
        }
        
        return false;
    }
    
    public boolean hasInvite(Player player, String teamName) {
        String invitedTeam = pendingInvites.get(player.getUniqueId());
        return invitedTeam != null && invitedTeam.equalsIgnoreCase(teamName);
    }
    
    public void removeInvite(Player player) {
        String teamName = pendingInvites.remove(player.getUniqueId());
        if (teamName != null) {
            Team team = teamManager.getTeam(teamName);
            if (team != null) {
                team.removeInvite(player.getUniqueId());
            }
        }
    }
}

