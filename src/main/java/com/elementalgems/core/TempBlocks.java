package com.elementalgems.core;

import com.elementalgems.fx.Sched;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Container;
import org.bukkit.block.TileState;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Leaves;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Real blocks that always restore themselves. Used only where collision actually matters. */
public final class TempBlocks {
    private TempBlocks() { }

    private record Pos(UUID world, int x, int y, int z) { }
    private record Entry(BlockState original, Material placed) { }

    private static final Map<Pos, Entry> MAP = new HashMap<>();
    private static final Set<Material> PROTECTED = Set.of(Material.BEDROCK, Material.BARRIER, Material.END_PORTAL, Material.END_PORTAL_FRAME,
        Material.END_GATEWAY, Material.NETHER_PORTAL, Material.STRUCTURE_BLOCK, Material.JIGSAW, Material.COMMAND_BLOCK,
        Material.REPEATING_COMMAND_BLOCK, Material.CHAIN_COMMAND_BLOCK, Material.SPAWNER, Material.OBSIDIAN, Material.CRYING_OBSIDIAN);

    private static Pos pos(Block b) { return new Pos(b.getWorld().getUID(), b.getX(), b.getY(), b.getZ()); }

    public static boolean isTemp(Block b) { return MAP.containsKey(pos(b)); }

    /** Places {@code mat} for {@code ticks}. Replaces air, plain solids and (optionally) water. Returns whether it happened. */
    public static boolean place(Player owner, Block b, Material mat, int ticks, boolean replaceWater) {
        Material cur = b.getType();
        if (PROTECTED.contains(cur) || cur == mat) return false;
        boolean water = cur == Material.WATER;
        if (!(cur.isAir() || cur.isSolid() || (replaceWater && water))) return false;
        if (cur.isSolid() && (b.getState() instanceof TileState || b.getState() instanceof Container || cur.isInteractable())) return false;
        if (!Protection.canEdit(owner, b.getLocation(), mat)) return false;
        Pos p = pos(b);
        Entry old = MAP.get(p);
        BlockState original = old == null ? b.getState() : old.original();
        MAP.put(p, new Entry(original, mat));
        b.setType(mat, false);
        BlockData data = b.getBlockData();
        if (data instanceof Leaves lv) { lv.setPersistent(true); b.setBlockData(lv, false); }
        Sched.later(ticks, () -> restore(b, mat));
        return true;
    }

    public static boolean place(Player owner, Block b, Material mat, int ticks) { return place(owner, b, mat, ticks, false); }

    private static void restore(Block b, Material expected) {
        Pos p = pos(b);
        Entry e = MAP.get(p);
        if (e == null || e.placed() != expected) return;
        if (b.getType() == expected) e.original().update(true, false);
        MAP.remove(p);
    }

    public static void restoreAll() {
        for (Map.Entry<Pos, Entry> en : new ArrayList<>(MAP.entrySet())) en.getValue().original().update(true, false);
        MAP.clear();
    }
}
