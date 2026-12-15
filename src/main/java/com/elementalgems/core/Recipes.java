package com.elementalgems.core;

import org.bukkit.Material;

import java.util.List;
import java.util.Map;

/** Crafting recipes for utility items (same shapes as earlier versions). */
public final class Recipes {
    private Recipes() { }

    public record R(String id, GemItems.Utility utility, String[] shape, Map<Character, Material> ingredients) { }

    public static List<R> all() {
        return List.of(
            new R("upgrader", GemItems.Utility.UPGRADER, new String[]{"DAD", "AEA", "DAD"},
                Map.of('D', Material.DIAMOND, 'A', Material.AMETHYST_SHARD, 'E', Material.ENDER_EYE)),
            new R("energy_bottle", GemItems.Utility.ENERGY, new String[]{"GGG", "GBG", "GGG"},
                Map.of('G', Material.GLOWSTONE_DUST, 'B', Material.GLASS_BOTTLE)),
            new R("repair_kit", GemItems.Utility.REPAIR, new String[]{"III", "IAI", "III"},
                Map.of('I', Material.IRON_INGOT, 'A', Material.AMETHYST_SHARD)),
            new R("restoration_core", GemItems.Utility.RESTORATION, new String[]{"ENE", "NTN", "ENE"},
                Map.of('E', Material.ECHO_SHARD, 'N', Material.NETHERITE_INGOT, 'T', Material.TOTEM_OF_UNDYING)),
            new R("trader_token", GemItems.Utility.TRADER, new String[]{"EEE", "PLP", "EBE"},
                Map.of('E', Material.EMERALD, 'P', Material.PAPER, 'L', Material.LECTERN, 'B', Material.BELL)));
    }
}
