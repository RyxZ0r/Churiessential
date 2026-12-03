package com.churiessentials;

import org.bukkit.Location;
import org.bukkit.entity.Player;

public final class WarpActions {

    private WarpActions() {
    }

    public static void teleport(ChuriEssentials plugin, Player player, String name) {
        WarpManager.Warp warp = plugin.warps().get(name);
        if (warp == null) {
            plugin.send(player, "warp-not-found", "name", name);
            plugin.playSound(player, "error");
            return;
        }
        Location loc = warp.toLocation();
        if (loc == null) {
            plugin.send(player, "world-missing");
            plugin.playSound(player, "error");
            return;
        }
        String place = plugin.getConfig().getString("messages.label-warp", "Warp") + " " + warp.name();
        plugin.teleports().start(player, loc,
                plugin.getConfig().getBoolean("warps.safe-teleport", true),
                place,
                plugin.intAt("warps.countdown-seconds", 5, 0, 60));
    }
}
