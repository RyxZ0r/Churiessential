package com.churiessentials;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;

import java.util.EnumSet;
import java.util.Set;

public final class SafeLocations {

    private static final Set<Material> BODY_HAZARDS = EnumSet.of(
            Material.LAVA, Material.FIRE, Material.SOUL_FIRE, Material.COBWEB,
            Material.SWEET_BERRY_BUSH, Material.POWDER_SNOW, Material.WITHER_ROSE,
            Material.NETHER_PORTAL, Material.END_PORTAL, Material.END_GATEWAY);

    private static final Set<Material> GROUND_HAZARDS = EnumSet.of(
            Material.MAGMA_BLOCK, Material.CAMPFIRE, Material.SOUL_CAMPFIRE,
            Material.CACTUS, Material.LAVA, Material.FIRE, Material.SOUL_FIRE);

    private SafeLocations() {
    }

    /** The spot itself if safe, otherwise the nearest safe spot in the search box, or null. */
    public static Location find(Location base, int radius, int vertical) {
        World world = base.getWorld();
        if (world == null) {
            return null;
        }
        int bx = base.getBlockX();
        int by = base.getBlockY();
        int bz = base.getBlockZ();

        if (isSafe(world, bx, by, bz)) {
            return base.clone();
        }

        int bestDist = Integer.MAX_VALUE;
        int bestX = 0;
        int bestY = 0;
        int bestZ = 0;
        boolean found = false;

        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                for (int dy = -vertical; dy <= vertical; dy++) {
                    if (dx == 0 && dy == 0 && dz == 0) {
                        continue;
                    }
                    int dist = dx * dx + dz * dz + dy * dy;
                    if (dist >= bestDist) {
                        continue;
                    }
                    if (isSafe(world, bx + dx, by + dy, bz + dz)) {
                        bestDist = dist;
                        bestX = bx + dx;
                        bestY = by + dy;
                        bestZ = bz + dz;
                        found = true;
                    }
                }
            }
        }
        if (!found) {
            return null;
        }
        return new Location(world, bestX + 0.5, bestY, bestZ + 0.5, base.getYaw(), base.getPitch());
    }

    public static boolean isSafe(World world, int x, int y, int z) {
        if (y <= world.getMinHeight() || y + 1 >= world.getMaxHeight()) {
            return false;
        }
        if (!world.getWorldBorder().isInside(new Location(world, x + 0.5, y, z + 0.5))) {
            return false;
        }
        Block feet = world.getBlockAt(x, y, z);
        Block head = world.getBlockAt(x, y + 1, z);
        Block ground = world.getBlockAt(x, y - 1, z);
        return bodyOk(feet) && bodyOk(head) && groundOk(ground);
    }

    private static boolean bodyOk(Block block) {
        return block.isPassable() && !BODY_HAZARDS.contains(block.getType());
    }

    private static boolean groundOk(Block block) {
        Material type = block.getType();
        if (GROUND_HAZARDS.contains(type)) {
            return false;
        }
        if (type == Material.WATER) {
            return true;
        }
        return !block.isPassable();
    }
}
