package com.cookieevent.managers;

import com.cookieevent.models.Team;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.*;

import java.util.ArrayList;
import java.util.List;

public class ScoreboardManager {
    private final TeamManager teamManager;
    private final CookieTracker cookieTracker;
    private static final String[] INVISIBLE_ENTRIES = {
        "§0§0", "§0§1", "§0§2", "§0§3", "§0§4", "§0§5", "§0§6", "§0§7",
        "§0§8", "§0§9", "§0§a", "§0§b", "§0§c", "§0§d", "§0§e", "§0§f",
        "§1§0", "§1§1", "§1§2", "§1§3", "§1§4", "§1§5", "§1§6", "§1§7",
        "§1§8", "§1§9", "§1§a", "§1§b", "§1§c", "§1§d", "§1§e", "§1§f"
    };
    
    public ScoreboardManager(TeamManager teamManager, CookieTracker cookieTracker) {
        this.teamManager = teamManager;
        this.cookieTracker = cookieTracker;
    }
    
    public void updateScoreboard(Player player) {
        Scoreboard scoreboard = Bukkit.getScoreboardManager().getNewScoreboard();
        Objective objective = scoreboard.registerNewObjective("cookieevent", "dummy", 
            ChatColor.GOLD + "" + ChatColor.BOLD + "Cookie Event");
        objective.setDisplaySlot(DisplaySlot.SIDEBAR);
        objective.setRenderType(RenderType.INTEGER);
        
        // Get top 5 teams
        List<Team> allTeams = new ArrayList<>(teamManager.getAllTeams());
        allTeams.sort((t1, t2) -> {
            int cookies1 = cookieTracker.getTeamCookies(t1.getName());
            int cookies2 = cookieTracker.getTeamCookies(t2.getName());
            return Integer.compare(cookies2, cookies1);
        });
        
        int entryIndex = 0;
        int line = 15;
        
        // Top 5 teams header
        String headerEntry = INVISIBLE_ENTRIES[entryIndex++ % INVISIBLE_ENTRIES.length];
        Score headerScore = objective.getScore(headerEntry);
        headerScore.setScore(line--);
        org.bukkit.scoreboard.Team headerTeam = scoreboard.registerNewTeam("header" + entryIndex);
        headerTeam.addEntry(headerEntry);
        headerTeam.setPrefix(ChatColor.YELLOW + "" + ChatColor.BOLD + "Top Teams");
        headerTeam.setSuffix("");
        
        line--;
        
        // Top 5 teams
        int rank = 1;
        for (Team team : allTeams) {
            if (rank > 5) break;
            int cookies = cookieTracker.getTeamCookies(team.getName());
            String teamName = team.getName();
            if (teamName.length() > 10) {
                teamName = teamName.substring(0, 10);
            }
            
            String entry = INVISIBLE_ENTRIES[entryIndex++ % INVISIBLE_ENTRIES.length];
            Score score = objective.getScore(entry);
            score.setScore(line--);
            org.bukkit.scoreboard.Team scoreTeam = scoreboard.registerNewTeam("rank" + rank);
            scoreTeam.addEntry(entry);
            scoreTeam.setPrefix(ChatColor.GOLD + "#" + rank + " " + ChatColor.WHITE + teamName + 
                ChatColor.GRAY + ": " + ChatColor.YELLOW + cookies);
            scoreTeam.setSuffix("");
            rank++;
        }
        
        line--;
        
        // Separator
        String separatorEntry = INVISIBLE_ENTRIES[entryIndex++ % INVISIBLE_ENTRIES.length];
        Score sepScore = objective.getScore(separatorEntry);
        sepScore.setScore(line--);
        org.bukkit.scoreboard.Team sepTeam = scoreboard.registerNewTeam("sep" + entryIndex);
        sepTeam.addEntry(separatorEntry);
        sepTeam.setPrefix(ChatColor.GRAY + "────────────");
        sepTeam.setSuffix("");
        
        line--;
        
        // Player's team info
        Team playerTeam = teamManager.getPlayerTeam(player);
        if (playerTeam != null) {
            int teamCookies = cookieTracker.getTeamCookies(playerTeam.getName());
            String teamName = playerTeam.getName();
            if (teamName.length() > 12) {
                teamName = teamName.substring(0, 12);
            }
            
            String teamHeaderEntry = INVISIBLE_ENTRIES[entryIndex++ % INVISIBLE_ENTRIES.length];
            Score teamHeaderScore = objective.getScore(teamHeaderEntry);
            teamHeaderScore.setScore(line--);
            org.bukkit.scoreboard.Team teamHeaderTeam = scoreboard.registerNewTeam("teamh" + entryIndex);
            teamHeaderTeam.addEntry(teamHeaderEntry);
            teamHeaderTeam.setPrefix(ChatColor.GREEN + "Your Team:");
            teamHeaderTeam.setSuffix("");
            
            String teamNameEntry = INVISIBLE_ENTRIES[entryIndex++ % INVISIBLE_ENTRIES.length];
            Score teamNameScore = objective.getScore(teamNameEntry);
            teamNameScore.setScore(line--);
            org.bukkit.scoreboard.Team teamNameTeam = scoreboard.registerNewTeam("teamn" + entryIndex);
            teamNameTeam.addEntry(teamNameEntry);
            teamNameTeam.setPrefix(ChatColor.WHITE + "  " + teamName);
            teamNameTeam.setSuffix("");
            
            String cookiesEntry = INVISIBLE_ENTRIES[entryIndex++ % INVISIBLE_ENTRIES.length];
            Score cookiesScore = objective.getScore(cookiesEntry);
            cookiesScore.setScore(line--);
            org.bukkit.scoreboard.Team cookiesTeam = scoreboard.registerNewTeam("cookies" + entryIndex);
            cookiesTeam.addEntry(cookiesEntry);
            cookiesTeam.setPrefix(ChatColor.YELLOW + "  Cookies: " + teamCookies);
            cookiesTeam.setSuffix("");
        } else {
            String noTeamEntry = INVISIBLE_ENTRIES[entryIndex++ % INVISIBLE_ENTRIES.length];
            Score noTeamScore = objective.getScore(noTeamEntry);
            noTeamScore.setScore(line--);
            org.bukkit.scoreboard.Team noTeamTeam = scoreboard.registerNewTeam("noteam" + entryIndex);
            noTeamTeam.addEntry(noTeamEntry);
            noTeamTeam.setPrefix(ChatColor.RED + "No Team");
            noTeamTeam.setSuffix("");
            
            int playerCookies = cookieTracker.getPlayerCookies(player);
            String playerCookiesEntry = INVISIBLE_ENTRIES[entryIndex++ % INVISIBLE_ENTRIES.length];
            Score playerCookiesScore = objective.getScore(playerCookiesEntry);
            playerCookiesScore.setScore(line--);
            org.bukkit.scoreboard.Team playerCookiesTeam = scoreboard.registerNewTeam("pcookies" + entryIndex);
            playerCookiesTeam.addEntry(playerCookiesEntry);
            playerCookiesTeam.setPrefix(ChatColor.YELLOW + "Cookies: " + playerCookies);
            playerCookiesTeam.setSuffix("");
        }
        
        player.setScoreboard(scoreboard);
    }
    
    public void updateAllScoreboards() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            updateScoreboard(player);
        }
    }
}
