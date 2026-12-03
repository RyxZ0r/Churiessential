package com.churiessentials;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.time.Duration;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

public final class ChuriEssentials extends JavaPlugin {

    private static final int CONFIG_VERSION = 2;
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final String[] COMMANDS = {
            "home", "sethome", "delhome", "spawn", "setspawn", "warp", "setwarp", "delwarp", "churiess"
    };

    private final Set<String> warnedSounds = new HashSet<>();
    private HomeManager homes;
    private SpawnManager spawn;
    private WarpManager warps;
    private TeleportService teleports;

    @Override
    public void onEnable() {
        migrateConfig();
        saveDefaultConfig();
        reloadConfig();

        homes = new HomeManager(this);
        spawn = new SpawnManager(this);
        warps = new WarpManager(this);
        teleports = new TeleportService(this);

        EssCommands commands = new EssCommands(this);
        for (String name : COMMANDS) {
            PluginCommand cmd = getCommand(name);
            if (cmd == null) {
                getLogger().severe("Command missing from plugin.yml: " + name);
                continue;
            }
            cmd.setExecutor(commands);
            cmd.setTabCompleter(commands);
        }
        getServer().getPluginManager().registerEvents(new EssListener(this), this);
        getLogger().info("ChuriEssentials enabled.");
    }

    @Override
    public void onDisable() {
        if (teleports != null) {
            teleports.shutdown();
        }
        for (Player p : Bukkit.getOnlinePlayers()) {
            var holder = p.getOpenInventory().getTopInventory().getHolder();
            if (holder instanceof HomeGui.Holder || holder instanceof WarpGui.Holder) {
                p.closeInventory();
            }
        }
    }

    public HomeManager homes() {
        return homes;
    }

    public SpawnManager spawn() {
        return spawn;
    }

    public WarpManager warps() {
        return warps;
    }

    public TeleportService teleports() {
        return teleports;
    }

    private void migrateConfig() {
        File file = new File(getDataFolder(), "config.yml");
        if (!file.exists()) {
            return;
        }
        YamlConfiguration current = YamlConfiguration.loadConfiguration(file);
        if (current.getInt("config-version", 0) >= CONFIG_VERSION) {
            return;
        }
        File backup = new File(getDataFolder(), "config-old.yml");
        if (backup.exists() && !backup.delete()) {
            getLogger().severe("Could not remove old config-old.yml. Delete config.yml by hand to get the new config.");
            return;
        }
        if (file.renameTo(backup)) {
            getLogger().warning("Your config.yml was outdated. It was saved as config-old.yml and a new config.yml was created.");
        } else {
            getLogger().severe("Could not replace the outdated config.yml. Delete it by hand to get the new config.");
        }
    }

    public void reloadAll() {
        reloadConfig();
    }

    /** Reads an int from the config and clamps it between min and max. */
    public int intAt(String path, int def, int min, int max) {
        return Math.max(min, Math.min(max, getConfig().getInt(path, def)));
    }

    // ------------------------------------------------------------------ text

    public String raw(String key) {
        String s = getConfig().getString("messages." + key);
        return s == null ? "<red>Missing message: " + key : s;
    }

    /** Parses MiniMessage text. Pairs are placeholder name, value (values are never parsed as tags). */
    public Component parse(String text, String... pairs) {
        TagResolver.Builder builder = TagResolver.builder();
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            builder.resolver(Placeholder.unparsed(pairs[i], pairs[i + 1]));
        }
        return MM.deserialize(text, builder.build());
    }

    public Component component(String key, String... pairs) {
        return parse(raw(key), pairs);
    }

    public Component prefix() {
        return parse(getConfig().getString("messages.prefix", ""));
    }

    public void send(CommandSender to, String key, String... pairs) {
        if (to == null) {
            return;
        }
        String text = raw(key);
        if (text.isEmpty()) {
            return;
        }
        to.sendMessage(prefix().append(parse(text, pairs)));
    }

    // ------------------------------------------------------------------ titles and sounds

    public void title(Player player, String key, long fadeInMs, long stayMs, long fadeOutMs, String... pairs) {
        if (player == null || !getConfig().getBoolean("titles.enabled", true)) {
            return;
        }
        String title = getConfig().getString("titles." + key + ".title", "");
        String subtitle = getConfig().getString("titles." + key + ".subtitle", "");
        if (title.isEmpty() && subtitle.isEmpty()) {
            return;
        }
        player.showTitle(Title.title(parse(title, pairs), parse(subtitle, pairs),
                Title.Times.times(Duration.ofMillis(fadeInMs), Duration.ofMillis(stayMs), Duration.ofMillis(fadeOutMs))));
    }

    public void playSound(Player player, String name) {
        if (player == null || !getConfig().getBoolean("sounds.enabled", true)) {
            return;
        }
        ConfigurationSection section = getConfig().getConfigurationSection("sounds." + name);
        if (section == null) {
            return;
        }
        String id = section.getString("sound", "");
        if (id.isEmpty() || id.equalsIgnoreCase("none")) {
            return;
        }
        float volume = (float) section.getDouble("volume", 1.0);
        float pitch = (float) section.getDouble("pitch", 1.0);
        try {
            player.playSound(Sound.sound(Key.key(id.toLowerCase(Locale.ROOT)), Sound.Source.MASTER, volume, pitch));
        } catch (RuntimeException ex) {
            if (warnedSounds.add(name)) {
                getLogger().warning("Invalid sound '" + id + "' for sounds." + name + " in config.yml");
            }
        }
    }
}
