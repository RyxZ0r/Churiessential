package com.churiessentials;

import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.List;

/** Shared home logic used by both the commands and the menu. */
public final class HomeActions {

    private HomeActions() {
    }

    private static boolean unlockedOrComplain(ChuriEssentials plugin, Player player, int n) {
        if (n < 1 || n > HomeManager.MAX) {
            plugin.send(player, "invalid-number");
            plugin.playSound(player, "error");
            return false;
        }
        if (n > plugin.homes().unlocked(player)) {
            plugin.send(player, "home-locked", "number", String.valueOf(n));
            plugin.playSound(player, "error");
            return false;
        }
        return true;
    }

    /** Returns true when the home was set. */
    public static boolean set(ChuriEssentials plugin, Player player, int n) {
        if (!unlockedOrComplain(plugin, player, n)) {
            return false;
        }
        Location loc = player.getLocation();
        if (loc.getWorld() == null) {
            return false;
        }
        List<String> blocked = plugin.getConfig().getStringList("homes.blocked-worlds");
        for (String name : blocked) {
            if (name.equalsIgnoreCase(loc.getWorld().getName())) {
                plugin.send(player, "home-blocked-world");
                plugin.playSound(player, "error");
                return false;
            }
        }
        if (!plugin.homes().set(player.getUniqueId(), n, loc)) {
            plugin.send(player, "save-failed");
            plugin.playSound(player, "error");
            return false;
        }
        plugin.send(player, "home-set", "number", String.valueOf(n),
                "x", String.valueOf(loc.getBlockX()),
                "y", String.valueOf(loc.getBlockY()),
                "z", String.valueOf(loc.getBlockZ()));
        plugin.playSound(player, "home-set");
        return true;
    }

    /** Returns true when the home was deleted. */
    public static boolean delete(ChuriEssentials plugin, Player player, int n) {
        if (n < 1 || n > HomeManager.MAX) {
            plugin.send(player, "invalid-number");
            plugin.playSound(player, "error");
            return false;
        }
        if (plugin.homes().get(player.getUniqueId())[n - 1] == null) {
            plugin.send(player, "home-not-set", "number", String.valueOf(n));
            plugin.playSound(player, "error");
            return false;
        }
        if (!plugin.homes().delete(player.getUniqueId(), n)) {
            plugin.send(player, "save-failed");
            plugin.playSound(player, "error");
            return false;
        }
        plugin.send(player, "home-deleted", "number", String.valueOf(n));
        plugin.playSound(player, "home-deleted");
        return true;
    }

    public static void teleport(ChuriEssentials plugin, Player player, int n) {
        if (!unlockedOrComplain(plugin, player, n)) {
            return;
        }
        HomeManager.Home home = plugin.homes().get(player.getUniqueId())[n - 1];
        if (home == null) {
            plugin.send(player, "home-not-set", "number", String.valueOf(n));
            plugin.playSound(player, "error");
            return;
        }
        Location loc = home.toLocation();
        if (loc == null) {
            plugin.send(player, "world-missing");
            plugin.playSound(player, "error");
            return;
        }
        plugin.teleports().start(player, loc,
                plugin.getConfig().getBoolean("homes.safe-teleport", true),
                "Home " + n,
                plugin.intAt("homes.countdown-seconds", 3, 0, 60));
    }

    /** First free unlocked slot, or 0 when none is free. */
    public static int firstFreeSlot(ChuriEssentials plugin, Player player) {
        int unlocked = plugin.homes().unlocked(player);
        HomeManager.Home[] data = plugin.homes().get(player.getUniqueId());
        for (int i = 1; i <= unlocked; i++) {
            if (data[i - 1] == null) {
                return i;
            }
        }
        return 0;
    }

}
