package com.cookieevent.commands;

import com.cookieevent.managers.InviteManager;
import com.cookieevent.managers.TeamManager;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

public class AcceptTabCompleter implements TabCompleter {
    private final InviteManager inviteManager;
    private final TeamManager teamManager;
    
    public AcceptTabCompleter(InviteManager inviteManager, TeamManager teamManager) {
        this.inviteManager = inviteManager;
        this.teamManager = teamManager;
    }
    
    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> completions = new ArrayList<>();
        
        if (args.length == 1 && sender instanceof Player) {
            Player player = (Player) sender;
            // Suggest teams the player has invites to
            for (com.cookieevent.models.Team team : teamManager.getAllTeams()) {
                if (inviteManager.hasInvite(player, team.getName())) {
                    if (team.getName().toLowerCase().startsWith(args[0].toLowerCase())) {
                        completions.add(team.getName());
                    }
                }
            }
        }
        
        return completions;
    }
}

