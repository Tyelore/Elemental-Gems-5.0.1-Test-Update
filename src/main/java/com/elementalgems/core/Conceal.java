package com.elementalgems.core;

import com.elementalgems.ElementalGemsPlugin;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Hides a player from everyone who has not been trusted by them. Always reverted on expiry, quit and shutdown. */
public final class Conceal {
    private Conceal() { }

    private record Entry(long until, boolean breaksOnAttack) { }
    private static final Map<UUID, Entry> HIDDEN = new HashMap<>();

    public static void hide(Player p, int ticks, boolean breaksOnAttack) {
        ElementalGemsPlugin pl = ElementalGemsPlugin.get();
        boolean fresh = !HIDDEN.containsKey(p.getUniqueId());
        HIDDEN.put(p.getUniqueId(), new Entry(System.currentTimeMillis() + ticks * 50L, breaksOnAttack));
        if (!fresh) return;
        for (Player o : Bukkit.getOnlinePlayers()) if (o != p && !pl.isTrusted(p, o)) o.hidePlayer(pl, p);
    }

    public static boolean isHidden(Player p) { return HIDDEN.containsKey(p.getUniqueId()); }
    public static boolean breaksOnAttack(Player p) { Entry e = HIDDEN.get(p.getUniqueId()); return e != null && e.breaksOnAttack(); }

    public static void reveal(Player p) {
        if (HIDDEN.remove(p.getUniqueId()) == null) return;
        ElementalGemsPlugin pl = ElementalGemsPlugin.get();
        for (Player o : Bukkit.getOnlinePlayers()) if (o != p) o.showPlayer(pl, p);
    }

    /** Someone joined: make sure they cannot see anybody currently hidden. */
    public static void onJoin(Player joined) {
        ElementalGemsPlugin pl = ElementalGemsPlugin.get();
        for (UUID id : HIDDEN.keySet()) {
            Player h = Bukkit.getPlayer(id);
            if (h != null && h != joined && !pl.isTrusted(h, joined)) joined.hidePlayer(pl, h);
        }
    }

    /** Called every few ticks. */
    public static void tick() {
        if (HIDDEN.isEmpty()) return;
        long now = System.currentTimeMillis();
        for (UUID id : new ArrayList<>(HIDDEN.keySet())) {
            Entry e = HIDDEN.get(id);
            Player p = Bukkit.getPlayer(id);
            if (p == null) { HIDDEN.remove(id); continue; }
            if (e != null && e.until() < now) reveal(p);
        }
    }

    public static void clearAll() {
        for (UUID id : new ArrayList<>(HIDDEN.keySet())) { Player p = Bukkit.getPlayer(id); if (p != null) reveal(p); }
        HIDDEN.clear();
    }
}
