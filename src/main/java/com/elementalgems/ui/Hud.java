package com.elementalgems.ui;

import com.elementalgems.core.Ability;
import com.elementalgems.core.Controls;
import com.elementalgems.core.Cooldowns;
import com.elementalgems.core.Gem;
import com.elementalgems.core.GemState;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** The action-bar HUD: gem, three ability states and any passive meter — one clean line. */
public final class Hud {
    private Hud() { }

    private record Flash(Component text, long until) { }
    private static final Map<UUID, Flash> FLASH = new HashMap<>();

    public static void flash(Player p, Component text, int ticks) { FLASH.put(p.getUniqueId(), new Flash(text, System.currentTimeMillis() + ticks * 50L)); p.sendActionBar(text); }

    public static void update(Player p, Gem g, GemState st) {
        if (!Controls.hud(p)) return;
        Flash f = FLASH.get(p.getUniqueId());
        if (f != null) {
            if (f.until() > System.currentTimeMillis()) { p.sendActionBar(f.text()); return; }
            FLASH.remove(p.getUniqueId());
        }
        if (st.broken()) { p.sendActionBar(Txt.join(Txt.b(g.symbol + " " + g.name.toUpperCase(), Txt.BAD), Txt.t("   BROKEN — needs a Restoration Core", Txt.BAD))); return; }
        Component bar = Txt.join(Txt.b(g.symbol + " " + g.name.toUpperCase(java.util.Locale.ROOT), g.rgb), Txt.t(" " + Txt.roman(st.tier()), Txt.MUTED), Txt.t("  ┃  ", Txt.DIM));
        boolean primed = Controls.primed(p) && st.tier() >= 3;
        if (primed) {
            long rem = Cooldowns.remaining(p.getUniqueId(), st.token(), 3);
            bar = bar.append(rem <= 0 ? Txt.b("✹ ULTIMATE PRIMED — press F", Txt.GOLD) : Txt.t("✹ ultimate recharging " + ((rem + 999) / 1000) + "s", Txt.WARN));
        } else {
            for (int s = 1; s <= 3; s++) {
                Ability a = g.ability(s);
                if (s > st.tier()) { bar = bar.append(Txt.t(Txt.roman(s) + " —", Txt.DIM)); }
                else {
                    long rem = Cooldowns.remaining(p.getUniqueId(), st.token(), s);
                    if (rem <= 0) bar = bar.append(Txt.join(Txt.t(Txt.roman(s) + " ", g.rgb), Txt.b("✔", Txt.GOOD)));
                    else bar = bar.append(Txt.join(Txt.t(Txt.roman(s) + " ", Txt.MUTED), Txt.t(((rem + 999) / 1000) + "s", Txt.WARN)));
                }
                if (s < 3) bar = bar.append(Txt.t("   ", Txt.DIM));
            }
        }
        Component meter = g.meter(p);
        if (meter != null && !primed) bar = bar.append(Txt.t("  ┃  ", Txt.DIM)).append(meter);
        p.sendActionBar(bar);
    }

    public static void forget(UUID id) { FLASH.remove(id); }
}
