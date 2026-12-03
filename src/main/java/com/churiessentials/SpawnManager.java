package com.churiessentials;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.List;

/** The spawn point lives in plugins/ChuriEssentials/spawn.yml. */
public final class SpawnManager {

    private final ChuriEssentials plugin;
    private final File file;
    private String world;
    private double x;
    private double y;
    private double z;
    private float yaw;
    private float pitch;
    private boolean set;

    public SpawnManager(ChuriEssentials plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "spawn.yml");
        load();
    }

    private void load() {
        if (!file.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        String w = yaml.getString("world");
        if (w == null || w.isEmpty()) {
            plugin.getLogger().warning("spawn.yml has no world. Use /setspawn again.");
            return;
        }
        this.world = w;
        this.x = yaml.getDouble("x");
        this.y = yaml.getDouble("y");
        this.z = yaml.getDouble("z");
        this.yaw = (float) yaml.getDouble("yaw");
        this.pitch = (float) yaml.getDouble("pitch");
        this.set = true;
    }

    /**
     * The spawn to teleport to. If /setspawn was never used, the main world's spawn is used.
     * Returns null when a saved spawn points to a world that is not loaded.
     */
    public Location get() {
        if (set) {
            World w = Bukkit.getWorld(world);
            return w == null ? null : new Location(w, x, y, z, yaw, pitch);
        }
        List<World> worlds = Bukkit.getWorlds();
        if (worlds.isEmpty()) {
            return null;
        }
        return worlds.get(0).getSpawnLocation().add(0.5, 0, 0.5);
    }

    public boolean set(Location loc) {
        if (loc.getWorld() == null) {
            return false;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("world", loc.getWorld().getName());
        yaml.set("x", loc.getX());
        yaml.set("y", loc.getY());
        yaml.set("z", loc.getZ());
        yaml.set("yaw", (double) loc.getYaw());
        yaml.set("pitch", (double) loc.getPitch());
        File tmp = new File(plugin.getDataFolder(), "spawn.yml.tmp");
        try {
            if (!plugin.getDataFolder().exists() && !plugin.getDataFolder().mkdirs()) {
                throw new IOException("could not create data folder");
            }
            yaml.save(tmp);
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            plugin.getLogger().severe("Could not save spawn.yml: " + ex.getMessage());
            return false;
        }
        this.world = loc.getWorld().getName();
        this.x = loc.getX();
        this.y = loc.getY();
        this.z = loc.getZ();
        this.yaw = loc.getYaw();
        this.pitch = loc.getPitch();
        this.set = true;
        return true;
    }
}
