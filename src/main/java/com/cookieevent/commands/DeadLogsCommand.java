package com.cookieevent.commands;

import com.cookieevent.managers.DeathLogManager;
import com.cookieevent.models.DeathLog;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;

public class DeadLogsCommand implements CommandExecutor {
    private final DeathLogManager deathLogManager;
    private static final int LOGS_PER_PAGE = 10;
    
    public DeadLogsCommand(DeathLogManager deathLogManager) {
        this.deathLogManager = deathLogManager;
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("cookieevent.admin.deadlogs")) {
            sender.sendMessage(ChatColor.RED + "You don't have permission to use this command!");
            return true;
        }
        
        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + "This command can only be used by players!");
            return true;
        }
        
        Player player = (Player) sender;
        
        if (args.length == 0) {
            // Show list of all deaths
            showDeathLogs(player, 1, null);
        } else if (args.length == 1) {
            if (args[0].equalsIgnoreCase("inv")) {
                player.sendMessage(ChatColor.RED + "Usage: /deadlogs inv <deathid>");
                return true;
            }
            // Try to parse as page number first
            try {
                int page = Integer.parseInt(args[0]);
                showDeathLogs(player, page, null);
            } catch (NumberFormatException e) {
                // Not a number, treat as player name
                String playerName = args[0];
                showDeathLogsForPlayer(player, playerName, 1);
            }
        } else if (args.length == 2) {
            if (args[0].equalsIgnoreCase("inv")) {
                // Show inventory for specific death
                String deathId = args[1];
                showDeathInventory(player, deathId);
            } else {
                // Assume it's <playername> <page>
                String playerName = args[0];
                try {
                    int page = Integer.parseInt(args[1]);
                    showDeathLogsForPlayer(player, playerName, page);
                } catch (NumberFormatException e) {
                    player.sendMessage(ChatColor.RED + "Usage: /deadlogs [page] or /deadlogs <playername> [page] or /deadlogs inv <deathid>");
                }
            }
        } else {
            player.sendMessage(ChatColor.RED + "Usage: /deadlogs [page] or /deadlogs <playername> [page] or /deadlogs inv <deathid>");
        }
        
        return true;
    }
    
    private void showDeathLogs(Player player, int page, String filterPlayerName) {
        List<DeathLog> allLogs;
        if (filterPlayerName != null) {
            // Get logs for specific player
            org.bukkit.entity.Player targetPlayer = org.bukkit.Bukkit.getPlayer(filterPlayerName);
            if (targetPlayer != null) {
                allLogs = deathLogManager.getDeathLogsByPlayer(targetPlayer.getUniqueId());
            } else {
                // Try to find by name in logs
                allLogs = new java.util.ArrayList<>();
                for (DeathLog log : deathLogManager.getAllDeathLogs()) {
                    if (log.getPlayerName().equalsIgnoreCase(filterPlayerName)) {
                        allLogs.add(log);
                    }
                }
            }
        } else {
            allLogs = deathLogManager.getAllDeathLogs();
        }
        
        if (allLogs.isEmpty()) {
            if (filterPlayerName != null) {
                player.sendMessage(ChatColor.YELLOW + "No death logs found for player '" + filterPlayerName + "'.");
            } else {
                player.sendMessage(ChatColor.YELLOW + "No death logs found.");
            }
            return;
        }
        
        // Sort by timestamp descending (newest first)
        allLogs.sort((log1, log2) -> Long.compare(log2.getTimestamp(), log1.getTimestamp()));
        
        int totalPages = (int) Math.ceil((double) allLogs.size() / LOGS_PER_PAGE);
        if (page < 1 || page > totalPages) {
            player.sendMessage(ChatColor.RED + "Invalid page number! Available pages: 1-" + totalPages);
            return;
        }
        
        int startIndex = (page - 1) * LOGS_PER_PAGE;
        int endIndex = Math.min(startIndex + LOGS_PER_PAGE, allLogs.size());
        
        String title = filterPlayerName != null 
            ? "=== Death Logs for " + filterPlayerName + " (Page " + page + "/" + totalPages + ") ==="
            : "=== Death Logs (Page " + page + "/" + totalPages + ") ===";
        player.sendMessage(ChatColor.YELLOW + title);
        
        SimpleDateFormat dateFormat = new SimpleDateFormat("MM-dd HH:mm:ss");
        
        for (int i = startIndex; i < endIndex; i++) {
            DeathLog log = allLogs.get(i);
            Date date = new Date(log.getTimestamp());
            Location loc = log.getDeathLocation();
            
            String worldName = loc.getWorld() != null ? loc.getWorld().getName() : "unknown";
            String locationStr = String.format("%.1f, %.1f, %.1f", loc.getX(), loc.getY(), loc.getZ());
            
            player.sendMessage(ChatColor.GOLD + "[" + log.getDeathId() + "] " +
                ChatColor.WHITE + log.getPlayerName() + ChatColor.GRAY + " - " +
                ChatColor.YELLOW + dateFormat.format(date) + ChatColor.GRAY + " at " +
                ChatColor.AQUA + locationStr + ChatColor.GRAY + " (" + worldName + ") " +
                ChatColor.RED + log.getDeathCause());
        }
        
        if (page < totalPages) {
            if (filterPlayerName != null) {
                player.sendMessage(ChatColor.GRAY + "Use /deadlogs " + filterPlayerName + " " + (page + 1) + " to see more.");
            } else {
                player.sendMessage(ChatColor.GRAY + "Use /deadlogs " + (page + 1) + " to see more.");
            }
        }
    }
    
    private void showDeathLogsForPlayer(Player player, String playerName, int page) {
        showDeathLogs(player, page, playerName);
    }
    
    private void showDeathInventory(Player player, String deathId) {
        DeathLog log = deathLogManager.getDeathLog(deathId);
        
        if (log == null) {
            player.sendMessage(ChatColor.RED + "Death log with ID '" + deathId + "' not found!");
            return;
        }
        
        SimpleDateFormat dateFormat = new SimpleDateFormat("MM-dd HH:mm:ss");
        Date date = new Date(log.getTimestamp());
        Location loc = log.getDeathLocation();
        String worldName = loc.getWorld() != null ? loc.getWorld().getName() : "unknown";
        String locationStr = String.format("%.1f, %.1f, %.1f", loc.getX(), loc.getY(), loc.getZ());
        
        player.sendMessage(ChatColor.YELLOW + "=== Death Inventory ===");
        player.sendMessage(ChatColor.GOLD + "Player: " + ChatColor.WHITE + log.getPlayerName());
        player.sendMessage(ChatColor.GOLD + "Death ID: " + ChatColor.WHITE + log.getDeathId());
        player.sendMessage(ChatColor.GOLD + "Time: " + ChatColor.WHITE + dateFormat.format(date));
        player.sendMessage(ChatColor.GOLD + "Location: " + ChatColor.AQUA + locationStr + ChatColor.GRAY + " (" + worldName + ")");
        player.sendMessage(ChatColor.GOLD + "Cause: " + ChatColor.RED + log.getDeathCause());
        player.sendMessage("");
        
        // Store the dead player's CURRENT inventory as a pending restore (before giving them the death inventory)
        org.bukkit.entity.Player deadPlayer = org.bukkit.Bukkit.getPlayer(log.getPlayerUuid());
        if (deadPlayer != null && deadPlayer.isOnline()) {
            // Save the dead player's current inventory before giving them the death inventory
            ItemStack[] currentInventory = new ItemStack[41];
            // Copy main inventory (0-35)
            ItemStack[] mainInventory = deadPlayer.getInventory().getContents();
            if (mainInventory != null) {
                System.arraycopy(mainInventory, 0, currentInventory, 0, Math.min(mainInventory.length, 36));
            }
            // Copy armor (36-39)
            ItemStack[] armor = deadPlayer.getInventory().getArmorContents();
            if (armor != null) {
                System.arraycopy(armor, 0, currentInventory, 36, Math.min(armor.length, 4));
            }
            // Copy offhand (40)
            ItemStack offhand = deadPlayer.getInventory().getItemInOffHand();
            if (offhand != null && !offhand.getType().isAir()) {
                currentInventory[40] = offhand.clone();
            }
            deathLogManager.setPendingRestore(log.getPlayerUuid(), currentInventory);
        }
        
        // Get the death inventory
        ItemStack[] inventory = log.getInventory();
        
        // Give inventory to admin (the player who ran the command), not the dead player
        // Check if admin has inventory space
        java.util.HashMap<Integer, ItemStack> leftover = new java.util.HashMap<>();
        for (int i = 0; i < inventory.length; i++) {
            if (inventory[i] != null) {
                leftover.putAll(player.getInventory().addItem(inventory[i]));
            }
        }
        
        if (!leftover.isEmpty()) {
            player.sendMessage(ChatColor.RED + "Warning: Your inventory is full! Some items could not be added.");
            player.sendMessage(ChatColor.YELLOW + "Items that couldn't fit: " + leftover.size());
        } else {
            player.sendMessage(ChatColor.GREEN + "Death inventory restored to your inventory!");
        }
        
        // Only notify the dead player if they're online (they can use /undo to get their current inventory back)
        if (deadPlayer != null && deadPlayer.isOnline()) {
            deadPlayer.sendMessage(ChatColor.YELLOW + "An administrator has retrieved your death inventory. Your current inventory has been saved. Use /undo to restore it.");
        }
        
        // Only the admin sees this message
        player.sendMessage(ChatColor.YELLOW + "The dead player's current inventory has been saved. They can use /undo to restore it.");
    }
}

