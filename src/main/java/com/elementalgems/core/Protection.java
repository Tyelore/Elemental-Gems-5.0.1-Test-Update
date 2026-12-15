package com.elementalgems.core;

import com.elementalgems.ElementalGemsPlugin;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.util.List;

/** Claim/region checks for the few abilities that really edit terrain. Fails closed when unsure. */
public final class Protection {
    private Protection() { }

    private static final java.util.Map<String, long[]> CACHE = new java.util.HashMap<>();

    public static boolean canEdit(Player owner, Location at, Material changingTo) {
        ElementalGemsPlugin pl = ElementalGemsPlugin.get();
        if (!pl.getConfig().getBoolean("terrain-effects.enabled", true)) return false;
        if (at == null || at.getWorld() == null || changingTo == null) return false;
        String ck = owner.getUniqueId() + ":" + at.getWorld().getUID() + ":" + (at.getBlockX() >> 4) + ":" + (at.getBlockZ() >> 4);
        long now = System.currentTimeMillis();
        long[] hit = CACHE.get(ck);
        if (hit != null && hit[1] > now) return hit[0] == 1;
        boolean ok = canEditUncached(owner, at, changingTo, pl);
        if (CACHE.size() > 400) CACHE.clear();
        CACHE.put(ck, new long[]{ok ? 1 : 0, now + 3000});
        return ok;
    }

    private static boolean canEditUncached(Player owner, Location at, Material changingTo, ElementalGemsPlugin pl) {
        try {
            Plugin wg = Bukkit.getPluginManager().getPlugin("WorldGuard");
            if (wg != null && wg.isEnabled() && !worldGuardAllows(owner, at)) return false;
            Plugin grief = Bukkit.getPluginManager().getPlugin("GriefPrevention");
            if (grief != null && grief.isEnabled() && !griefAllows(grief, owner, at, changingTo)) return false;
            if (pl.getConfig().getBoolean("terrain-effects.fail-closed-on-unknown-protection-plugin", true)) {
                for (String name : List.of("Lands", "Towny", "Residence", "PlotSquared", "RedProtect", "GriefDefender", "HuskClaims")) {
                    Plugin other = Bukkit.getPluginManager().getPlugin(name);
                    if (other != null && other.isEnabled()) return false;
                }
            }
            return true;
        } catch (ReflectiveOperationException | LinkageError ex) {
            pl.getLogger().warning("A protection check could not be completed; temporary terrain edits are disabled at " + at.getWorld().getName() + ".");
            return false;
        }
    }

    private static boolean worldGuardAllows(Player owner, Location at) throws ReflectiveOperationException {
        Class<?> pluginClass = Class.forName("com.sk89q.worldguard.bukkit.WorldGuardPlugin");
        Object instance = pluginClass.getMethod("inst").invoke(null);
        try {
            if (Boolean.TRUE.equals(pluginClass.getMethod("hasBypass", Player.class, World.class).invoke(instance, owner, at.getWorld()))) return true;
        } catch (ReflectiveOperationException ignored) { }
        Class<?> adapter = Class.forName("com.sk89q.worldguard.bukkit.BukkitAdapter");
        Object wgLocation = adapter.getMethod("adapt", Location.class).invoke(null, at);
        Object localPlayer = pluginClass.getMethod("wrapPlayer", Player.class).invoke(instance, owner);
        Class<?> wgClass = Class.forName("com.sk89q.worldguard.WorldGuard");
        Object wg = wgClass.getMethod("getInstance").invoke(null);
        Object platform = wg.getClass().getMethod("getPlatform").invoke(wg);
        Object regions = platform.getClass().getMethod("getRegionContainer").invoke(platform);
        Object query = regions.getClass().getMethod("createQuery").invoke(regions);
        for (Method m : query.getClass().getMethods()) {
            if (m.getName().equals("testBuild") && m.getParameterCount() == 2) {
                Object r = m.invoke(query, wgLocation, localPlayer);
                if (r instanceof Boolean b) return b;
            }
        }
        return false;
    }

    private static boolean griefAllows(Plugin grief, Player owner, Location at, Material mat) throws ReflectiveOperationException {
        Object store = grief.getClass().getMethod("getDataStore").invoke(grief);
        Class<?> claimClass = Class.forName("me.ryanhamshire.GriefPrevention.Claim");
        Object claim = store.getClass().getMethod("getClaimAt", Location.class, boolean.class, claimClass).invoke(store, at, true, null);
        if (claim == null) return true;
        return claimClass.getMethod("allowBuild", Player.class, Material.class).invoke(claim, owner, mat) == null;
    }
}
