package com.cookieevent.managers;

import com.cookieevent.models.Team;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.*;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class ScoreboardManager {
    private final TeamManager teamManager;
    private final CookieTracker cookieTracker;
    private final java.util.Map<Player, ScoreboardData> cachedData; // Cache previous scoreboard data
    private com.cookieevent.managers.ConfigManager configManager;
    private static final String[] INVISIBLE_ENTRIES = {
        "§0§0", "§0§1", "§0§2", "§0§3", "§0§4", "§0§5", "§0§6", "§0§7",
        "§0§8", "§0§9", "§0§a", "§0§b", "§0§c", "§0§d", "§0§e", "§0§f",
        "§1§0", "§1§1", "§1§2", "§1§3", "§1§4", "§1§5", "§1§6", "§1§7",
        "§1§8", "§1§9", "§1§a", "§1§b", "§1§c", "§1§d", "§1§e", "§1§f"
    };
    
    public ScoreboardManager(TeamManager teamManager, CookieTracker cookieTracker) {
        this.teamManager = teamManager;
        this.cookieTracker = cookieTracker;
        this.cachedData = new java.util.HashMap<>();
    }
    
    public void setConfigManager(com.cookieevent.managers.ConfigManager configManager) {
        this.configManager = configManager;
    }
    
    private static class ScoreboardData {
        String playerTeamName;
        int playerCookies;
        java.util.List<TopTeamData> topTeams;
        java.util.List<TopPlayerData> topPlayers;
        
        ScoreboardData(String playerTeamName, int playerCookies, java.util.List<TopTeamData> topTeams, java.util.List<TopPlayerData> topPlayers) {
            this.playerTeamName = playerTeamName;
            this.playerCookies = playerCookies;
            this.topTeams = topTeams;
            this.topPlayers = topPlayers;
        }
        
        boolean equals(ScoreboardData other) {
            if (other == null) return false;
            if (!java.util.Objects.equals(playerTeamName, other.playerTeamName)) return false;
            if (playerCookies != other.playerCookies) return false;
            if (topTeams.size() != other.topTeams.size()) return false;
            for (int i = 0; i < topTeams.size(); i++) {
                if (!topTeams.get(i).equals(other.topTeams.get(i))) return false;
            }
            if (topPlayers.size() != other.topPlayers.size()) return false;
            for (int i = 0; i < topPlayers.size(); i++) {
                if (!topPlayers.get(i).equals(other.topPlayers.get(i))) return false;
            }
            return true;
        }
    }
    
    private static class TopPlayerData {
        String name;
        int cookies;
        
        TopPlayerData(String name, int cookies) {
            this.name = name;
            this.cookies = cookies;
        }
        
        boolean equals(TopPlayerData other) {
            return other != null && name.equals(other.name) && cookies == other.cookies;
        }
    }
    
    private static class TopTeamData {
        String name;
        int cookies;
        
        TopTeamData(String name, int cookies) {
            this.name = name;
            this.cookies = cookies;
        }
        
        boolean equals(TopTeamData other) {
            return other != null && name.equals(other.name) && cookies == other.cookies;
        }
    }
    
    public void updateScoreboard(Player player) {
        // Check if scoreboard is enabled in config
        if (configManager != null && !configManager.isScoreboardEnabled()) {
            return; // Scoreboard disabled, don't update
        }
        
        // Get current data
        Team playerTeam = teamManager.getPlayerTeam(player);
        String playerTeamName = playerTeam != null ? playerTeam.getName() : null;
        int playerCookies = playerTeam != null ? 
            cookieTracker.getTeamCookies(playerTeam.getName()) : 
            cookieTracker.getPlayerCookies(player);
        
        // Get top 5 teams
        List<Team> allTeams = new ArrayList<>(teamManager.getAllTeams());
        allTeams.sort((t1, t2) -> {
            int cookies1 = cookieTracker.getTeamCookies(t1.getName());
            int cookies2 = cookieTracker.getTeamCookies(t2.getName());
            return Integer.compare(cookies2, cookies1);
        });
        
        java.util.List<TopTeamData> topTeams = new java.util.ArrayList<>();
        for (int i = 0; i < Math.min(5, allTeams.size()); i++) {
            Team team = allTeams.get(i);
            topTeams.add(new TopTeamData(team.getName(), cookieTracker.getTeamCookies(team.getName())));
        }
        
        // Get top 5 players by total cookies farmed
        java.util.Map<UUID, Integer> allFarmed = cookieTracker.getAllTotalCookiesFarmed();
        java.util.List<java.util.Map.Entry<UUID, Integer>> sortedPlayers = new java.util.ArrayList<>(allFarmed.entrySet());
        sortedPlayers.sort((e1, e2) -> Integer.compare(e2.getValue(), e1.getValue()));
        
        java.util.List<TopPlayerData> topPlayers = new java.util.ArrayList<>();
        for (int i = 0; i < Math.min(5, sortedPlayers.size()); i++) {
            java.util.Map.Entry<UUID, Integer> entry = sortedPlayers.get(i);
            String playerName = org.bukkit.Bukkit.getOfflinePlayer(entry.getKey()).getName();
            if (playerName != null) {
                topPlayers.add(new TopPlayerData(playerName, entry.getValue()));
            }
        }
        
        // Check if data has changed
        ScoreboardData currentData = new ScoreboardData(playerTeamName, playerCookies, topTeams, topPlayers);
        ScoreboardData cached = cachedData.get(player);
        
        boolean shouldUpdate = cached == null || !cached.equals(currentData);
        
        // Always update cache and scoreboard to ensure it's always visible
        cachedData.put(player, currentData);
        
        if (!shouldUpdate && player.getScoreboard() != null && 
            player.getScoreboard().getObjective("cookieevent") != null) {
            return; // No changes and scoreboard exists, skip update
        }
        
        // Actually update the scoreboard
        Scoreboard scoreboard = Bukkit.getScoreboardManager().getNewScoreboard();
        Objective objective = scoreboard.registerNewObjective("cookieevent", "dummy", 
            ChatColor.GOLD + "" + ChatColor.BOLD + "Cookie Event");
        objective.setDisplaySlot(DisplaySlot.SIDEBAR);
        objective.setRenderType(RenderType.INTEGER);
        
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
        for (TopTeamData teamData : topTeams) {
            String teamName = teamData.name;
            int cookies = teamData.cookies;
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
        if (playerTeamName != null) {
            int teamCookies = playerCookies;
            String teamName = playerTeamName;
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
            
            int playerCookiesValue = playerCookies;
            String playerCookiesEntry = INVISIBLE_ENTRIES[entryIndex++ % INVISIBLE_ENTRIES.length];
            Score playerCookiesScore = objective.getScore(playerCookiesEntry);
            playerCookiesScore.setScore(line--);
            org.bukkit.scoreboard.Team playerCookiesTeam = scoreboard.registerNewTeam("pcookies" + entryIndex);
            playerCookiesTeam.addEntry(playerCookiesEntry);
            playerCookiesTeam.setPrefix(ChatColor.YELLOW + "Cookies: " + playerCookiesValue);
            playerCookiesTeam.setSuffix("");
        }
        
        line--;
        
        // Separator
        String separator2Entry = INVISIBLE_ENTRIES[entryIndex++ % INVISIBLE_ENTRIES.length];
        Score sep2Score = objective.getScore(separator2Entry);
        sep2Score.setScore(line--);
        org.bukkit.scoreboard.Team sep2Team = scoreboard.registerNewTeam("sep2" + entryIndex);
        sep2Team.addEntry(separator2Entry);
        sep2Team.setPrefix(ChatColor.GRAY + "You:────────");
        sep2Team.setSuffix("");
        
        line--;
        
        // Top Players header
        String playersHeaderEntry = INVISIBLE_ENTRIES[entryIndex++ % INVISIBLE_ENTRIES.length];
        Score playersHeaderScore = objective.getScore(playersHeaderEntry);
        playersHeaderScore.setScore(line--);
        org.bukkit.scoreboard.Team playersHeaderTeam = scoreboard.registerNewTeam("playersh" + entryIndex);
        playersHeaderTeam.addEntry(playersHeaderEntry);
        playersHeaderTeam.setPrefix(ChatColor.AQUA + "" + ChatColor.BOLD + "Top Collectors");
        playersHeaderTeam.setSuffix("");
        
        line--;
        
        // Top 5 players by total cookies farmed
        int playerRank = 1;
        for (TopPlayerData playerData : topPlayers) {
            String playerName = playerData.name;
            int cookies = playerData.cookies;
            if (playerName.length() > 10) {
                playerName = playerName.substring(0, 10);
            }
            
            String playerEntry = INVISIBLE_ENTRIES[entryIndex++ % INVISIBLE_ENTRIES.length];
            Score playerScore = objective.getScore(playerEntry);
            playerScore.setScore(line--);
            org.bukkit.scoreboard.Team playerScoreTeam = scoreboard.registerNewTeam("playerrank" + playerRank);
            playerScoreTeam.addEntry(playerEntry);
            playerScoreTeam.setPrefix(ChatColor.AQUA + "#" + playerRank + " " + ChatColor.WHITE + playerName + 
                ChatColor.GRAY + ": " + ChatColor.YELLOW + cookies);
            playerScoreTeam.setSuffix("");
            playerRank++;
        }

        // Add IP at the bottom, bold and dark orange
        line--;
        String ipEntry = INVISIBLE_ENTRIES[entryIndex++ % INVISIBLE_ENTRIES.length];
        Score ipScore = objective.getScore(ipEntry);
        ipScore.setScore(line--);

        // Minecraft doesn't have DARK_ORANGE but GOLD (&6) is the closest and typical for orange/mango
        org.bukkit.scoreboard.Team ipTeam = scoreboard.registerNewTeam("ip");
        ipTeam.addEntry(ipEntry);
        ipTeam.setPrefix(ChatColor.GOLD + "" + ChatColor.BOLD + "avesclub.net");
        ipTeam.setSuffix("");

        player.setScoreboard(scoreboard);
    }
    
    public void updateAllScoreboards() {
        // Only update if something changed - this method should rarely be called
        for (Player player : Bukkit.getOnlinePlayers()) {
            updateScoreboard(player);
        }
    }
    
    public void invalidateCache(Player player) {
        cachedData.remove(player);
    }
    
    public void invalidateAllCaches() {
        cachedData.clear();
    }
}
