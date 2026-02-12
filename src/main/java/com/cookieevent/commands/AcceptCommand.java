package com.cookieevent.commands;

import com.cookieevent.CookieEventPlugin;
import com.cookieevent.managers.CookieTracker;
import com.cookieevent.managers.InviteManager;
import com.cookieevent.managers.TeamManager;
import com.cookieevent.models.Team;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class AcceptCommand implements CommandExecutor {
    private final TeamManager teamManager;
    private final CookieTracker cookieTracker;
    private final InviteManager inviteManager;
    
    public AcceptCommand(TeamManager teamManager, CookieTracker cookieTracker, InviteManager inviteManager) {
        this.teamManager = teamManager;
        this.cookieTracker = cookieTracker;
        this.inviteManager = inviteManager;
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + "This command can only be used by players!");
            return true;
        }
        
        Player player = (Player) sender;
        
        if (args.length < 1) {
            player.sendMessage(ChatColor.RED + "Usage: /accept <teamname>");
            return true;
        }
        
        String teamName = args[0];
        
        if (inviteManager.acceptInvite(player, teamName)) {
            Team team = teamManager.getTeam(teamName);
            if (team != null) {
                player.sendMessage(ChatColor.GREEN + "You joined team '" + teamName + "'!");
                cookieTracker.onPlayerJoinTeam(player, team);
            }
        } else {
            player.sendMessage(ChatColor.RED + "You don't have an invite to that team!");
        }
        
        return true;
    }
}

