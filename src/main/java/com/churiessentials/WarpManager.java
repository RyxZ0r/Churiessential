package com.churiessentials;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TreeMap;
import java.util.UUID;

/** Warps live in plugins/ChuriEssentials/warps.yml. Names are case-insensitive. Main thread only. */
public final class WarpManager {

    public record Warp(String name, String world, double x, double y, double z, float yaw, float pitch) {
        /** Null when the world is not loaded. */
        public Location toLocation() {
            World w = Bukkit.getWorld(world);
            return w == null ? null : new Location(w, x, y, z, yaw, pitch);
        }
    }

    public record ImportResult(int imported, int skipped, boolean folderFound) {
    }

    private final ChuriEssentials plugin;
    private final File file;
    private final TreeMap<String, Warp> warps = new TreeMap<>();

    public WarpManager(ChuriEssentials plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "warps.yml");
        load();
    }

    public static boolean validName(String name) {
        return name != null && name.matches("[A-Za-z0-9_-]{1,24}");
    }

    private static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    public Warp get(String name) {
        return warps.get(key(name));
    }

    /** All warps sorted by name. */
    public List<Warp> all() {
        return new ArrayList<>(warps.values());
    }

    public List<String> names() {
        List<String> names = new ArrayList<>();
        for (Warp w : warps.values()) {
            names.add(w.name());
        }
        return names;
    }

    public boolean set(String name, Location loc) {
        if (!validName(name) || loc.getWorld() == null) {
            return false;
        }
        String k = key(name);
        Warp old = warps.get(k);
        warps.put(k, new Warp(name, loc.getWorld().getName(), loc.getX(), loc.getY(), loc.getZ(), loc.getYaw(), loc.getPitch()));
        if (!save()) {
            if (old == null) {
                warps.remove(k);
            } else {
                warps.put(k, old);
            }
            return false;
        }
        return true;
    }

    public boolean delete(String name) {
        String k = key(name);
        Warp old = warps.remove(k);
        if (old == null) {
            return false;
        }
        if (!save()) {
            warps.put(k, old);
            return false;
        }
        return true;
    }

    /** Copies warps from plugins/Essentials/warps. Existing warps with the same name are kept. */
    public ImportResult importEssentials() {
        File dir = new File(plugin.getDataFolder().getParentFile(), "Essentials" + File.separator + "warps");
        File[] files = dir.listFiles((d, n) -> n.toLowerCase(Locale.ROOT).endsWith(".yml"));
        if (files == null) {
            return new ImportResult(0, 0, false);
        }
        List<String> added = new ArrayList<>();
        int skipped = 0;
        for (File f : files) {
            YamlConfiguration y = YamlConfiguration.loadConfiguration(f);
            String base = f.getName().substring(0, f.getName().length() - 4);
            String name = y.getString("name", base).replace(' ', '_');
            String world = resolveWorld(y);
            if (!validName(name) || world == null || !y.contains("x") || !y.contains("y") || !y.contains("z")
                    || warps.containsKey(key(name))) {
                skipped++;
                continue;
            }
            warps.put(key(name), new Warp(name, world, y.getDouble("x"), y.getDouble("y"), y.getDouble("z"),
                    (float) y.getDouble("yaw"), (float) y.getDouble("pitch")));
            added.add(key(name));
        }
        if (!added.isEmpty() && !save()) {
            for (String k : added) {
                warps.remove(k);
            }
            return new ImportResult(0, files.length, true);
        }
        return new ImportResult(added.size(), skipped, true);
    }

    private String resolveWorld(YamlConfiguration y) {
        for (String path : new String[] {"world", "world-name"}) {
            String v = y.getString(path);
            if (v == null || v.isEmpty()) {
                continue;
            }
            World byName = Bukkit.getWorld(v);
            if (byName != null) {
                return byName.getName();
            }
            try {
                World byId = Bukkit.getWorld(UUID.fromString(v));
                if (byId != null) {
                    return byId.getName();
                }
            } catch (IllegalArgumentException ignored) {
                // not a UUID, try the next key
            }
        }
        return null;
    }

    private void load() {
        if (!file.exists()) {
            return;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.load(file);
        } catch (IOException | InvalidConfigurationException ex) {
            File bad = new File(plugin.getDataFolder(), "warps.yml.corrupt-" + System.currentTimeMillis());
            if (file.renameTo(bad)) {
                plugin.getLogger().severe("Could not read warps.yml, moved to " + bad.getName() + ": " + ex.getMessage());
            } else {
                plugin.getLogger().severe("Could not read warps.yml and could not move it: " + ex.getMessage());
            }
            return;
        }
        ConfigurationSection section = yaml.getConfigurationSection("warps");
        if (section == null) {
            return;
        }
        for (String k : section.getKeys(false)) {
            ConfigurationSection s = section.getConfigurationSection(k);
            if (s == null) {
                continue;
            }
            String world = s.getString("world");
            if (world == null || world.isEmpty()) {
                continue;
            }
            String name = s.getString("name", k);
            warps.put(key(name), new Warp(name, world, s.getDouble("x"), s.getDouble("y"), s.getDouble("z"),
                    (float) s.getDouble("yaw"), (float) s.getDouble("pitch")));
        }
    }

    private boolean save() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (Warp w : warps.values()) {
            String base = "warps." + key(w.name()) + ".";
            yaml.set(base + "name", w.name());
            yaml.set(base + "world", w.world());
            yaml.set(base + "x", w.x());
            yaml.set(base + "y", w.y());
            yaml.set(base + "z", w.z());
            yaml.set(base + "yaw", (double) w.yaw());
            yaml.set(base + "pitch", (double) w.pitch());
        }
        File tmp = new File(plugin.getDataFolder(), "warps.yml.tmp");
        try {
            if (!plugin.getDataFolder().exists() && !plugin.getDataFolder().mkdirs()) {
                throw new IOException("could not create data folder");
            }
            yaml.save(tmp);
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (IOException ex) {
            plugin.getLogger().severe("Could not save warps.yml: " + ex.getMessage());
            return false;
        }
    }
}
