package com.cookieevent.managers;

import com.cookieevent.CookieEventPlugin;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;

public class BossbarManager {
    private final CookieEventPlugin plugin;
    private final CookieTracker cookieTracker;
    private final ConfigManager configManager;
    private BossBar bossBar;
    private int goal;
    
    public BossbarManager(CookieEventPlugin plugin, CookieTracker cookieTracker, ConfigManager configManager) {
        this.plugin = plugin;
        this.cookieTracker = cookieTracker;
        this.configManager = configManager;
        this.goal = configManager.getConfig().getInt("goal", 10000);
        createBossBar();
    }
    
    private void createBossBar() {
        if (bossBar != null) {
            bossBar.removeAll();
        }
        bossBar = Bukkit.createBossBar("", BarColor.YELLOW, BarStyle.SOLID);
        updateBossBar();
        
        // Show to all online players
        for (Player player : Bukkit.getOnlinePlayers()) {
            bossBar.addPlayer(player);
        }
    }
    
    public void updateBossBar() {
        if (bossBar == null) {
            return; // BossBar not initialized yet
        }
        
        int totalCookies = getTotalCookies();
        double progress = Math.min(1.0, (double) totalCookies / goal);
        
        String title = ChatColor.GOLD + "Total Cookies: " + ChatColor.YELLOW + totalCookies + 
            ChatColor.GOLD + " / " + ChatColor.YELLOW + goal;
        
        bossBar.setTitle(title);
        bossBar.setProgress(progress);
    }
    
    private int getTotalCookies() {
        return cookieTracker.getTotalCookies();
    }
    
    public void setGoal(int newGoal) {
        this.goal = newGoal;
        saveGoal();
        updateBossBar();
    }
    
    public int getGoal() {
        return goal;
    }
    
    public void addPlayer(Player player) {
        if (bossBar != null) {
            bossBar.addPlayer(player);
        }
    }
    
    public void removePlayer(Player player) {
        if (bossBar != null) {
            bossBar.removePlayer(player);
        }
    }
    
    public void loadGoal() {
        goal = configManager.getConfig().getInt("goal", 10000);
        if (bossBar != null) {
            updateBossBar();
        }
    }
    
    private void saveGoal() {
        configManager.getConfig().set("goal", goal);
        configManager.saveConfig();
    }
}
