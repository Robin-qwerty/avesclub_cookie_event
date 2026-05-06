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
    private com.cookieevent.managers.RegionManager regionManager;
    
    public TeamCommand(TeamManager teamManager, CookieTracker cookieTracker, TeleportManager teleportManager, InviteManager inviteManager, CookieEventPlugin plugin) {
        this.teamManager = teamManager;
        this.cookieTracker = cookieTracker;
        this.teleportManager = teleportManager;
        this.inviteManager = inviteManager;
        this.plugin = plugin;
    }
    
    public void setRegionManager(com.cookieevent.managers.RegionManager regionManager) {
        this.regionManager = regionManager;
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
            case "delhome":
                handleDelHome(player);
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
            case "kick":
                handleKick(player, args);
                break;
            case "changeleader":
                handleChangeLeader(player, args);
                break;
            case "claim":
                handleClaim(player);
                break;
            case "unclaim":
                handleUnclaim(player);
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
        player.sendMessage(ChatColor.GREEN + "/team delhome - Remove team home (owner only)");
        player.sendMessage(ChatColor.GREEN + "/team home - Teleport to team home");
        player.sendMessage(ChatColor.GREEN + "/team info - Show team information");
        player.sendMessage(ChatColor.GREEN + "/team invite <player> - Invite a player (owner only)");
        player.sendMessage(ChatColor.GREEN + "/team kick <player> - Kick a player from your team (owner only)");
        player.sendMessage(ChatColor.GREEN + "/team changeleader <player> - Transfer leadership to another member (owner only)");
        player.sendMessage(ChatColor.GREEN + "/team private - Make team private (owner only)");
        player.sendMessage(ChatColor.GREEN + "/team public - Make team public (owner only)");
        Team playerTeam = teamManager.getPlayerTeam(player);
        if (playerTeam != null && playerTeam.isOwner(player.getUniqueId())) {
            player.sendMessage(ChatColor.GREEN + "/team claim - Claim a 7x7 chunk region (owner only)");
            player.sendMessage(ChatColor.GREEN + "/team unclaim - Unclaim your team's region (owner only)");
        }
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
        
        if (team.getMemberCount() >= 6) {
            player.sendMessage(ChatColor.RED + "This team is full! (Max 6 players)");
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
    
    private void handleDelHome(Player player) {
        Team team = teamManager.getPlayerTeam(player);
        if (team == null) {
            player.sendMessage(ChatColor.RED + "You are not in a team!");
            return;
        }
        
        if (!team.getOwner().equals(player.getUniqueId())) {
            player.sendMessage(ChatColor.RED + "Only the team owner can remove the team home!");
            return;
        }
        
        if (!team.hasHome()) {
            player.sendMessage(ChatColor.RED + "Your team does not have a home set!");
            return;
        }
        
        if (teamManager.removeTeamHome(player)) {
            player.sendMessage(ChatColor.GREEN + "Team home removed! You can set a new one with /team sethome");
        } else {
            player.sendMessage(ChatColor.RED + "Could not remove team home!");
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
        
        if (team.getMemberCount() >= 6) {
            player.sendMessage(ChatColor.RED + "Your team is full! (Max 6 players)");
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
    
    private void handleKick(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage(ChatColor.RED + "Usage: /team kick <player>");
            return;
        }
        
        Team team = teamManager.getPlayerTeam(player);
        if (team == null) {
            player.sendMessage(ChatColor.RED + "You are not in a team!");
            return;
        }
        
        // Check if player is the owner
        if (!team.getOwner().equals(player.getUniqueId())) {
            player.sendMessage(ChatColor.RED + "Only the team owner can kick players!");
            return;
        }
        
        // Find target player
        Player target = org.bukkit.Bukkit.getPlayer(args[1]);
        if (target == null) {
            player.sendMessage(ChatColor.RED + "Player '" + args[1] + "' not found or not online!");
            return;
        }
        
        // Check if target is in the same team
        Team targetTeam = teamManager.getPlayerTeam(target);
        if (targetTeam == null || !targetTeam.getName().equals(team.getName())) {
            player.sendMessage(ChatColor.RED + "Player '" + target.getName() + "' is not in your team!");
            return;
        }
        
        // Check if trying to kick yourself
        if (target.getUniqueId().equals(player.getUniqueId())) {
            player.sendMessage(ChatColor.RED + "You cannot kick yourself! Use /team leave instead.");
            return;
        }
        
        // Kick the player
        if (teamManager.kickPlayerFromTeam(team.getName(), target, player)) {
            player.sendMessage(ChatColor.GREEN + "Kicked " + target.getName() + " from your team!");
            target.sendMessage(ChatColor.RED + "You were kicked from the team by " + player.getName() + "!");
            
            // Update display name and scoreboard for kicked player
            cookieTracker.onPlayerLeaveTeam(target);
            plugin.getDisplayNameManager().updateDisplayName(target);
            plugin.getScoreboardManager().invalidateCache(target);
            plugin.getScoreboardManager().updateScoreboard(target);
            
            // Update remaining team members' scoreboards
            for (UUID memberId : team.getMembers()) {
                Player member = org.bukkit.Bukkit.getPlayer(memberId);
                if (member != null && member.isOnline()) {
                    plugin.getScoreboardManager().invalidateCache(member);
                    plugin.getScoreboardManager().updateScoreboard(member);
                }
            }
            
            // Update all display names
            plugin.getDisplayNameManager().updateAllDisplayNames();
        } else {
            player.sendMessage(ChatColor.RED + "Could not kick player from team!");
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
    
    private void handleChangeLeader(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage(ChatColor.RED + "Usage: /team changeleader <player>");
            return;
        }
        
        Team team = teamManager.getPlayerTeam(player);
        if (team == null) {
            player.sendMessage(ChatColor.RED + "You are not in a team!");
            return;
        }
        
        // Check if player is the owner
        if (!team.getOwner().equals(player.getUniqueId())) {
            player.sendMessage(ChatColor.RED + "Only the team owner can change the leader!");
            return;
        }
        
        // Find target player
        Player target = org.bukkit.Bukkit.getPlayer(args[1]);
        if (target == null) {
            // Try offline player
            org.bukkit.OfflinePlayer offlineTarget = null;
            for (org.bukkit.OfflinePlayer offlinePlayer : org.bukkit.Bukkit.getOfflinePlayers()) {
                if (offlinePlayer.getName() != null && offlinePlayer.getName().equalsIgnoreCase(args[1])) {
                    offlineTarget = offlinePlayer;
                    break;
                }
            }
            
            if (offlineTarget == null || !team.getMembers().contains(offlineTarget.getUniqueId())) {
                player.sendMessage(ChatColor.RED + "Player '" + args[1] + "' not found or not in your team!");
                return;
            }
            
            // Change leader to offline player
            if (teamManager.changeTeamLeader(team.getName(), offlineTarget.getUniqueId(), player)) {
                player.sendMessage(ChatColor.GREEN + "Transferred team leadership to " + offlineTarget.getName() + "!");
                
                // Update display names and scoreboards
                plugin.getDisplayNameManager().updateAllDisplayNames();
                for (UUID memberId : team.getMembers()) {
                    Player member = org.bukkit.Bukkit.getPlayer(memberId);
                    if (member != null && member.isOnline()) {
                        plugin.getScoreboardManager().invalidateCache(member);
                        plugin.getScoreboardManager().updateScoreboard(member);
                    }
                }
            } else {
                player.sendMessage(ChatColor.RED + "Could not transfer leadership!");
            }
            return;
        }
        
        // Check if target is in the same team
        Team targetTeam = teamManager.getPlayerTeam(target);
        if (targetTeam == null || !targetTeam.getName().equals(team.getName())) {
            player.sendMessage(ChatColor.RED + "Player '" + target.getName() + "' is not in your team!");
            return;
        }
        
        // Check if trying to change to yourself
        if (target.getUniqueId().equals(player.getUniqueId())) {
            player.sendMessage(ChatColor.RED + "You are already the team leader!");
            return;
        }
        
        // Change leader
        if (teamManager.changeTeamLeader(team.getName(), target.getUniqueId(), player)) {
            player.sendMessage(ChatColor.GREEN + "Transferred team leadership to " + target.getName() + "!");
            target.sendMessage(ChatColor.GREEN + "You are now the leader of team '" + team.getName() + "'!");
            
            // Update display names and scoreboards
            plugin.getDisplayNameManager().updateDisplayName(player);
            plugin.getDisplayNameManager().updateDisplayName(target);
            plugin.getDisplayNameManager().updateAllDisplayNames();
            
            plugin.getScoreboardManager().invalidateCache(player);
            plugin.getScoreboardManager().invalidateCache(target);
            plugin.getScoreboardManager().updateScoreboard(player);
            plugin.getScoreboardManager().updateScoreboard(target);
            
            // Update other team members' scoreboards
            for (UUID memberId : team.getMembers()) {
                if (!memberId.equals(player.getUniqueId()) && !memberId.equals(target.getUniqueId())) {
                    Player member = org.bukkit.Bukkit.getPlayer(memberId);
                    if (member != null && member.isOnline()) {
                        plugin.getScoreboardManager().invalidateCache(member);
                        plugin.getScoreboardManager().updateScoreboard(member);
                    }
                }
            }
        } else {
            player.sendMessage(ChatColor.RED + "Could not transfer leadership!");
        }
    }
    
    private void handleClaim(Player player) {
        if (regionManager == null) {
            player.sendMessage(ChatColor.RED + "Region claiming is not available!");
            return;
        }
        
        if (regionManager.claimRegion(player)) {
            player.sendMessage(ChatColor.GREEN + "Successfully claimed a 7x7 chunk region centered on your location!");
        } else {
            Team team = teamManager.getPlayerTeam(player);
            if (team == null) {
                player.sendMessage(ChatColor.RED + "You must be in a team to claim land!");
            } else if (!team.isOwner(player.getUniqueId())) {
                player.sendMessage(ChatColor.RED + "Only the team owner can claim land!");
            } else {
                // Check if too close to spawn
                org.bukkit.Location spawnLoc = plugin.getConfigManager().getSpawnLocation();
                if (spawnLoc != null && spawnLoc.getWorld() != null) {
                    if (player.getWorld().equals(spawnLoc.getWorld())) {
                        double distance = player.getLocation().distance(spawnLoc);
                        if (distance < 500) {
                            player.sendMessage(ChatColor.RED + "You cannot claim land within 500 blocks of spawn!");
                            return;
                        }
                    }
                }
                player.sendMessage(ChatColor.RED + "Could not claim region! It may overlap with or be too close to another team's claim.");
            }
        }
    }
    
    private void handleUnclaim(Player player) {
        if (regionManager == null) {
            player.sendMessage(ChatColor.RED + "Region claiming is not available!");
            return;
        }
        
        if (regionManager.unclaimRegion(player)) {
            player.sendMessage(ChatColor.GREEN + "Successfully unclaimed your team's region!");
        } else {
            Team team = teamManager.getPlayerTeam(player);
            if (team == null) {
                player.sendMessage(ChatColor.RED + "You must be in a team to unclaim land!");
            } else if (!team.isOwner(player.getUniqueId())) {
                player.sendMessage(ChatColor.RED + "Only the team owner can unclaim land!");
            } else {
                player.sendMessage(ChatColor.RED + "Your team has no claimed regions to unclaim!");
            }
        }
    }
}

