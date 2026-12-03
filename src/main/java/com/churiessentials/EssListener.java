package com.churiessentials;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public final class EssListener implements Listener {

    private final ChuriEssentials plugin;

    public EssListener(ChuriEssentials plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        plugin.teleports().handleQuit(player);
        plugin.homes().evict(player.getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player && event.getFinalDamage() > 0) {
            plugin.teleports().handleDamage(player);
        }
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        Inventory top = event.getView().getTopInventory();
        InventoryHolder holder = top.getHolder();
        boolean homeMenu = holder instanceof HomeGui.Holder;
        boolean warpMenu = holder instanceof WarpGui.Holder;
        if (!homeMenu && !warpMenu) {
            return;
        }
        // Nothing may ever be taken out of or put into these menus.
        event.setCancelled(true);

        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        Inventory clicked = event.getClickedInventory();
        if (clicked == null || !clicked.equals(top)) {
            return;
        }
        ClickType click = event.getClick();
        if (click != ClickType.LEFT && click != ClickType.RIGHT
                && click != ClickType.SHIFT_LEFT && click != ClickType.SHIFT_RIGHT) {
            return;
        }
        if (holder instanceof HomeGui.Holder homeHolder) {
            HomeGui.handleClick(plugin, player, homeHolder, event.getSlot(), click);
        } else if (holder instanceof WarpGui.Holder warpHolder) {
            WarpGui.handleClick(plugin, player, warpHolder, event.getSlot());
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        InventoryHolder holder = event.getView().getTopInventory().getHolder();
        if (holder instanceof HomeGui.Holder || holder instanceof WarpGui.Holder) {
            event.setCancelled(true);
        }
    }
}
