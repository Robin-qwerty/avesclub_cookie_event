package com.cookieevent.commands;

import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.util.ArrayList;
import java.util.List;

public class CookieTabCompleter implements TabCompleter {
    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> completions = new ArrayList<>();
        
        if (args.length == 1) {
            completions.add("team");
            completions.add("player");
            if (sender.hasPermission("cookieevent.reload")) {
                completions.add("reload");
            }
        }
        
        // Filter based on what user has typed
        String current = args.length > 0 ? args[args.length - 1].toLowerCase() : "";
        completions.removeIf(s -> !s.toLowerCase().startsWith(current));
        
        return completions;
    }
}

