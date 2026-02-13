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
            case "listteams":
                handleListTeams(sender);
                break;
            case "teaminfo":
                handleTeamInfo(sender, args);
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
        if (!sender.hasPermission("cookieevent.admin.setgoal")) {
            sender.sendMessage(ChatColor.RED + "You don't have permission to use this command!");
            return;
        }
        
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
        if (!sender.hasPermission("cookieevent.admin.kick")) {
            sender.sendMessage(ChatColor.RED + "You don't have permission to use this command!");
            return;
        }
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
            
            // Update display name and scoreboard
            teamManager.getPlugin().getDisplayNameManager().updateDisplayName(target);
            teamManager.getPlugin().getScoreboardManager().invalidateCache(target);
            teamManager.getPlugin().getScoreboardManager().updateScoreboard(target);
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
        if (!sender.hasPermission("cookieevent.admin.addcookies")) {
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
        if (!sender.hasPermission("cookieevent.admin.removecookies")) {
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
    
    private void handleListTeams(CommandSender sender) {
        if (!sender.hasPermission("cookieevent.admin")) {
            sender.sendMessage(ChatColor.RED + "You don't have permission to use this command!");
            return;
        }
        
        sender.sendMessage(ChatColor.YELLOW + "=== All Teams ===");
        
        java.util.List<com.cookieevent.models.Team> teams = new java.util.ArrayList<>(teamManager.getAllTeams());
        teams.sort((t1, t2) -> {
            int cookies1 = cookieTracker.getTeamCookies(t1.getName());
            int cookies2 = cookieTracker.getTeamCookies(t2.getName());
            return Integer.compare(cookies2, cookies1); // Descending order
        });
        
        if (teams.isEmpty()) {
            sender.sendMessage(ChatColor.GRAY + "No teams found.");
            return;
        }
        
        for (com.cookieevent.models.Team team : teams) {
            int cookies = cookieTracker.getTeamCookies(team.getName());
            String status = team.isGhostTeam() ? ChatColor.GRAY + " (Ghost)" : "";
            String privacy = team.isPrivate() ? ChatColor.RED + " [Private]" : ChatColor.GREEN + " [Public]";
            sender.sendMessage(ChatColor.GOLD + team.getName() + ChatColor.WHITE + ": " + 
                ChatColor.YELLOW + cookies + " cookies" + ChatColor.GRAY + " (" + 
                team.getMemberCount() + "/5 members)" + privacy + status);
        }
    }
    
    private void handleTeamInfo(CommandSender sender, String[] args) {
        if (!sender.hasPermission("cookieevent.admin")) {
            sender.sendMessage(ChatColor.RED + "You don't have permission to use this command!");
            return;
        }
        
        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + "This command can only be used by players!");
            return;
        }
        
        if (args.length < 2) {
            sender.sendMessage(ChatColor.RED + "Usage: /cookieadmin teaminfo <teamname>");
            return;
        }
        
        Player player = (Player) sender;
        String teamName = args[1];
        
        com.cookieevent.models.Team team = teamManager.getTeam(teamName);
        if (team == null) {
            sender.sendMessage(ChatColor.RED + "Team '" + teamName + "' not found!");
            return;
        }
        
        // Open team info GUI
        com.cookieevent.managers.TeamInfoGUI teamInfoGUI = new com.cookieevent.managers.TeamInfoGUI(teamManager, cookieTracker);
        teamInfoGUI.openTeamInfoGUI(player, team);
    }
}

