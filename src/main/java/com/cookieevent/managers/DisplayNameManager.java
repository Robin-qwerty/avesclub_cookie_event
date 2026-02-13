package com.cookieevent.managers;

import com.cookieevent.models.Team;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Scoreboard;

public class DisplayNameManager {
    private final TeamManager teamManager;
    private static final String TEAM_PREFIX = "cookie_team_";
    private final java.util.Map<Player, String> cachedTeamNames; // Cache player's team name
    
    public DisplayNameManager(TeamManager teamManager) {
        this.teamManager = teamManager;
        this.cachedTeamNames = new java.util.HashMap<>();
    }
    
    public void updateDisplayName(Player player) {
        // Get current team
        Team team = teamManager.getPlayerTeam(player);
        String currentTeamName = team != null ? team.getName() : null;
        
        // Check if team has changed
        String cachedTeamName = cachedTeamNames.get(player);
        boolean teamChanged = !java.util.Objects.equals(currentTeamName, cachedTeamName);
        
        // Always update cache
        if (currentTeamName != null) {
            cachedTeamNames.put(player, currentTeamName);
        } else {
            cachedTeamNames.remove(player);
        }
        
        // Always set display names to ensure they're visible (even if team hasn't changed)
        String displayName = team != null ? 
            ChatColor.GOLD + "[" + team.getName() + "] " + ChatColor.RESET + player.getName() : null;
        String listName = team != null ? 
            ChatColor.GOLD + "[" + team.getName() + "] " + ChatColor.RESET + player.getName() : null;
        
        player.setDisplayName(displayName);
        player.setPlayerListName(listName);
        
        // Always update all other players' scoreboards to ensure team names are visible
        // Only skip if team hasn't changed AND all scoreboards are already set correctly
        if (teamChanged || shouldUpdateScoreboards(player, team)) {
            for (Player otherPlayer : Bukkit.getOnlinePlayers()) {
                if (otherPlayer.equals(player)) {
                    continue; // Skip self
                }
                
                updatePlayerInScoreboard(otherPlayer, player, team);
            }
        }
    }
    
    private boolean shouldUpdateScoreboards(Player player, Team team) {
        // Check if any viewer's scoreboard doesn't have this player's team set correctly
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            if (viewer.equals(player)) {
                continue;
            }
            
            Scoreboard scoreboard = viewer.getScoreboard();
            if (scoreboard == null) {
                return true; // Scoreboard missing, need to update
            }
            
            if (team != null) {
                String teamId = TEAM_PREFIX + team.getName().toLowerCase().replace(" ", "_");
                org.bukkit.scoreboard.Team scoreboardTeam = scoreboard.getTeam(teamId);
                if (scoreboardTeam == null || !scoreboardTeam.hasEntry(player.getName())) {
                    return true; // Team not set correctly, need to update
                }
            } else {
                // Player has no team, check if they're in any team
                for (org.bukkit.scoreboard.Team scoreboardTeam : scoreboard.getTeams()) {
                    if (scoreboardTeam.hasEntry(player.getName())) {
                        return true; // Player is in a team but shouldn't be, need to update
                    }
                }
            }
        }
        return false; // All scoreboards are correct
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
        // Always update all display names to ensure they're visible
        for (Player player : Bukkit.getOnlinePlayers()) {
            updateDisplayName(player);
        }
    }
    
    public void invalidateCache(Player player) {
        cachedTeamNames.remove(player);
    }
}
