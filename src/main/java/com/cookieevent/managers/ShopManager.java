package com.cookieevent.managers;

import com.cookieevent.CookieEventPlugin;
import com.cookieevent.models.Team;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ShopManager {
    private final CookieEventPlugin plugin;
    private final CookieTracker cookieTracker;
    private final TeamManager teamManager;
    private final Map<String, ShopItem> shopItems;
    
    public ShopManager(CookieEventPlugin plugin, CookieTracker cookieTracker, TeamManager teamManager) {
        this.plugin = plugin;
        this.cookieTracker = cookieTracker;
        this.teamManager = teamManager;
        this.shopItems = new HashMap<>();
        loadShop();
    }
    
    public void loadShop() {
        File file = new File(plugin.getDataFolder(), "shop.yml");
        
        // Create example shop.yml if it doesn't exist
        if (!file.exists()) {
            createExampleShop(file);
            // Continue to load the file we just created
        }
        
        FileConfiguration config = YamlConfiguration.loadConfiguration(file);
        shopItems.clear();
        
        if (config.contains("items")) {
            for (String key : config.getConfigurationSection("items").getKeys(false)) {
                String path = "items." + key;
                String materialStr = config.getString(path + ".material", "WHEAT_SEEDS");
                
                // Try to parse material, skip if invalid
                Material material;
                try {
                    material = Material.valueOf(materialStr.toUpperCase());
                } catch (IllegalArgumentException e) {
                    plugin.getLogger().warning("Invalid material '" + materialStr + "' in shop.yml for item '" + key + "'. Skipping this item.");
                    continue;
                }
                
                int amount = config.getInt(path + ".amount", 1);
                int price = config.getInt(path + ".price", 10);
                int slot = config.getInt(path + ".slot", -1); // -1 means auto-place
                
                shopItems.put(key, new ShopItem(material, amount, price, slot));
            }
        }
    }
    
    private void createExampleShop(File file) {
        FileConfiguration config = new YamlConfiguration();
        
        config.set("items.seeds.material", "WHEAT_SEEDS");
        config.set("items.seeds.amount", 64);
        config.set("items.seeds.price", 50);
        config.set("items.seeds.slot", 10);
        
        config.set("items.carrot.material", "CARROT");
        config.set("items.carrot.amount", 32);
        config.set("items.carrot.price", 100);
        config.set("items.carrot.slot", 12);
        
        config.set("items.potato.material", "POTATO");
        config.set("items.potato.amount", 32);
        config.set("items.potato.price", 100);
        config.set("items.potato.slot", 14);
        
        try {
            if (!plugin.getDataFolder().exists()) {
                plugin.getDataFolder().mkdirs();
            }
            config.save(file);
            plugin.getLogger().info("Created example shop.yml");
        } catch (IOException e) {
            plugin.getLogger().severe("Could not create shop.yml: " + e.getMessage());
        }
    }
    
    public void openShopGUI(Player player) {
        Team team = teamManager.getPlayerTeam(player);
        if (team == null) {
            player.sendMessage(ChatColor.RED + "You must be in a team to use the shop!");
            return;
        }
        
        int teamCookies = cookieTracker.getTeamCookies(team.getName());
        Inventory gui = Bukkit.createInventory(null, 54, ChatColor.GOLD + "Cookie Shop");
        
        // Add info item at top
        ItemStack infoItem = new ItemStack(Material.COOKIE);
        ItemMeta infoMeta = infoItem.getItemMeta();
        infoMeta.setDisplayName(ChatColor.GOLD + "Team Cookies: " + ChatColor.YELLOW + teamCookies);
        List<String> infoLore = new ArrayList<>();
        infoLore.add(ChatColor.GRAY + "Click items below to purchase!");
        infoMeta.setLore(infoLore);
        infoItem.setItemMeta(infoMeta);
        gui.setItem(4, infoItem);
        
        // Add shop items
        int autoSlot = 9; // Start after first row
        for (Map.Entry<String, ShopItem> entry : shopItems.entrySet()) {
            ShopItem item = entry.getValue();
            int slot = item.slot >= 0 ? item.slot : autoSlot++;
            
            if (slot >= 54) continue; // Skip if slot is out of bounds
            
            ItemStack shopItem = new ItemStack(item.material, item.amount);
            ItemMeta meta = shopItem.getItemMeta();
            meta.setDisplayName(ChatColor.GREEN + entry.getKey());
            List<String> lore = new ArrayList<>();
            lore.add(ChatColor.GRAY + "Amount: " + ChatColor.WHITE + item.amount);
            lore.add(ChatColor.GRAY + "Price: " + ChatColor.YELLOW + item.price + " cookies");
            if (teamCookies >= item.price) {
                lore.add(ChatColor.GREEN + "Click to purchase!");
            } else {
                lore.add(ChatColor.RED + "Not enough cookies!");
            }
            meta.setLore(lore);
            shopItem.setItemMeta(meta);
            gui.setItem(slot, shopItem);
        }
        
        player.openInventory(gui);
    }
    
    public List<String> getShopItems() {
        return new ArrayList<>(shopItems.keySet());
    }
    
    public ShopItem getShopItem(String key) {
        return shopItems.get(key);
    }
    
    public Map<String, ShopItem> getAllShopItems() {
        return new HashMap<>(shopItems);
    }
    
    public boolean buyItem(Player player, String itemKey) {
        ShopItem item = shopItems.get(itemKey);
        if (item == null) {
            return false;
        }
        
        Team team = teamManager.getPlayerTeam(player);
        if (team == null) {
            player.sendMessage(org.bukkit.ChatColor.RED + "You must be in a team to buy items!");
            return false;
        }
        
        String teamName = team.getName();
        int teamCookies = cookieTracker.getTeamCookies(teamName);
        
        if (teamCookies < item.price) {
            player.sendMessage(org.bukkit.ChatColor.RED + "Your team doesn't have enough cookies! Need " + 
                item.price + ", have " + teamCookies);
            return false;
        }
        
        // Check if player has inventory space
        ItemStack itemStack = new ItemStack(item.material, item.amount);
        java.util.HashMap<Integer, ItemStack> leftover = player.getInventory().addItem(itemStack);
        
        if (!leftover.isEmpty()) {
            // Inventory is full, don't charge cookies
            player.sendMessage(org.bukkit.ChatColor.RED + "Your inventory is full! Make space and try again.");
            return false;
        }
        
        // Remove cookies from team (only if item was successfully added)
        cookieTracker.removeCookiesFromTeam(teamName, item.price, "Shop (" + player.getName() + ")");
        
        player.sendMessage(org.bukkit.ChatColor.GREEN + "Purchased " + item.amount + "x " + 
            item.material.name() + " for " + item.price + " cookies!");
        
        return true;
    }
    
    public CookieEventPlugin getPlugin() {
        return plugin;
    }
    
    public CookieTracker getCookieTracker() {
        return cookieTracker;
    }
    
    public static class ShopItem {
        public final Material material;
        public final int amount;
        public final int price;
        public final int slot;
        
        public ShopItem(Material material, int amount, int price, int slot) {
            this.material = material;
            this.amount = amount;
            this.price = price;
            this.slot = slot;
        }
    }
}
