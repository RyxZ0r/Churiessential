package com.churiessentials;

import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class EssCommands implements CommandExecutor, TabCompleter {

    private final ChuriEssentials plugin;

    public EssCommands(ChuriEssentials plugin) {
        this.plugin = plugin;
    }

    /** Returns 1-6, or -1 when the text is not a valid home number. */
    private static int parseNumber(String text) {
        try {
            int n = Integer.parseInt(text.trim());
            return (n >= 1 && n <= HomeManager.MAX) ? n : -1;
        } catch (NumberFormatException ex) {
            return -1;
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String name = command.getName().toLowerCase(Locale.ROOT);

        if (name.equals("churiess")) {
            if (!sender.hasPermission("churiessentials.admin")) {
                sender.sendMessage("You do not have permission to use this command.");
                return true;
            }
            if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
                plugin.reloadAll();
                plugin.send(sender, "reloaded");
            } else if (args.length == 1 && args[0].equalsIgnoreCase("importwarps")) {
                WarpManager.ImportResult result = plugin.warps().importEssentials();
                if (!result.folderFound()) {
                    plugin.send(sender, "import-none");
                } else {
                    plugin.send(sender, "import-done",
                            "count", String.valueOf(result.imported()),
                            "skipped", String.valueOf(result.skipped()));
                }
            } else {
                plugin.send(sender, "usage-admin");
            }
            return true;
        }

        if (!(sender instanceof Player player)) {
            plugin.send(sender, "player-only");
            return true;
        }

        switch (name) {
            case "home" -> {
                if (args.length == 0) {
                    HomeGui.open(plugin, player);
                } else if (args.length == 1) {
                    int n = parseNumber(args[0]);
                    if (n < 0) {
                        plugin.send(player, "invalid-number");
                        plugin.playSound(player, "error");
                    } else {
                        HomeActions.teleport(plugin, player, n);
                    }
                } else {
                    plugin.send(player, "usage-home");
                }
            }
            case "sethome" -> {
                if (args.length > 1) {
                    plugin.send(player, "usage-sethome");
                    return true;
                }
                int unlocked = plugin.homes().unlocked(player);
                if (unlocked < 1) {
                    plugin.send(player, "no-homes-unlocked");
                    plugin.playSound(player, "error");
                    return true;
                }
                int n;
                if (args.length == 1) {
                    n = parseNumber(args[0]);
                    if (n < 0) {
                        plugin.send(player, "invalid-number");
                        plugin.playSound(player, "error");
                        return true;
                    }
                } else {
                    n = HomeActions.firstFreeSlot(plugin, player);
                    if (n == 0) {
                        if (unlocked == 1) {
                            n = 1;
                        } else {
                            plugin.send(player, "no-free-slot");
                            plugin.playSound(player, "error");
                            return true;
                        }
                    }
                }
                HomeActions.set(plugin, player, n);
            }
            case "delhome" -> {
                if (args.length != 1) {
                    plugin.send(player, "usage-delhome");
                    return true;
                }
                int n = parseNumber(args[0]);
                if (n < 0) {
                    plugin.send(player, "invalid-number");
                    plugin.playSound(player, "error");
                    return true;
                }
                HomeActions.delete(plugin, player, n);
            }
            case "spawn" -> {
                Location loc = plugin.spawn().get();
                if (loc == null) {
                    plugin.send(player, "world-missing");
                    plugin.playSound(player, "error");
                    return true;
                }
                plugin.teleports().start(player, loc, false,
                        plugin.getConfig().getString("messages.label-spawn", "Spawn"),
                        plugin.intAt("spawn.countdown-seconds", 5, 0, 60));
            }
            case "setspawn" -> {
                Location loc = player.getLocation();
                if (plugin.spawn().set(loc)) {
                    plugin.send(player, "spawn-set",
                            "x", String.valueOf(loc.getBlockX()),
                            "y", String.valueOf(loc.getBlockY()),
                            "z", String.valueOf(loc.getBlockZ()),
                            "world", loc.getWorld() == null ? "?" : loc.getWorld().getName());
                    plugin.playSound(player, "home-set");
                } else {
                    plugin.send(player, "save-failed");
                    plugin.playSound(player, "error");
                }
            }
            case "warp" -> {
                if (args.length == 0) {
                    WarpGui.open(plugin, player);
                } else if (args.length == 1) {
                    WarpActions.teleport(plugin, player, args[0]);
                } else {
                    plugin.send(player, "usage-warp");
                }
            }
            case "setwarp" -> {
                if (args.length != 1) {
                    plugin.send(player, "usage-setwarp");
                    return true;
                }
                String warpName = args[0];
                if (!WarpManager.validName(warpName)) {
                    plugin.send(player, "invalid-warp-name");
                    plugin.playSound(player, "error");
                    return true;
                }
                boolean existed = plugin.warps().get(warpName) != null;
                if (plugin.warps().set(warpName, player.getLocation())) {
                    plugin.send(player, existed ? "warp-moved" : "warp-set", "name", warpName);
                    plugin.playSound(player, "home-set");
                } else {
                    plugin.send(player, "save-failed");
                    plugin.playSound(player, "error");
                }
            }
            case "delwarp" -> {
                if (args.length != 1) {
                    plugin.send(player, "usage-delwarp");
                    return true;
                }
                WarpManager.Warp warp = plugin.warps().get(args[0]);
                if (warp == null) {
                    plugin.send(player, "warp-not-found", "name", args[0]);
                    plugin.playSound(player, "error");
                    return true;
                }
                if (plugin.warps().delete(args[0])) {
                    plugin.send(player, "warp-deleted", "name", warp.name());
                    plugin.playSound(player, "home-deleted");
                } else {
                    plugin.send(player, "save-failed");
                    plugin.playSound(player, "error");
                }
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length != 1) {
            return List.of();
        }
        String typed = args[0].toLowerCase(Locale.ROOT);
        List<String> options = new ArrayList<>();
        switch (command.getName().toLowerCase(Locale.ROOT)) {
            case "home", "sethome", "delhome" -> {
                if (sender instanceof Player player) {
                    int unlocked = plugin.homes().unlocked(player);
                    for (int i = 1; i <= unlocked; i++) {
                        options.add(String.valueOf(i));
                    }
                }
            }
            case "warp", "setwarp", "delwarp" -> options.addAll(plugin.warps().names());
            case "churiess" -> {
                if (sender.hasPermission("churiessentials.admin")) {
                    options.add("reload");
                    options.add("importwarps");
                }
            }
            default -> {
                return List.of();
            }
        }
        options.removeIf(o -> !o.toLowerCase(Locale.ROOT).startsWith(typed));
        return options;
    }
}
