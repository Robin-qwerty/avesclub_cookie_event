package com.cookieevent.commands;

import com.cookieevent.managers.BossbarManager;
import com.cookieevent.managers.CookieTracker;
import com.cookieevent.managers.TeamManager;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class AdminCommand implements CommandExecutor {
    private final TeamManager teamManager;
    private final CookieTracker cookieTracker;
    private final BossbarManager bossbarManager;
    
    public AdminCommand(TeamManager teamManager, CookieTracker cookieTracker, BossbarManager bossbarManager) {
        this.teamManager = teamManager;
        this.cookieTracker = cookieTracker;
        this.bossbarManager = bossbarManager;
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("cookieevent.admin")) {
            sender.sendMessage(ChatColor.RED + "You don't have permission to use this command!");
            return true;
        }
        
        if (args.length == 0) {
            sendUsage(sender);
            return true;
        }
        
        String subCommand = args[0].toLowerCase();
        
        switch (subCommand) {
            case "setgoal":
                handleSetGoal(sender, args);
                break;
            case "kick":
                handleKick(sender, args);
                break;
            case "tphome":
                handleTpHome(sender, args);
                break;
            case "addcookies":
                handleAddCookies(sender, args);
                break;
            case "removecookies":
                handleRemoveCookies(sender, args);
                break;
            default:
                sendUsage(sender);
                break;
        }
        
        return true;
    }
    
    private void sendUsage(CommandSender sender) {
        sender.sendMessage(ChatColor.YELLOW + "=== Admin Commands ===");
        sender.sendMessage(ChatColor.GREEN + "/cookieadmin setgoal <amount> - Set the cookie goal");
        sender.sendMessage(ChatColor.GREEN + "/cookieadmin kick <player> - Kick a player from their team");
        sender.sendMessage(ChatColor.GREEN + "/cookieadmin tphome <teamname> - Teleport to a team's home");
        if (sender.hasPermission("cookieevent.cookies")) {
            sender.sendMessage(ChatColor.GREEN + "/cookieadmin addcookies <team> <amount> - Add cookies to a team");
            sender.sendMessage(ChatColor.GREEN + "/cookieadmin removecookies <team> <amount> - Remove cookies from a team");
        }
    }
    
    private void handleSetGoal(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(ChatColor.RED + "Usage: /cookieadmin setgoal <amount>");
            return;
        }
        
        try {
            int goal = Integer.parseInt(args[1]);
            if (goal < 1) {
                sender.sendMessage(ChatColor.RED + "Goal must be greater than 0!");
                return;
            }
            
            bossbarManager.setGoal(goal);
            sender.sendMessage(ChatColor.GREEN + "Cookie goal set to " + goal + "!");
        } catch (NumberFormatException e) {
            sender.sendMessage(ChatColor.RED + "Invalid number!");
        }
    }
    
    private void handleKick(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(ChatColor.RED + "Usage: /cookieadmin kick <player>");
            return;
        }
        
        Player target = sender.getServer().getPlayer(args[1]);
        if (target == null) {
            sender.sendMessage(ChatColor.RED + "Player not found!");
            return;
        }
        
        if (teamManager.kickPlayer(target)) {
            sender.sendMessage(ChatColor.GREEN + "Kicked " + target.getName() + " from their team!");
            target.sendMessage(ChatColor.RED + "You were kicked from your team by an admin!");
            cookieTracker.onPlayerLeaveTeam(target);
        } else {
            sender.sendMessage(ChatColor.RED + "Player is not in a team!");
        }
    }
    
    private void handleTpHome(CommandSender sender, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + "This command can only be used by players!");
            return;
        }
        
        if (args.length < 2) {
            sender.sendMessage(ChatColor.RED + "Usage: /cookieadmin tphome <teamname>");
            return;
        }
        
        Player player = (Player) sender;
        String teamName = args[1];
        
        com.cookieevent.models.Team team = teamManager.getTeam(teamName);
        if (team == null || !team.hasHome()) {
            sender.sendMessage(ChatColor.RED + "Team not found or doesn't have a home set!");
            return;
        }
        
        player.teleport(team.getHome());
        sender.sendMessage(ChatColor.GREEN + "Teleported to " + teamName + "'s home!");
    }
    
    private void handleAddCookies(CommandSender sender, String[] args) {
        if (!sender.hasPermission("cookieevent.cookies")) {
            sender.sendMessage(ChatColor.RED + "You don't have permission to use this command!");
            return;
        }
        
        if (args.length < 3) {
            sender.sendMessage(ChatColor.RED + "Usage: /cookieadmin addcookies <team> <amount>");
            return;
        }
        
        String teamName = args[1];
        com.cookieevent.models.Team team = teamManager.getTeam(teamName);
        if (team == null) {
            sender.sendMessage(ChatColor.RED + "Team not found!");
            return;
        }
        
        try {
            int amount = Integer.parseInt(args[2]);
            if (amount < 1) {
                sender.sendMessage(ChatColor.RED + "Amount must be greater than 0!");
                return;
            }
            
            cookieTracker.addCookiesToTeam(teamName, amount);
            sender.sendMessage(ChatColor.GREEN + "Added " + amount + " cookies to team '" + teamName + "'!");
        } catch (NumberFormatException e) {
            sender.sendMessage(ChatColor.RED + "Invalid number!");
        }
    }
    
    private void handleRemoveCookies(CommandSender sender, String[] args) {
        if (!sender.hasPermission("cookieevent.cookies")) {
            sender.sendMessage(ChatColor.RED + "You don't have permission to use this command!");
            return;
        }
        
        if (args.length < 3) {
            sender.sendMessage(ChatColor.RED + "Usage: /cookieadmin removecookies <team> <amount>");
            return;
        }
        
        String teamName = args[1];
        com.cookieevent.models.Team team = teamManager.getTeam(teamName);
        if (team == null) {
            sender.sendMessage(ChatColor.RED + "Team not found!");
            return;
        }
        
        try {
            int amount = Integer.parseInt(args[2]);
            if (amount < 1) {
                sender.sendMessage(ChatColor.RED + "Amount must be greater than 0!");
                return;
            }
            
            if (cookieTracker.removeCookiesFromTeam(teamName, amount)) {
                sender.sendMessage(ChatColor.GREEN + "Removed " + amount + " cookies from team '" + teamName + "'!");
            } else {
                sender.sendMessage(ChatColor.RED + "Team doesn't have enough cookies!");
            }
        } catch (NumberFormatException e) {
            sender.sendMessage(ChatColor.RED + "Invalid number!");
        }
    }
}

