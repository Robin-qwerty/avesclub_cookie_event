package com.cookieevent.commands;

import com.cookieevent.managers.DeathLogManager;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public class UndoCommand implements CommandExecutor {
    private final DeathLogManager deathLogManager;
    
    public UndoCommand(DeathLogManager deathLogManager) {
        this.deathLogManager = deathLogManager;
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + "This command can only be used by players!");
            return true;
        }
        
        Player player = (Player) sender;
        
        if (!deathLogManager.hasPendingRestore(player.getUniqueId())) {
            player.sendMessage(ChatColor.RED + "You don't have any pending inventory restore!");
            return true;
        }
        
        ItemStack[] inventory = deathLogManager.getPendingRestore(player.getUniqueId());
        
        if (inventory == null || inventory.length < 41) {
            player.sendMessage(ChatColor.RED + "Error: Invalid inventory data. Please contact an administrator.");
            deathLogManager.clearPendingRestore(player.getUniqueId());
            return true;
        }
        
        // Clear current inventory first
        player.getInventory().clear();
        player.getInventory().setArmorContents(new ItemStack[4]); // Clear armor
        player.getInventory().setItemInOffHand(null); // Clear offhand
        
        // Restore main inventory (slots 0-35)
        java.util.HashMap<Integer, ItemStack> leftover = new java.util.HashMap<>();
        for (int i = 0; i < 36 && i < inventory.length; i++) {
            if (inventory[i] != null) {
                leftover.putAll(player.getInventory().addItem(inventory[i]));
            }
        }
        
        // Restore armor (slots 36-39: helmet, chestplate, leggings, boots)
        ItemStack[] armor = new ItemStack[4];
        for (int i = 0; i < 4 && (36 + i) < inventory.length; i++) {
            if (inventory[36 + i] != null) {
                armor[i] = inventory[36 + i].clone();
            }
        }
        player.getInventory().setArmorContents(armor);
        
        // Restore offhand (slot 40)
        if (inventory.length > 40 && inventory[40] != null) {
            player.getInventory().setItemInOffHand(inventory[40].clone());
        }
        
        // Clear the pending restore
        deathLogManager.clearPendingRestore(player.getUniqueId());
        
        if (!leftover.isEmpty()) {
            player.sendMessage(ChatColor.RED + "Warning: Your inventory is full! Some items could not be added.");
            player.sendMessage(ChatColor.YELLOW + "Items that couldn't fit: " + leftover.size());
        } else {
            player.sendMessage(ChatColor.GREEN + "Your inventory has been restored!");
        }
        
        return true;
    }
}

