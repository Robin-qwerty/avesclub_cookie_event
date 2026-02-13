package com.cookieevent.commands;

import com.cookieevent.CookieEventPlugin;
import com.cookieevent.managers.CookieTracker;
import com.cookieevent.managers.InviteManager;
import com.cookieevent.managers.TeamManager;
import com.cookieevent.managers.TeleportManager;
import com.cookieevent.models.Team;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.UUID;

public class TeamCommand implements CommandExecutor {
    private final TeamManager teamManager;
    private final CookieTracker cookieTracker;
    private final TeleportManager teleportManager;
    private final InviteManager inviteManager;
    private final CookieEventPlugin plugin;
    
    public TeamCommand(TeamManager teamManager, CookieTracker cookieTracker, TeleportManager teleportManager, InviteManager inviteManager, CookieEventPlugin plugin) {
        this.teamManager = teamManager;
        this.cookieTracker = cookieTracker;
        this.teleportManager = teleportManager;
        this.inviteManager = inviteManager;
        this.plugin = plugin;
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + "This command can only be used by players!");
            return true;
        }
        
        Player player = (Player) sender;
        
        if (args.length == 0) {
            sendUsage(player);
            return true;
        }
        
        String subCommand = args[0].toLowerCase();
        
        switch (subCommand) {
            case "create":
                handleCreate(player, args);
                break;
            case "join":
                handleJoin(player, args);
                break;
            case "leave":
                handleLeave(player);
                break;
            case "sethome":
                handleSetHome(player);
                break;
            case "home":
                handleHome(player);
                break;
            case "info":
                handleInfo(player);
                break;
            case "invite":
                handleInvite(player, args);
                break;
            case "private":
                handlePrivate(player, args);
                break;
            case "public":
                handlePublic(player);
                break;
            default:
                sendUsage(player);
                break;
        }
        
        return true;
    }
    
    private void sendUsage(Player player) {
        player.sendMessage(ChatColor.YELLOW + "=== Team Commands ===");
        player.sendMessage(ChatColor.GREEN + "/team create <name> - Create a new team");
        player.sendMessage(ChatColor.GREEN + "/team join <name> - Join a team (requires invite if private)");
        player.sendMessage(ChatColor.GREEN + "/team leave - Leave your current team");
        player.sendMessage(ChatColor.GREEN + "/team sethome - Set team home (owner only)");
        player.sendMessage(ChatColor.GREEN + "/team home - Teleport to team home");
        player.sendMessage(ChatColor.GREEN + "/team info - Show team information");
        player.sendMessage(ChatColor.GREEN + "/team invite <player> - Invite a player (owner only)");
        player.sendMessage(ChatColor.GREEN + "/team private - Make team private (owner only)");
        player.sendMessage(ChatColor.GREEN + "/team public - Make team public (owner only)");
    }
    
    private void handleCreate(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage(ChatColor.RED + "Usage: /team create <name>");
            return;
        }
        
        String teamName = args[1];
        
        if (teamName.length() > 8) {
            player.sendMessage(ChatColor.RED + "Team name must be 8 characters or less!");
            return;
        }
        
        if (teamManager.createTeam(teamName, player)) {
            player.sendMessage(ChatColor.GREEN + "Team '" + teamName + "' created! You are now the owner.");
            
            // Transfer player cookies to team
            Team team = teamManager.getPlayerTeam(player);
            if (team != null) {
                cookieTracker.onPlayerJoinTeam(player, team);
            }
            
            // Update display name and scoreboard
            plugin.getDisplayNameManager().updateDisplayName(player);
            plugin.getScoreboardManager().invalidateCache(player);
            plugin.getScoreboardManager().updateScoreboard(player);
        } else {
            if (teamManager.getPlayerTeam(player) != null) {
                player.sendMessage(ChatColor.RED + "You are already in a team! Leave it first.");
            } else {
                player.sendMessage(ChatColor.RED + "A team with that name already exists!");
            }
        }
    }
    
    private void handleJoin(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage(ChatColor.RED + "Usage: /team join <name>");
            return;
        }
        
        String teamName = args[1];
        Team team = teamManager.getTeam(teamName);
        
        if (team == null) {
            player.sendMessage(ChatColor.RED + "Team '" + teamName + "' does not exist!");
            return;
        }
        
        if (team.isGhostTeam()) {
            player.sendMessage(ChatColor.RED + "This team is a ghost team and cannot be joined!");
            return;
        }
        
        if (team.getMemberCount() >= 5) {
            player.sendMessage(ChatColor.RED + "This team is full! (Max 5 players)");
            return;
        }
        
        // Check if team is private and requires invite
        if (team.isPrivate() && !inviteManager.hasInvite(player, teamName)) {
            player.sendMessage(ChatColor.RED + "This team is private! You need an invite to join.");
            return;
        }
        
        if (teamManager.joinTeam(teamName, player, true)) {
            player.sendMessage(ChatColor.GREEN + "You joined team '" + teamName + "'!");
            inviteManager.removeInvite(player);
            
            // Transfer player cookies to team
            cookieTracker.onPlayerJoinTeam(player, team);
            
            // Update display names and scoreboards for affected players
            plugin.getDisplayNameManager().updateDisplayName(player);
            plugin.getScoreboardManager().invalidateCache(player);
            plugin.getScoreboardManager().updateScoreboard(player);
            
            // Update other team members' scoreboards to show new member
            for (UUID memberId : team.getMembers()) {
                if (!memberId.equals(player.getUniqueId())) {
                    Player member = org.bukkit.Bukkit.getPlayer(memberId);
                    if (member != null && member.isOnline()) {
                        plugin.getScoreboardManager().invalidateCache(member);
                        plugin.getScoreboardManager().updateScoreboard(member);
                    }
                }
            }
            
            // Update all display names so everyone sees the change
            plugin.getDisplayNameManager().updateAllDisplayNames();
        } else {
            if (teamManager.getPlayerTeam(player) != null) {
                player.sendMessage(ChatColor.RED + "You are already in a team! Leave it first.");
            } else {
                player.sendMessage(ChatColor.RED + "Could not join team!");
            }
        }
    }
    
    private void handleLeave(Player player) {
        Team team = teamManager.getPlayerTeam(player);
        if (team == null) {
            player.sendMessage(ChatColor.RED + "You are not in a team!");
            return;
        }
        
        if (teamManager.leaveTeam(player)) {
            player.sendMessage(ChatColor.YELLOW + "You left the team!");
            cookieTracker.onPlayerLeaveTeam(player);
            
            // Update display name and scoreboard for player
            plugin.getDisplayNameManager().updateDisplayName(player);
            plugin.getScoreboardManager().invalidateCache(player);
            plugin.getScoreboardManager().updateScoreboard(player);
            
            // Update remaining team members' scoreboards
            Team oldTeam = teamManager.getTeam(team.getName());
            if (oldTeam != null) {
                for (UUID memberId : oldTeam.getMembers()) {
                    Player member = org.bukkit.Bukkit.getPlayer(memberId);
                    if (member != null && member.isOnline()) {
                        plugin.getScoreboardManager().invalidateCache(member);
                        plugin.getScoreboardManager().updateScoreboard(member);
                    }
                }
            }
            
            // Update all display names so everyone sees the change
            plugin.getDisplayNameManager().updateAllDisplayNames();
        } else {
            player.sendMessage(ChatColor.RED + "Could not leave team!");
        }
    }
    
    private void handleSetHome(Player player) {
        Team team = teamManager.getPlayerTeam(player);
        if (team == null) {
            player.sendMessage(ChatColor.RED + "You are not in a team!");
            return;
        }
        
        if (!team.isOwner(player.getUniqueId())) {
            player.sendMessage(ChatColor.RED + "Only the team owner can set the team home!");
            return;
        }
        
        Location location = player.getLocation();
        if (teamManager.setTeamHome(player, location)) {
            player.sendMessage(ChatColor.GREEN + "Team home set at your current location!");
        } else {
            player.sendMessage(ChatColor.RED + "Could not set team home!");
        }
    }
    
    private void handleHome(Player player) {
        Team team = teamManager.getPlayerTeam(player);
        if (team == null) {
            player.sendMessage(ChatColor.RED + "You are not in a team!");
            return;
        }
        
        Location home = teamManager.getTeamHome(player);
        if (home == null) {
            player.sendMessage(ChatColor.RED + "Your team does not have a home set!");
            return;
        }
        
        if (teleportManager.isTeleporting(player)) {
            player.sendMessage(ChatColor.RED + "You are already teleporting!");
            return;
        }
        
        teleportManager.startTeleport(player, home, plugin);
    }
    
    private void handleInfo(Player player) {
        Team team = teamManager.getPlayerTeam(player);
        if (team == null) {
            player.sendMessage(ChatColor.RED + "You are not in a team!");
            return;
        }
        
        // Open GUI instead of chat
        com.cookieevent.managers.TeamInfoGUI teamInfoGUI = new com.cookieevent.managers.TeamInfoGUI(teamManager, cookieTracker);
        teamInfoGUI.openTeamInfoGUI(player);
    }
    
    private void handleInvite(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage(ChatColor.RED + "Usage: /team invite <player>");
            return;
        }
        
        Team team = teamManager.getPlayerTeam(player);
        if (team == null) {
            player.sendMessage(ChatColor.RED + "You are not in a team!");
            return;
        }
        
        if (!team.isOwner(player.getUniqueId())) {
            player.sendMessage(ChatColor.RED + "Only the team owner can invite players!");
            return;
        }
        
        Player target = plugin.getServer().getPlayer(args[1]);
        if (target == null) {
            player.sendMessage(ChatColor.RED + "Player not found!");
            return;
        }
        
        if (inviteManager.invitePlayer(player, target, team.getName())) {
            player.sendMessage(ChatColor.GREEN + "Invited " + target.getName() + " to join your team!");
        } else {
            player.sendMessage(ChatColor.RED + "Could not invite player!");
        }
    }
    
    private void handlePrivate(Player player, String[] args) {
        Team team = teamManager.getPlayerTeam(player);
        if (team == null) {
            player.sendMessage(ChatColor.RED + "You are not in a team!");
            return;
        }
        
        if (!team.isOwner(player.getUniqueId())) {
            player.sendMessage(ChatColor.RED + "Only the team owner can change privacy settings!");
            return;
        }
        
        if (teamManager.setTeamPrivacy(player, true)) {
            player.sendMessage(ChatColor.GREEN + "Team is now private! Players need invites to join.");
        } else {
            player.sendMessage(ChatColor.RED + "Could not set team to private!");
        }
    }
    
    private void handlePublic(Player player) {
        Team team = teamManager.getPlayerTeam(player);
        if (team == null) {
            player.sendMessage(ChatColor.RED + "You are not in a team!");
            return;
        }
        
        if (!team.isOwner(player.getUniqueId())) {
            player.sendMessage(ChatColor.RED + "Only the team owner can change privacy settings!");
            return;
        }
        
        if (teamManager.setTeamPrivacy(player, false)) {
            player.sendMessage(ChatColor.GREEN + "Team is now public! Anyone can join.");
        } else {
            player.sendMessage(ChatColor.RED + "Could not set team to public!");
        }
    }
}

