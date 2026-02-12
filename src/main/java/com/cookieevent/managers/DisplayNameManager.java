package com.cookieevent.managers;

import com.cookieevent.models.Team;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Scoreboard;

public class DisplayNameManager {
    private final TeamManager teamManager;
    private static final String TEAM_PREFIX = "cookie_team_";
    
    public DisplayNameManager(TeamManager teamManager) {
        this.teamManager = teamManager;
    }
    
    public void updateDisplayName(Player player) {
        // Update this player's display name and add them to all other players' scoreboards
        Team team = teamManager.getPlayerTeam(player);
        
        // Update this player's own display name
        player.setDisplayName(team != null ? 
            ChatColor.GOLD + "[" + team.getName() + "] " + ChatColor.RESET + player.getName() : null);
        player.setPlayerListName(team != null ? 
            ChatColor.GOLD + "[" + team.getName() + "] " + ChatColor.RESET + player.getName() : null);
        
        // Update all other players' scoreboards to show this player's team
        for (Player otherPlayer : Bukkit.getOnlinePlayers()) {
            if (otherPlayer.equals(player)) {
                continue; // Skip self
            }
            
            updatePlayerInScoreboard(otherPlayer, player, team);
        }
    }
    
    private void updatePlayerInScoreboard(Player viewer, Player target, Team team) {
        Scoreboard scoreboard = viewer.getScoreboard();
        if (scoreboard == null) {
            scoreboard = Bukkit.getScoreboardManager().getNewScoreboard();
            viewer.setScoreboard(scoreboard);
        }
        
        // Remove target from all teams first
        for (org.bukkit.scoreboard.Team scoreboardTeam : scoreboard.getTeams()) {
            if (scoreboardTeam.hasEntry(target.getName())) {
                scoreboardTeam.removeEntry(target.getName());
            }
        }
        
        // Add target to appropriate team if they have one
        if (team != null) {
            String teamName = team.getName();
            String teamId = TEAM_PREFIX + teamName.toLowerCase().replace(" ", "_");
            
            // Get or create scoreboard team
            org.bukkit.scoreboard.Team scoreboardTeam = scoreboard.getTeam(teamId);
            if (scoreboardTeam == null) {
                scoreboardTeam = scoreboard.registerNewTeam(teamId);
                scoreboardTeam.setPrefix(ChatColor.GOLD + "[" + teamName + "] " + ChatColor.RESET);
                scoreboardTeam.setSuffix("");
            }
            
            // Add target player to this team
            if (!scoreboardTeam.hasEntry(target.getName())) {
                scoreboardTeam.addEntry(target.getName());
            }
        }
    }
    
    public void updateAllDisplayNames() {
        // Update all players' display names and ensure all scoreboards are synced
        for (Player player : Bukkit.getOnlinePlayers()) {
            Team team = teamManager.getPlayerTeam(player);
            
            // Update player's own display name
            player.setDisplayName(team != null ? 
                ChatColor.GOLD + "[" + team.getName() + "] " + ChatColor.RESET + player.getName() : null);
            player.setPlayerListName(team != null ? 
                ChatColor.GOLD + "[" + team.getName() + "] " + ChatColor.RESET + player.getName() : null);
            
            // Update this player in all other players' scoreboards
            for (Player otherPlayer : Bukkit.getOnlinePlayers()) {
                if (!otherPlayer.equals(player)) {
                    updatePlayerInScoreboard(otherPlayer, player, team);
                }
            }
        }
    }
}
