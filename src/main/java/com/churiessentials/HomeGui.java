package com.churiessentials;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class HomeGui {

    private static final int[] HOME_SLOTS = {10, 11, 12, 14, 15, 16};
    private static final int INFO_SLOT = 13;

    private HomeGui() {
    }

    public static final class Holder implements InventoryHolder {
        private final UUID owner;
        private Inventory inventory;
        boolean closing;

        Holder(UUID owner) {
            this.owner = owner;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    public static void open(ChuriEssentials plugin, Player player) {
        Holder holder = new Holder(player.getUniqueId());
        Component title = plugin.parse(plugin.getConfig().getString("gui.title", "<dark_gray>Homes"));
        Inventory inv = Bukkit.createInventory(holder, 27, title);
        holder.inventory = inv;
        populate(plugin, player, inv);
        player.openInventory(inv);
        plugin.playSound(player, "gui-open");
    }

    private static void populate(ChuriEssentials plugin, Player player, Inventory inv) {
        Material filler = material(plugin.getConfig().getString("gui.filler"), Material.BLACK_STAINED_GLASS_PANE);
        for (int i = 0; i < 27; i++) {
            inv.setItem(i, pane(filler));
        }
        List<String> border = plugin.getConfig().getStringList("gui.border");
        for (int i = 0; i < 9; i++) {
            Material m = i < border.size() ? material(border.get(i), filler) : filler;
            inv.setItem(i, pane(m));
            inv.setItem(18 + i, pane(m));
        }

        int unlocked = plugin.homes().unlocked(player);
        HomeManager.Home[] data = plugin.homes().get(player.getUniqueId());
        List<String> materials = plugin.getConfig().getStringList("gui.home-materials");
        Material emptyMaterial = material(plugin.getConfig().getString("gui.empty-material"), Material.GRAY_STAINED_GLASS_PANE);
        Material lockedMaterial = material(plugin.getConfig().getString("gui.locked-material"), Material.RED_STAINED_GLASS_PANE);

        int used = 0;
        for (int i = 1; i <= HomeManager.MAX; i++) {
            String number = String.valueOf(i);
            HomeManager.Home home = data[i - 1];
            ItemStack item;
            if (i > unlocked) {
                item = item(plugin, lockedMaterial, "gui.locked-name", "gui.locked-lore", "number", number);
            } else if (home == null) {
                item = item(plugin, emptyMaterial, "gui.empty-name", "gui.empty-lore", "number", number);
            } else {
                used++;
                Material bed = material(i <= materials.size() ? materials.get(i - 1) : null, Material.RED_BED);
                item = item(plugin, bed, "gui.set-name", "gui.set-lore",
                        "number", number,
                        "world", home.world(),
                        "x", String.valueOf((int) Math.floor(home.x())),
                        "y", String.valueOf((int) Math.floor(home.y())),
                        "z", String.valueOf((int) Math.floor(home.z())));
            }
            inv.setItem(HOME_SLOTS[i - 1], item);
        }

        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        ItemMeta rawMeta = head.getItemMeta();
        if (rawMeta instanceof SkullMeta skull) {
            skull.setOwningPlayer(player);
            applyText(plugin, skull, "gui.info-name", "gui.info-lore",
                    "player", player.getName(),
                    "used", String.valueOf(used),
                    "total", String.valueOf(unlocked));
            head.setItemMeta(skull);
        }
        inv.setItem(INFO_SLOT, head);
    }

    /** Handles a click inside the menu. Only left/right/shift clicks reach this method. */
    public static void handleClick(ChuriEssentials plugin, Player player, Holder holder, int slot, ClickType click) {
        if (holder.closing || !holder.owner.equals(player.getUniqueId())) {
            return;
        }
        int index = -1;
        for (int i = 0; i < HOME_SLOTS.length; i++) {
            if (HOME_SLOTS[i] == slot) {
                index = i;
                break;
            }
        }
        if (index < 0) {
            return;
        }
        int n = index + 1;
        HomeManager homes = plugin.homes();

        if (n > homes.unlocked(player)) {
            plugin.send(player, "home-locked", "number", String.valueOf(n));
            plugin.playSound(player, "error");
            return;
        }
        HomeManager.Home home = homes.get(player.getUniqueId())[index];
        Inventory inv = holder.getInventory();

        if (home == null) {
            if (click == ClickType.LEFT || click == ClickType.RIGHT) {
                HomeActions.set(plugin, player, n);
                populate(plugin, player, inv);
            }
            return;
        }
        if (click == ClickType.SHIFT_RIGHT) {
            HomeActions.delete(plugin, player, n);
            populate(plugin, player, inv);
            return;
        }
        // Teleport. Close the menu on the next tick so this click event finishes first.
        holder.closing = true;
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            if (player.getOpenInventory().getTopInventory().getHolder() == holder) {
                player.closeInventory();
            }
            HomeActions.teleport(plugin, player, n);
        });
    }

    // ------------------------------------------------------------------ items

    static Material material(String name, Material fallback) {
        if (name == null) {
            return fallback;
        }
        Material m = Material.matchMaterial(name);
        return (m == null || !m.isItem()) ? fallback : m;
    }

    static ItemStack pane(Material material) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.text(" ").decoration(TextDecoration.ITALIC, false));
            stack.setItemMeta(meta);
        }
        return stack;
    }

    static ItemStack item(ChuriEssentials plugin, Material material, String nameKey, String loreKey, String... pairs) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            applyText(plugin, meta, nameKey, loreKey, pairs);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private static void applyText(ChuriEssentials plugin, ItemMeta meta, String nameKey, String loreKey, String... pairs) {
        meta.displayName(plugin.parse(plugin.getConfig().getString(nameKey, "<white>Home"), pairs)
                .decoration(TextDecoration.ITALIC, false));
        List<Component> lines = new ArrayList<>();
        for (String line : plugin.getConfig().getStringList(loreKey)) {
            lines.add(plugin.parse(line, pairs).decoration(TextDecoration.ITALIC, false));
        }
        meta.lore(lines.isEmpty() ? null : lines);
    }
}
