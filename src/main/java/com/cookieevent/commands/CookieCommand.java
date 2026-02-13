package com.cookieevent.commands;

import com.cookieevent.managers.CookieTracker;
import com.cookieevent.managers.TeamManager;
import com.cookieevent.models.Team;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

public class CookieCommand implements CommandExecutor {
    private final TeamManager teamManager;
    private final CookieTracker cookieTracker;
    
    public CookieCommand(TeamManager teamManager, CookieTracker cookieTracker) {
        this.teamManager = teamManager;
        this.cookieTracker = cookieTracker;
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            // Show player's cookies
            if (sender instanceof Player) {
                Player player = (Player) sender;
                Team team = teamManager.getPlayerTeam(player);
                int cookies = cookieTracker.getPlayerCookies(player);
                
                if (team != null) {
                    sender.sendMessage(ChatColor.GREEN + "Your team '" + team.getName() + "' has " + 
                        ChatColor.YELLOW + cookies + ChatColor.GREEN + " cookies!");
                } else {
                    sender.sendMessage(ChatColor.GREEN + "You have " + ChatColor.YELLOW + cookies + 
                        ChatColor.GREEN + " cookies!");
                }
            } else {
                sender.sendMessage(ChatColor.RED + "Usage: /cookie <team|player>");
            }
            return true;
        }
        
        String subCommand = args[0].toLowerCase();
        
        if (subCommand.equals("team") || subCommand.equals("teams")) {
            showTeamLeaderboard(sender);
        } else if (subCommand.equals("player") || subCommand.equals("players")) {
            showPlayerLeaderboard(sender);
        } else if (subCommand.equals("reload")) {
            handleReload(sender);
        } else {
            sender.sendMessage(ChatColor.RED + "Usage: /cookie [team|player|reload]");
        }
        
        return true;
    }
    
    private void showTeamLeaderboard(CommandSender sender) {
        sender.sendMessage(ChatColor.YELLOW + "=== Team Cookie Leaderboard ===");
        
        List<Team> teams = new ArrayList<>(teamManager.getAllTeams());
        teams.sort((t1, t2) -> {
            int cookies1 = cookieTracker.getTeamCookies(t1.getName());
            int cookies2 = cookieTracker.getTeamCookies(t2.getName());
            return Integer.compare(cookies2, cookies1); // Descending order
        });
        
        int rank = 1;
        for (Team team : teams) {
            int cookies = cookieTracker.getTeamCookies(team.getName());
            String status = team.isGhostTeam() ? ChatColor.GRAY + " (Ghost)" : "";
            sender.sendMessage(ChatColor.GOLD + "#" + rank + " " + ChatColor.GREEN + team.getName() + 
                ChatColor.WHITE + ": " + ChatColor.YELLOW + cookies + " cookies" + status);
            rank++;
            if (rank > 10) break; // Top 10
        }
    }
    
    private void showPlayerLeaderboard(CommandSender sender) {
        sender.sendMessage(ChatColor.YELLOW + "=== Player Cookie Leaderboard ===");
        sender.sendMessage(ChatColor.GRAY + "Note: Players in teams are counted with their team.");
        // This would require additional tracking - for now, just show message
        sender.sendMessage(ChatColor.ITALIC + "Use /cookie team to see team rankings!");
    }
    
    private void handleReload(CommandSender sender) {
        if (!sender.hasPermission("cookieevent.reload")) {
            sender.sendMessage(ChatColor.RED + "You don't have permission to use this command!");
            return;
        }
        
        cookieTracker.getPlugin().getTeamManager().loadTeams();
        cookieTracker.loadCookies();
        cookieTracker.getPlugin().getConfigManager().loadConfig();
        cookieTracker.getPlugin().getBossbarManager().loadGoal();
        cookieTracker.getPlugin().getBadWordsManager().loadBadWords();
        cookieTracker.getPlugin().getShopManager().loadShop();
        sender.sendMessage(ChatColor.GREEN + "CookieEvent config and data files reloaded!");
    }
}

