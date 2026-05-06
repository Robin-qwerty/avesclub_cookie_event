package com.cookieevent.commands;

import com.cookieevent.managers.TeamManager;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class TeamTabCompleter implements TabCompleter {
    private TeamManager teamManager;
    
    public TeamTabCompleter() {
    }
    
    public void setTeamManager(TeamManager teamManager) {
        this.teamManager = teamManager;
    }
    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> completions = new ArrayList<>();
        
        if (args.length == 1) {
            // Sub-commands
            completions.add("create");
            completions.add("join");
            completions.add("leave");
            completions.add("sethome");
            completions.add("delhome");
            completions.add("home");
            completions.add("info");
            completions.add("invite");
            completions.add("kick");
            completions.add("changeleader");
            completions.add("private");
            completions.add("public");
            completions.add("claim");
            completions.add("unclaim");
        } else if (args.length == 2) {
            String subCommand = args[0].toLowerCase();
            
            if (subCommand.equals("join")) {
                // Suggest team names (you could filter by public teams here)
                // For now, just return empty - could be enhanced
            } else if ((subCommand.equals("invite") || subCommand.equals("kick") || subCommand.equals("changeleader")) && sender instanceof Player) {
                Player senderPlayer = (Player) sender;
                
                if (subCommand.equals("kick") || subCommand.equals("changeleader")) {
                    // For kick, suggest all team members (online and offline) except the owner
                    // Only owners can kick, so we exclude the owner's name from suggestions
                    if (teamManager != null) {
                        com.cookieevent.models.Team senderTeam = teamManager.getPlayerTeam(senderPlayer);
                        if (senderTeam != null && senderTeam.isOwner(senderPlayer.getUniqueId())) {
                            // Only show suggestions if sender is the owner
                            UUID ownerUuid = senderTeam.getOwner();
                            for (UUID memberId : senderTeam.getMembers()) {
                                // Exclude the owner's name from suggestions
                                if (!memberId.equals(ownerUuid)) {
                                    String memberName = org.bukkit.Bukkit.getOfflinePlayer(memberId).getName();
                                    if (memberName != null) {
                                        if (memberName.toLowerCase().startsWith(args[1].toLowerCase())) {
                                            completions.add(memberName);
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // For invite, suggest all online players
                    for (Player player : org.bukkit.Bukkit.getOnlinePlayers()) {
                        if (player.getName().toLowerCase().startsWith(args[1].toLowerCase())) {
                            completions.add(player.getName());
                        }
                    }
                }
            }
        }
        
        // Filter based on what user has typed
        String current = args[args.length - 1].toLowerCase();
        completions.removeIf(s -> !s.toLowerCase().startsWith(current));
        
        return completions;
    }
}

