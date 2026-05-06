package com.cookieevent.commands;

import com.cookieevent.managers.DeathLogManager;
import com.cookieevent.models.DeathLog;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.util.ArrayList;
import java.util.List;

public class DeadLogsTabCompleter implements TabCompleter {
    private final DeathLogManager deathLogManager;
    private static final int LOGS_PER_PAGE = 10;
    
    public DeadLogsTabCompleter(DeathLogManager deathLogManager) {
        this.deathLogManager = deathLogManager;
    }
    
    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> completions = new ArrayList<>();
        
        if (!sender.hasPermission("cookieevent.admin.deadlogs")) {
            return completions;
        }
        
        if (args.length == 1) {
            // Suggest "inv" or page numbers
            completions.add("inv");
            
            // Calculate total pages
            List<DeathLog> allLogs = deathLogManager.getAllDeathLogs();
            if (!allLogs.isEmpty()) {
                int totalPages = (int) Math.ceil((double) allLogs.size() / LOGS_PER_PAGE);
                for (int i = 1; i <= totalPages; i++) {
                    completions.add(String.valueOf(i));
                }
            }
        } else if (args.length == 2 && args[0].equalsIgnoreCase("inv")) {
            // Suggest death IDs
            List<DeathLog> allLogs = deathLogManager.getAllDeathLogs();
            // Sort by timestamp descending (newest first) to match display order
            allLogs.sort((log1, log2) -> Long.compare(log2.getTimestamp(), log1.getTimestamp()));
            
            for (DeathLog log : allLogs) {
                String deathId = log.getDeathId();
                if (deathId.toLowerCase().startsWith(args[1].toLowerCase())) {
                    completions.add(deathId);
                }
            }
        }
        
        // Filter based on what user has typed
        String current = args[args.length - 1].toLowerCase();
        completions.removeIf(s -> !s.toLowerCase().startsWith(current));
        
        return completions;
    }
}

