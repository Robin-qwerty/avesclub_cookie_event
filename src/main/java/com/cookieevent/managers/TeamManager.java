package com.cookieevent.managers;

import com.cookieevent.CookieEventPlugin;
import com.cookieevent.models.Team;
import org.bukkit.Location;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.*;

public class TeamManager {
    private final CookieEventPlugin plugin;
    private final Map<String, Team> teams;
    private final Map<UUID, String> playerTeams; // Player UUID -> Team Name
    
    public TeamManager(CookieEventPlugin plugin) {
        this.plugin = plugin;
        this.teams = new HashMap<>();
        this.playerTeams = new HashMap<>();
    }
    
    public boolean createTeam(String teamName, Player owner) {
        if (teamName.length() > 8) {
            return false; // Team name too long
        }
        
        if (teams.containsKey(teamName.toLowerCase())) {
            return false; // Team already exists
        }
        
        if (playerTeams.containsKey(owner.getUniqueId())) {
            return false; // Player is already in a team
        }
        
        Team team = new Team(teamName, owner.getUniqueId());
        teams.put(teamName.toLowerCase(), team);
        playerTeams.put(owner.getUniqueId(), teamName);
        
        saveTeams();
        return true;
    }
    
    public boolean joinTeam(String teamName, Player player, boolean requireInvite) {
        Team team = teams.get(teamName.toLowerCase());
        if (team == null) {
            return false; // Team doesn't exist
        }
        
        if (team.isGhostTeam()) {
            return false; // Cannot join ghost team
        }
        
        if (playerTeams.containsKey(player.getUniqueId())) {
            return false; // Player is already in a team
        }
        
        // Check team size limit (max 5 players)
        if (team.getMemberCount() >= 5) {
            return false; // Team is full
        }
        
        // Check if team is private and requires invite
        if (requireInvite && team.isPrivate() && !team.hasInvite(player.getUniqueId())) {
            return false; // Team is private and player doesn't have invite
        }
        
        if (team.addMember(player.getUniqueId())) {
            playerTeams.put(player.getUniqueId(), teamName);
            team.removeInvite(player.getUniqueId()); // Remove invite when joining
            saveTeams();
            
            // Notify all team members
            notifyTeamMembers(team, player.getName() + " joined the team!");
            
            return true;
        }
        
        return false;
    }
    
    private void notifyTeamMembers(Team team, String message) {
        for (UUID memberId : team.getMembers()) {
            org.bukkit.entity.Player member = plugin.getServer().getPlayer(memberId);
            if (member != null) {
                member.sendMessage(org.bukkit.ChatColor.GREEN + message);
            }
        }
    }
    
    public boolean joinTeam(String teamName, Player player) {
        return joinTeam(teamName, player, true);
    }
    
    public boolean kickPlayer(Player target) {
        String teamName = playerTeams.get(target.getUniqueId());
        if (teamName == null) {
            return false; // Player is not in a team
        }
        
        Team team = teams.get(teamName.toLowerCase());
        if (team == null) {
            return false;
        }
        
        if (team.removeMember(target.getUniqueId())) {
            playerTeams.remove(target.getUniqueId());
            saveTeams();
            return true;
        }
        
        return false;
    }
    
    public boolean setTeamPrivacy(Player player, boolean isPrivate) {
        Team team = getPlayerTeam(player);
        if (team == null || !team.isOwner(player.getUniqueId())) {
            return false;
        }
        
        team.setPrivate(isPrivate);
        saveTeams();
        return true;
    }
    
    public boolean leaveTeam(Player player) {
        String teamName = playerTeams.get(player.getUniqueId());
        if (teamName == null) {
            return false; // Player is not in a team
        }
        
        Team team = teams.get(teamName.toLowerCase());
        if (team == null) {
            return false;
        }
        
        if (team.removeMember(player.getUniqueId())) {
            playerTeams.remove(player.getUniqueId());
            saveTeams();
            return true;
        }
        
        return false;
    }
    
    public Team getPlayerTeam(Player player) {
        String teamName = playerTeams.get(player.getUniqueId());
        if (teamName == null) {
            return null;
        }
        return teams.get(teamName.toLowerCase());
    }
    
    public Team getTeam(String teamName) {
        return teams.get(teamName.toLowerCase());
    }
    
    public boolean setTeamHome(Player player, Location location) {
        Team team = getPlayerTeam(player);
        if (team == null || !team.isOwner(player.getUniqueId())) {
            return false;
        }
        
        team.setHome(location);
        saveTeams();
        return true;
    }
    
    public Location getTeamHome(Player player) {
        Team team = getPlayerTeam(player);
        if (team == null || !team.hasHome()) {
            return null;
        }
        return team.getHome();
    }
    
    public Collection<Team> getAllTeams() {
        return teams.values();
    }
    
    public void loadTeams() {
        File file = new File(plugin.getDataFolder(), "teams.yml");
        if (!file.exists()) {
            return;
        }
        
        FileConfiguration config = YamlConfiguration.loadConfiguration(file);
        teams.clear();
        playerTeams.clear();
        
        if (config.contains("teams")) {
            for (String teamName : config.getConfigurationSection("teams").getKeys(false)) {
                String path = "teams." + teamName;
                UUID owner = UUID.fromString(config.getString(path + ".owner"));
                Team team = new Team(teamName, owner);
                
                // Load ghost team status first
                boolean isGhost = config.getBoolean(path + ".ghost", false);
                if (isGhost) {
                    team.setGhostTeam(true);
                }
                
                // Load members
                List<String> memberList = config.getStringList(path + ".members");
                for (String memberStr : memberList) {
                    UUID member = UUID.fromString(memberStr);
                    if (!member.equals(owner)) {
                        team.addMember(member);
                    }
                    if (!isGhost) {
                        playerTeams.put(member, teamName);
                    }
                }
                
                // Load home
                if (config.contains(path + ".home")) {
                    Location home = (Location) config.get(path + ".home");
                    team.setHome(home);
                }
                
                // Load privacy
                team.setPrivate(config.getBoolean(path + ".private", false));
                
                // Load invites
                List<String> inviteList = config.getStringList(path + ".invites");
                for (String inviteStr : inviteList) {
                    UUID invite = UUID.fromString(inviteStr);
                    team.addInvite(invite);
                }
                
                teams.put(teamName.toLowerCase(), team);
            }
        }
    }
    
    public void saveTeams() {
        File file = new File(plugin.getDataFolder(), "teams.yml");
        FileConfiguration config = new YamlConfiguration();
        
        for (Map.Entry<String, Team> entry : teams.entrySet()) {
            Team team = entry.getValue();
            String path = "teams." + team.getName();
            
            config.set(path + ".owner", team.getOwner().toString());
            
            List<String> members = new ArrayList<>();
            for (UUID member : team.getMembers()) {
                members.add(member.toString());
            }
            config.set(path + ".members", members);
            
            if (team.hasHome()) {
                config.set(path + ".home", team.getHome());
            }
            
            config.set(path + ".ghost", team.isGhostTeam());
            config.set(path + ".private", team.isPrivate());
            
            List<String> invites = new ArrayList<>();
            for (UUID invite : team.getPendingInvites()) {
                invites.add(invite.toString());
            }
            config.set(path + ".invites", invites);
        }
        
        try {
            if (!plugin.getDataFolder().exists()) {
                plugin.getDataFolder().mkdirs();
            }
            config.save(file);
        } catch (IOException e) {
            plugin.getLogger().severe("Could not save teams.yml: " + e.getMessage());
        }
    }
}

