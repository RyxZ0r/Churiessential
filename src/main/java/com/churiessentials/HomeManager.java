package com.churiessentials;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Homes live in plugins/ChuriEssentials/homes/<uuid>.yml. Main thread only. */
public final class HomeManager {

    public static final int MAX = 6;

    public record Home(String world, double x, double y, double z, float yaw, float pitch) {
        /** Null when the world is not loaded. */
        public Location toLocation() {
            World w = Bukkit.getWorld(world);
            return w == null ? null : new Location(w, x, y, z, yaw, pitch);
        }
    }

    private final ChuriEssentials plugin;
    private final File folder;
    private final Map<UUID, Home[]> cache = new HashMap<>();

    public HomeManager(ChuriEssentials plugin) {
        this.plugin = plugin;
        this.folder = new File(plugin.getDataFolder(), "homes");
    }

    /** How many home slots the player has: the highest churiessentials.homes.N they hold (1-6). */
    public int unlocked(Player player) {
        for (int i = MAX; i >= 1; i--) {
            if (player.hasPermission("churiessentials.homes." + i)) {
                return i;
            }
        }
        return 0;
    }

    /** Array of MAX entries, index 0 = home 1. An entry is null when not set. */
    public Home[] get(UUID id) {
        Home[] data = cache.get(id);
        if (data == null) {
            data = read(id);
            cache.put(id, data);
        }
        return data;
    }

    public void evict(UUID id) {
        cache.remove(id);
    }

    public boolean set(UUID id, int slot, Location loc) {
        if (slot < 1 || slot > MAX || loc.getWorld() == null) {
            return false;
        }
        Home[] data = get(id);
        Home old = data[slot - 1];
        data[slot - 1] = new Home(loc.getWorld().getName(), loc.getX(), loc.getY(), loc.getZ(), loc.getYaw(), loc.getPitch());
        if (!save(id, data)) {
            data[slot - 1] = old;
            return false;
        }
        return true;
    }

    public boolean delete(UUID id, int slot) {
        if (slot < 1 || slot > MAX) {
            return false;
        }
        Home[] data = get(id);
        Home old = data[slot - 1];
        data[slot - 1] = null;
        if (!save(id, data)) {
            data[slot - 1] = old;
            return false;
        }
        return true;
    }

    private File file(UUID id) {
        return new File(folder, id + ".yml");
    }

    private Home[] read(UUID id) {
        Home[] data = new Home[MAX];
        File file = file(id);
        if (!file.exists()) {
            return data;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.load(file);
        } catch (IOException | InvalidConfigurationException ex) {
            // Never overwrite a file we could not read: move it aside so nothing is lost.
            File bad = new File(folder, id + ".yml.corrupt-" + System.currentTimeMillis());
            if (file.renameTo(bad)) {
                plugin.getLogger().severe("Could not read " + file.getName() + ", moved to " + bad.getName() + ": " + ex.getMessage());
            } else {
                plugin.getLogger().severe("Could not read " + file.getName() + " and could not move it: " + ex.getMessage());
            }
            return data;
        }
        for (int i = 1; i <= MAX; i++) {
            ConfigurationSection s = yaml.getConfigurationSection("homes." + i);
            if (s == null) {
                continue;
            }
            String world = s.getString("world");
            if (world == null || world.isEmpty()) {
                continue;
            }
            data[i - 1] = new Home(world, s.getDouble("x"), s.getDouble("y"), s.getDouble("z"),
                    (float) s.getDouble("yaw"), (float) s.getDouble("pitch"));
        }
        return data;
    }

    private boolean save(UUID id, Home[] data) {
        YamlConfiguration yaml = new YamlConfiguration();
        for (int i = 0; i < MAX; i++) {
            Home h = data[i];
            if (h == null) {
                continue;
            }
            String base = "homes." + (i + 1) + ".";
            yaml.set(base + "world", h.world());
            yaml.set(base + "x", h.x());
            yaml.set(base + "y", h.y());
            yaml.set(base + "z", h.z());
            yaml.set(base + "yaw", (double) h.yaw());
            yaml.set(base + "pitch", (double) h.pitch());
        }
        File target = file(id);
        File tmp = new File(folder, id + ".yml.tmp");
        try {
            if (!folder.exists() && !folder.mkdirs()) {
                throw new IOException("could not create " + folder);
            }
            yaml.save(tmp);
            Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (IOException ex) {
            plugin.getLogger().severe("Could not save homes for " + id + ": " + ex.getMessage());
            return false;
        }
    }
}
