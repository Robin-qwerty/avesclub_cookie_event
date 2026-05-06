package com.cookieevent.commands;

import com.cookieevent.managers.TeamManager;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

public class AdminTabCompleter implements TabCompleter {
    private final TeamManager teamManager;
    
    public AdminTabCompleter(TeamManager teamManager) {
        this.teamManager = teamManager;
    }
    
    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> completions = new ArrayList<>();
        
        if (!sender.hasPermission("cookieevent.admin")) {
            return completions;
        }
        
        if (args.length == 1) {
            // Sub-commands
            completions.add("setgoal");
            completions.add("kick");
            completions.add("tphome");
            if (sender.hasPermission("cookieevent.cookies")) {
                completions.add("addcookies");
                completions.add("removecookies");
            }
            if (sender.hasPermission("cookieevent.admin.listteams")) {
                completions.add("listteams");
            }
            if (sender.hasPermission("cookieevent.admin.teaminfo")) {
                completions.add("teaminfo");
            }
            if (sender.hasPermission("cookieevent.admin.playerinfo")) {
                completions.add("playerinfo");
            }
            completions.add("cookielog");
            if (sender.hasPermission("cookieevent.admin.region")) {
                completions.add("tpclaim");
                completions.add("unclaim");
            }
        } else if (args.length == 2) {
            String subCommand = args[0].toLowerCase();
            
            if (subCommand.equals("kick") || subCommand.equals("playerinfo")) {
                // Suggest online player names
                for (Player player : Bukkit.getOnlinePlayers()) {
                    if (player.getName().toLowerCase().startsWith(args[1].toLowerCase())) {
                        completions.add(player.getName());
                    }
                }
            } else if (subCommand.equals("tphome")) {
                // Suggest team names
                for (com.cookieevent.models.Team team : teamManager.getAllTeams()) {
                    if (team.hasHome() && team.getName().toLowerCase().startsWith(args[1].toLowerCase())) {
                        completions.add(team.getName());
                    }
                }
            } else if (subCommand.equals("addcookies") || subCommand.equals("removecookies")) {
                // Suggest team names
                for (com.cookieevent.models.Team team : teamManager.getAllTeams()) {
                    if (team.getName().toLowerCase().startsWith(args[1].toLowerCase())) {
                        completions.add(team.getName());
                    }
                }
            } else if (subCommand.equals("teaminfo") || subCommand.equals("cookielog") || 
                       subCommand.equals("tpclaim") || subCommand.equals("unclaim")) {
                // Suggest team names
                for (com.cookieevent.models.Team team : teamManager.getAllTeams()) {
                    if (team.getName().toLowerCase().startsWith(args[1].toLowerCase())) {
                        completions.add(team.getName());
                    }
                }
            }
        } else if (args.length == 3) {
            String subCommand = args[0].toLowerCase();
            
            if (subCommand.equals("addcookies") || subCommand.equals("removecookies") || subCommand.equals("setgoal")) {
                // Suggest numbers (cookie amounts)
                completions.add("100");
                completions.add("500");
                completions.add("1000");
                completions.add("5000");
            }
        }
        
        // Filter based on what user has typed
        String current = args[args.length - 1].toLowerCase();
        completions.removeIf(s -> !s.toLowerCase().startsWith(current));
        
        return completions;
    }
}

