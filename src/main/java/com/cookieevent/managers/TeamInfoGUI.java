package com.cookieevent.managers;

import com.cookieevent.models.Team;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class TeamInfoGUI {
    private final TeamManager teamManager;
    private final CookieTracker cookieTracker;
    
    public TeamInfoGUI(TeamManager teamManager, CookieTracker cookieTracker) {
        this.teamManager = teamManager;
        this.cookieTracker = cookieTracker;
    }
    
    public void openTeamInfoGUI(Player player) {
        Team team = teamManager.getPlayerTeam(player);
        if (team == null) {
            player.sendMessage(ChatColor.RED + "You are not in a team!");
            return;
        }
        openTeamInfoGUI(player, team);
    }
    
    public void openTeamInfoGUI(Player player, Team team) {
        int teamCookies = cookieTracker.getTeamCookies(team.getName());
        Inventory gui = Bukkit.createInventory(null, 54, ChatColor.GOLD + "Team Info: " + team.getName());
        
        // Team info item at top
        ItemStack infoItem = new ItemStack(Material.COOKIE);
        ItemMeta infoMeta = infoItem.getItemMeta();
        infoMeta.setDisplayName(ChatColor.GOLD + team.getName());
        List<String> infoLore = new ArrayList<>();
        infoLore.add(ChatColor.GRAY + "Cookies: " + ChatColor.YELLOW + teamCookies);
        infoLore.add(ChatColor.GRAY + "Members: " + ChatColor.WHITE + team.getMemberCount() + "/6");
        infoLore.add(ChatColor.GRAY + "Home: " + ChatColor.WHITE + (team.hasHome() ? "Set" : "Not set"));
        infoLore.add(ChatColor.GRAY + "Privacy: " + ChatColor.WHITE + (team.isPrivate() ? "Private" : "Public"));
        if (team.isGhostTeam()) {
            infoLore.add(ChatColor.RED + "Status: Ghost Team");
        }
        infoMeta.setLore(infoLore);
        infoItem.setItemMeta(infoMeta);
        gui.setItem(4, infoItem);
        
        // Team members
        int slot = 9; // Start after first row
        for (UUID memberId : team.getMembers()) {
            if (slot >= 45) break; // Don't go past 6th row
            
            Player member = Bukkit.getPlayer(memberId);
            // Get player name even if offline
            String memberName = Bukkit.getOfflinePlayer(memberId).getName();
            if (memberName == null) {
                memberName = "Unknown Player";
            }
            boolean isOwner = team.isOwner(memberId);
            int contribution = member != null ? cookieTracker.getPlayerTeamContribution(member) : 
                cookieTracker.getPlayerTeamContribution(memberId, team.getName());
            
            ItemStack memberItem;
            if (member != null) {
                memberItem = new ItemStack(Material.PLAYER_HEAD);
                SkullMeta skullMeta = (SkullMeta) memberItem.getItemMeta();
                skullMeta.setOwningPlayer(member);
                memberItem.setItemMeta(skullMeta);
            } else {
                memberItem = new ItemStack(Material.GRAY_DYE);
            }
            
            ItemMeta meta = memberItem.getItemMeta();
            meta.setDisplayName((isOwner ? ChatColor.GOLD + "★ " : ChatColor.WHITE) + memberName);
            List<String> lore = new ArrayList<>();
            lore.add(ChatColor.GRAY + "Role: " + (isOwner ? ChatColor.GOLD + "Team Leader" : ChatColor.WHITE + "Member"));
            lore.add(ChatColor.GRAY + "Cookies Collected: " + ChatColor.YELLOW + contribution);
            if (member == null) {
                lore.add(ChatColor.RED + "Offline");
            }
            meta.setLore(lore);
            memberItem.setItemMeta(meta);
            gui.setItem(slot++, memberItem);
        }
        
        player.openInventory(gui);
    }
}

