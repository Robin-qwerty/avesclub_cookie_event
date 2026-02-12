package com.cookieevent.commands;

import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

public class TeamTabCompleter implements TabCompleter {
    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> completions = new ArrayList<>();
        
        if (args.length == 1) {
            // Sub-commands
            completions.add("create");
            completions.add("join");
            completions.add("leave");
            completions.add("sethome");
            completions.add("home");
            completions.add("info");
            completions.add("invite");
            completions.add("private");
            completions.add("public");
        } else if (args.length == 2) {
            String subCommand = args[0].toLowerCase();
            
            if (subCommand.equals("join")) {
                // Suggest team names (you could filter by public teams here)
                // For now, just return empty - could be enhanced
            } else if (subCommand.equals("invite") && sender instanceof Player) {
                // Suggest online player names
                for (Player player : org.bukkit.Bukkit.getOnlinePlayers()) {
                    if (player.getName().toLowerCase().startsWith(args[1].toLowerCase())) {
                        completions.add(player.getName());
                    }
                }
            }
        }
        
        // Filter based on what user has typed
        String current = args[args.length - 1].toLowerCase();
        completions.removeIf(s -> !s.toLowerCase().startsWith(current));
        
        return completions;
    }
}

