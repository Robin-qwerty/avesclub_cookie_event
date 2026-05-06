package com.cookieevent.placeholders;

import com.cookieevent.CookieEventPlugin;
import com.cookieevent.managers.CookieTracker;
import com.cookieevent.managers.TeamManager;
import com.cookieevent.models.Team;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class CookiePlaceholders extends PlaceholderExpansion {
    private final CookieEventPlugin plugin;
    private final TeamManager teamManager;
    private final CookieTracker cookieTracker;
    
    public CookiePlaceholders(CookieEventPlugin plugin, TeamManager teamManager, CookieTracker cookieTracker) {
        this.plugin = plugin;
        this.teamManager = teamManager;
        this.cookieTracker = cookieTracker;
    }
    
    @Override
    public String getIdentifier() {
        return "cookieevent";
    }
    
    @Override
    public String getAuthor() {
        return plugin.getDescription().getAuthors().toString();
    }
    
    @Override
    public String getVersion() {
        return plugin.getDescription().getVersion();
    }
    
    @Override
    public boolean persist() {
        return true;
    }
    
    @Override
    public String onRequest(OfflinePlayer player, String params) {
        if (params == null) {
            return null;
        }
        
        params = params.toLowerCase();
        
        // Top teams placeholders (supports ranks 1-10)
        if (params.startsWith("topteam_")) {
            String[] parts = params.split("_");
            if (parts.length >= 3) {
                try {
                    int rank = Integer.parseInt(parts[1]);
                    String type = parts[2]; // name or cookies
                    
                    List<Team> allTeams = new ArrayList<>(teamManager.getAllTeams());
                    allTeams.sort((t1, t2) -> {
                        int cookies1 = cookieTracker.getTeamCookies(t1.getName());
                        int cookies2 = cookieTracker.getTeamCookies(t2.getName());
                        return Integer.compare(cookies2, cookies1);
                    });
                    
                    if (rank >= 1 && rank <= 10 && rank <= allTeams.size()) {
                        Team team = allTeams.get(rank - 1);
                        if (type.equals("name")) {
                            return team.getName();
                        } else if (type.equals("cookies")) {
                            return String.valueOf(cookieTracker.getTeamCookies(team.getName()));
                        }
                    }
                } catch (NumberFormatException e) {
                    return "";
                }
            }
            return "";
        }
        
        // Your team cookies
        if (params.equals("yourteam_cookies")) {
            if (player == null || !player.isOnline()) {
                return "0";
            }
            Team team = teamManager.getPlayerTeam((Player) player);
            if (team != null) {
                return String.valueOf(cookieTracker.getTeamCookies(team.getName()));
            }
            return String.valueOf(cookieTracker.getPlayerCookies((Player) player));
        }
        
        // Your team name
        if (params.equals("yourteam_name")) {
            if (player == null || !player.isOnline()) {
                return "";
            }
            Team team = teamManager.getPlayerTeam((Player) player);
            if (team != null) {
                return team.getName();
            }
            return "";
        }
        
        // Top players placeholders (supports ranks 1-10)
        if (params.startsWith("topplayer_")) {
            String[] parts = params.split("_");
            if (parts.length >= 3) {
                try {
                    int rank = Integer.parseInt(parts[1]);
                    String type = parts[2]; // name or cookies
                    
                    Map<UUID, Integer> allFarmed = cookieTracker.getAllTotalCookiesFarmed();
                    List<Map.Entry<UUID, Integer>> sortedPlayers = new ArrayList<>(allFarmed.entrySet());
                    sortedPlayers.sort((e1, e2) -> Integer.compare(e2.getValue(), e1.getValue()));
                    
                    if (rank >= 1 && rank <= 10 && rank <= sortedPlayers.size()) {
                        Map.Entry<UUID, Integer> entry = sortedPlayers.get(rank - 1);
                        if (type.equals("name")) {
                            String playerName = plugin.getServer().getOfflinePlayer(entry.getKey()).getName();
                            return playerName != null ? playerName : "";
                        } else if (type.equals("cookies")) {
                            return String.valueOf(entry.getValue());
                        }
                    }
                } catch (NumberFormatException e) {
                    return "";
                }
            }
            return "";
        }
        
        // Player's total cookies farmed
        if (params.equals("player_total")) {
            if (player == null || !player.isOnline()) {
                return "0";
            }
            return String.valueOf(cookieTracker.getTotalCookiesFarmed((Player) player));
        }
        
        // Player's current cookies (team or individual)
        if (params.equals("player_current")) {
            if (player == null || !player.isOnline()) {
                return "0";
            }
            return String.valueOf(cookieTracker.getPlayerCookies((Player) player));
        }
        
        return null;
    }
}

