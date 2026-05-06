package com.cookieevent.listeners;

import com.cookieevent.managers.DeathLogManager;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.ItemStack;

public class DeathListener implements Listener {
    private final DeathLogManager deathLogManager;
    
    public DeathListener(DeathLogManager deathLogManager) {
        this.deathLogManager = deathLogManager;
    }
    
    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        
        // Get player's inventory before death (including armor and offhand)
        ItemStack[] inventory = new ItemStack[41]; // 36 inventory + 4 armor + 1 offhand
        
        // Copy main inventory (0-35)
        ItemStack[] mainInventory = player.getInventory().getContents();
        if (mainInventory != null) {
            System.arraycopy(mainInventory, 0, inventory, 0, Math.min(mainInventory.length, 36));
        }
        
        // Copy armor (36-39: helmet, chestplate, leggings, boots)
        ItemStack[] armor = player.getInventory().getArmorContents();
        if (armor != null) {
            for (int i = 0; i < Math.min(armor.length, 4); i++) {
                if (armor[i] != null) {
                    inventory[36 + i] = armor[i].clone();
                }
            }
        }
        
        // Copy offhand (40)
        ItemStack offhand = player.getInventory().getItemInOffHand();
        if (offhand != null) {
            try {
                // Check if item is air (works for both old and new API)
                if (offhand.getType() != org.bukkit.Material.AIR) {
                    inventory[40] = offhand.clone();
                }
            } catch (Exception e) {
                // Fallback: just clone if not null
                inventory[40] = offhand.clone();
            }
        }
        
        // Get death cause
        String deathCause = "Unknown";
        if (event.getDeathMessage() != null) {
            // Extract cause from death message (e.g., "Player was slain by Zombie" -> "Slain by Zombie")
            deathCause = event.getDeathMessage();
            // Remove player name from death message if present
            if (deathCause.contains(player.getName())) {
                deathCause = deathCause.replace(player.getName(), "").trim();
            }
        } else if (event.getEntity().getLastDamageCause() != null) {
            // Fallback to damage cause type
            deathCause = event.getEntity().getLastDamageCause().getCause().name().replace("_", " ");
        }
        
        // Log the death
        deathLogManager.logDeath(
            player.getUniqueId(),
            player.getName(),
            player.getLocation(),
            inventory,
            deathCause
        );
    }
}

