package com.elementalgems.core;

import com.elementalgems.ElementalGemsPlugin;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Per-player input state and preferences (stored on the player, so they survive restarts). */
public final class Controls {
    private Controls() { }

    private static final Map<UUID, Long> SNEAK_SINCE = new HashMap<>();

    private static NamespacedKey key(String s) { return new NamespacedKey(ElementalGemsPlugin.get(), s); }

    public static void sneak(Player p, boolean on) {
        if (on) SNEAK_SINCE.put(p.getUniqueId(), System.currentTimeMillis());
        else SNEAK_SINCE.remove(p.getUniqueId());
    }

    public static long primeMillis() { return ElementalGemsPlugin.get().getConfig().getLong("controls.ultimate-prime-ticks", 25L) * 50L; }

    /** True once Shift has been held long enough that F fires the ultimate instead of Ability Ⅱ. */
    public static boolean primed(Player p) {
        Long s = SNEAK_SINCE.get(p.getUniqueId());
        return p.isSneaking() && s != null && System.currentTimeMillis() - s >= primeMillis();
    }

    private static boolean pref(Player p, String name, boolean def) {
        Byte b = p.getPersistentDataContainer().get(key("pref_" + name), PersistentDataType.BYTE);
        return b == null ? def : b == 1;
    }

    private static void setPref(Player p, String name, boolean on) { p.getPersistentDataContainer().set(key("pref_" + name), PersistentDataType.BYTE, (byte) (on ? 1 : 0)); }

    public static boolean hotkeys(Player p) { return ElementalGemsPlugin.get().getConfig().getBoolean("controls.hotkeys", true) && pref(p, "hotkeys", true); }
    public static boolean hud(Player p) { return pref(p, "hud", true); }
    public static void setHotkeys(Player p, boolean on) { setPref(p, "hotkeys", on); }
    public static void setHud(Player p, boolean on) { setPref(p, "hud", on); }
    public static void forget(UUID id) { SNEAK_SINCE.remove(id); }
}
