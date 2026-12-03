package com.churiessentials;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** 54-slot warps menu with pages. */
public final class WarpGui {

    private static final int[] SLOTS = buildSlots();
    private static final int PREV_SLOT = 48;
    private static final int INFO_SLOT = 49;
    private static final int NEXT_SLOT = 50;

    private WarpGui() {
    }

    private static int[] buildSlots() {
        int[] slots = new int[28];
        int i = 0;
        for (int row = 1; row <= 4; row++) {
            for (int col = 1; col <= 7; col++) {
                slots[i++] = row * 9 + col;
            }
        }
        return slots;
    }

    public static final class Holder implements InventoryHolder {
        private final UUID owner;
        private Inventory inventory;
        int page;
        boolean closing;
        final List<String> shown = new ArrayList<>();

        Holder(UUID owner) {
            this.owner = owner;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    public static void open(ChuriEssentials plugin, Player player) {
        if (plugin.warps().all().isEmpty()) {
            plugin.send(player, "no-warps");
            plugin.playSound(player, "error");
            return;
        }
        Holder holder = new Holder(player.getUniqueId());
        Component title = plugin.parse(plugin.getConfig().getString("warps-gui.title", "<dark_gray>Warps"));
        Inventory inv = Bukkit.createInventory(holder, 54, title);
        holder.inventory = inv;
        populate(plugin, holder, inv);
        player.openInventory(inv);
        plugin.playSound(player, "gui-open");
    }

    private static int pageCount(ChuriEssentials plugin) {
        int total = plugin.warps().all().size();
        return Math.max(1, (total + SLOTS.length - 1) / SLOTS.length);
    }

    private static void populate(ChuriEssentials plugin, Holder holder, Inventory inv) {
        List<WarpManager.Warp> all = plugin.warps().all();
        int pages = Math.max(1, (all.size() + SLOTS.length - 1) / SLOTS.length);
        holder.page = Math.max(0, Math.min(holder.page, pages - 1));

        Material filler = HomeGui.material(plugin.getConfig().getString("gui.filler"), Material.BLACK_STAINED_GLASS_PANE);
        for (int i = 0; i < 54; i++) {
            inv.setItem(i, HomeGui.pane(filler));
        }
        List<String> border = plugin.getConfig().getStringList("gui.border");
        for (int i = 0; i < 9; i++) {
            Material m = i < border.size() ? HomeGui.material(border.get(i), filler) : filler;
            inv.setItem(i, HomeGui.pane(m));
            inv.setItem(45 + i, HomeGui.pane(m));
        }

        holder.shown.clear();
        int start = holder.page * SLOTS.length;
        for (int i = 0; i < SLOTS.length && start + i < all.size(); i++) {
            WarpManager.Warp warp = all.get(start + i);
            holder.shown.add(warp.name());
            inv.setItem(SLOTS[i], warpItem(plugin, warp));
        }

        if (holder.page > 0) {
            inv.setItem(PREV_SLOT, HomeGui.item(plugin, Material.ARROW, "warps-gui.prev-name", "warps-gui.prev-lore",
                    "page", String.valueOf(holder.page)));
        }
        if (holder.page < pages - 1) {
            inv.setItem(NEXT_SLOT, HomeGui.item(plugin, Material.ARROW, "warps-gui.next-name", "warps-gui.next-lore",
                    "page", String.valueOf(holder.page + 2)));
        }
        inv.setItem(INFO_SLOT, HomeGui.item(plugin,
                HomeGui.material(plugin.getConfig().getString("warps-gui.info-material"), Material.COMPASS),
                "warps-gui.info-name", "warps-gui.info-lore",
                "count", String.valueOf(all.size()),
                "page", String.valueOf(holder.page + 1),
                "pages", String.valueOf(pages)));
    }

    private static ItemStack warpItem(ChuriEssentials plugin, WarpManager.Warp warp) {
        World world = Bukkit.getWorld(warp.world());
        Material material;
        if (world == null) {
            material = HomeGui.material(plugin.getConfig().getString("warps-gui.missing-material"), Material.BARRIER);
        } else if (world.getEnvironment() == World.Environment.NETHER) {
            material = HomeGui.material(plugin.getConfig().getString("warps-gui.nether-material"), Material.NETHERRACK);
        } else if (world.getEnvironment() == World.Environment.THE_END) {
            material = HomeGui.material(plugin.getConfig().getString("warps-gui.end-material"), Material.END_STONE);
        } else {
            material = HomeGui.material(plugin.getConfig().getString("warps-gui.overworld-material"), Material.GRASS_BLOCK);
        }
        return HomeGui.item(plugin, material, "warps-gui.warp-name", "warps-gui.warp-lore",
                "name", warp.name(),
                "world", warp.world(),
                "x", String.valueOf((int) Math.floor(warp.x())),
                "y", String.valueOf((int) Math.floor(warp.y())),
                "z", String.valueOf((int) Math.floor(warp.z())));
    }

    /** Handles a click inside the menu. Only left/right/shift clicks reach this method. */
    public static void handleClick(ChuriEssentials plugin, Player player, Holder holder, int slot) {
        if (holder.closing || !holder.owner.equals(player.getUniqueId())) {
            return;
        }
        Inventory inv = holder.getInventory();

        if (slot == PREV_SLOT) {
            if (holder.page > 0) {
                holder.page--;
                populate(plugin, holder, inv);
                plugin.playSound(player, "gui-click");
            }
            return;
        }
        if (slot == NEXT_SLOT) {
            if (holder.page < pageCount(plugin) - 1) {
                holder.page++;
                populate(plugin, holder, inv);
                plugin.playSound(player, "gui-click");
            }
            return;
        }
        int index = -1;
        for (int i = 0; i < SLOTS.length; i++) {
            if (SLOTS[i] == slot) {
                index = i;
                break;
            }
        }
        if (index < 0 || index >= holder.shown.size()) {
            return;
        }
        String name = holder.shown.get(index);
        // Close the menu on the next tick so this click event finishes first.
        holder.closing = true;
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            if (player.getOpenInventory().getTopInventory().getHolder() == holder) {
                player.closeInventory();
            }
            WarpActions.teleport(plugin, player, name);
        });
    }
}
