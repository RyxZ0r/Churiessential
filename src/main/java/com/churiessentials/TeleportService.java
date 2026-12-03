package com.churiessentials;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Countdown teleports (cancel on move / damage / quit). Main thread only. */
public final class TeleportService {

    private final class Warmup implements Runnable {
        final UUID id;
        final Location dest;
        final boolean safe;
        final String place;
        final World startWorld;
        final int bx;
        final int by;
        final int bz;
        final int total;
        int elapsed;
        boolean finishing;
        BukkitTask task;

        Warmup(Player player, Location dest, boolean safe, String place, int totalTicks) {
            this.id = player.getUniqueId();
            this.dest = dest;
            this.safe = safe;
            this.place = place;
            Location loc = player.getLocation();
            this.startWorld = loc.getWorld();
            this.bx = loc.getBlockX();
            this.by = loc.getBlockY();
            this.bz = loc.getBlockZ();
            this.total = totalTicks;
        }

        void stopTask() {
            if (task != null) {
                task.cancel();
                task = null;
            }
        }

        @Override
        public void run() {
            if (warmups.get(id) != this || finishing) {
                stopTask();
                return;
            }
            Player player = Bukkit.getPlayer(id);
            if (player == null || !player.isOnline()) {
                warmups.remove(id);
                stopTask();
                return;
            }
            if (player.isDead()) {
                cancelNow(player, null);
                return;
            }
            Location now = player.getLocation();
            if (now.getWorld() == null || !now.getWorld().equals(startWorld)
                    || now.getBlockX() != bx || now.getBlockY() != by || now.getBlockZ() != bz) {
                cancelNow(player, "cancelled-moved");
                return;
            }
            if (elapsed >= total) {
                finish(player);
                return;
            }
            int filled = Math.min(10, elapsed * 10 / total);
            int secondsLeft = (total - elapsed + 19) / 20;
            player.sendActionBar(plugin.component("countdown-actionbar",
                    "bar_full", "\u25B0".repeat(filled),
                    "bar_empty", "\u25B1".repeat(10 - filled),
                    "seconds", String.valueOf(secondsLeft)));
            if (elapsed % 20 == 0) {
                plugin.title(player, "countdown", 0, 1100, 100,
                        "seconds", String.valueOf(secondsLeft), "place", place);
                plugin.playSound(player, "countdown-tick");
            }
            elapsed += 5;
        }

        void finish(Player player) {
            finishing = true;
            stopTask();
            player.sendActionBar(Component.empty());
            player.clearTitle();
            World world = dest.getWorld();
            if (world == null) {
                warmups.remove(id);
                plugin.send(player, "world-missing");
                return;
            }
            // Load the destination chunk first, then do everything on the main thread.
            world.getChunkAtAsync(dest)
                    .thenAccept(chunk -> Bukkit.getScheduler().runTask(plugin, () -> complete(this)))
                    .exceptionally(ex -> {
                        Bukkit.getScheduler().runTask(plugin, () -> failLoad(this));
                        return null;
                    });
        }
    }

    private final ChuriEssentials plugin;
    private final Map<UUID, Warmup> warmups = new HashMap<>();

    public TeleportService(ChuriEssentials plugin) {
        this.plugin = plugin;
    }

    /**
     * Starts a teleport. seconds = 0 (or the bypass permission) means instant.
     * safe = move to the nearest safe spot if the destination is blocked.
     */
    public void start(Player player, Location dest, boolean safe, String place, int seconds) {
        UUID id = player.getUniqueId();
        if (warmups.containsKey(id)) {
            plugin.send(player, "already-teleporting");
            plugin.playSound(player, "error");
            return;
        }
        if (dest.getWorld() == null) {
            plugin.send(player, "world-missing");
            plugin.playSound(player, "error");
            return;
        }
        boolean instant = seconds <= 0 || player.hasPermission("churiessentials.bypass.countdown");
        Warmup warmup = new Warmup(player, dest.clone(), safe, place, instant ? 0 : seconds * 20);
        warmups.put(id, warmup);
        if (instant) {
            warmup.finish(player);
            return;
        }
        warmup.task = Bukkit.getScheduler().runTaskTimer(plugin, warmup, 0L, 5L);
        plugin.send(player, "countdown-start", "seconds", String.valueOf(seconds), "place", place);
    }

    private void complete(Warmup warmup) {
        if (warmups.get(warmup.id) != warmup) {
            return;
        }
        warmups.remove(warmup.id);
        Player player = Bukkit.getPlayer(warmup.id);
        if (player == null || !player.isOnline() || player.isDead()) {
            return;
        }
        Location target = warmup.dest;
        if (warmup.safe) {
            target = SafeLocations.find(warmup.dest,
                    plugin.intAt("teleport.safe-radius", 3, 0, 10),
                    plugin.intAt("teleport.safe-vertical", 4, 0, 10));
            if (target == null) {
                plugin.send(player, "unsafe", "place", warmup.place);
                plugin.playSound(player, "error");
                return;
            }
        }
        if (player.teleport(target, PlayerTeleportEvent.TeleportCause.COMMAND)) {
            plugin.send(player, "teleported", "place", warmup.place);
            plugin.title(player, "teleported", 100, 1500, 300, "place", warmup.place);
            plugin.playSound(player, "teleport");
        } else {
            plugin.send(player, "teleport-failed");
            plugin.playSound(player, "error");
        }
    }

    private void failLoad(Warmup warmup) {
        if (warmups.get(warmup.id) != warmup) {
            return;
        }
        warmups.remove(warmup.id);
        Player player = Bukkit.getPlayer(warmup.id);
        if (player != null) {
            plugin.send(player, "teleport-failed");
            plugin.playSound(player, "error");
        }
    }

    /** Cancels a running countdown. messageKey may be null for a silent cancel. */
    private boolean cancelNow(Player player, String messageKey) {
        Warmup warmup = warmups.get(player.getUniqueId());
        if (warmup == null || warmup.finishing) {
            return false;
        }
        warmups.remove(player.getUniqueId());
        warmup.stopTask();
        player.sendActionBar(Component.empty());
        player.clearTitle();
        if (messageKey != null) {
            plugin.send(player, messageKey);
            plugin.playSound(player, "cancelled");
        }
        return true;
    }

    public void handleDamage(Player player) {
        if (plugin.getConfig().getBoolean("teleport.cancel-on-damage", true)) {
            cancelNow(player, "cancelled-damage");
        }
    }

    public void handleQuit(Player player) {
        Warmup warmup = warmups.remove(player.getUniqueId());
        if (warmup != null) {
            warmup.stopTask();
        }
    }

    public void shutdown() {
        for (Warmup w : new ArrayList<>(warmups.values())) {
            w.stopTask();
        }
        warmups.clear();
    }
}
