package com.elementalgems.core;

import com.elementalgems.ElementalGemsPlugin;
import com.elementalgems.fx.Fx;
import com.elementalgems.ui.Hud;
import com.elementalgems.ui.Txt;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

/** The one place abilities are validated, charged and run. */
public final class Caster {
    private Caster() { }

    private static final Map<UUID, Long> LAST_CAST = new HashMap<>();

    /** The cooldown (seconds) before pristine and the global multiplier: the operator override or the built-in value. */
    public static int baseCooldown(Gem g, int slot) { return GemConfig.cooldown(g.id, slot, g.ability(slot).cooldown()); }

    public static double cooldownSeconds(Ability a, GemState st) {
        Gem g = Gems.byId(st.id());
        if (g != null) for (int s = 1; s <= 3; s++) if (g.ability(s) == a) return cooldownSeconds(g, s, st);
        return cooldownSeconds(a.cooldown(), st);
    }

    public static double cooldownSeconds(Gem g, int slot, GemState st) { return cooldownSeconds(baseCooldown(g, slot), st); }

    private static double cooldownSeconds(int base, GemState st) {
        double secs = base * ElementalGemsPlugin.get().getConfig().getDouble("combat.cooldown-multiplier", 1.0);
        int pr = st.pristine();
        if (pr > 0) secs *= 1.0 - 0.04 * pr;
        else if (pr < 0) secs *= 1.0 + 0.10 * -pr;
        return Math.max(1.0, secs);
    }

    public static void cast(Player p, int slot) {
        ElementalGemsPlugin pl = ElementalGemsPlugin.get();
        GemState st = pl.active(p);
        if (st == null) { deny(p, "Hold a gem in your offhand"); return; }
        Gem g = Gems.byId(st.id());
        if (g == null) return;
        if (!GemConfig.gemEnabled(g.id)) { deny(p, "This gem has been disabled by an operator"); return; }
        if (st.broken()) { deny(p, "Your gem is broken — use a Restoration Core"); return; }
        if (slot > st.tier()) { deny(p, slot == 2 ? "Ability Ⅱ unlocks at Tier Ⅱ — use an Upgrader" : "The ultimate unlocks at Tier Ⅲ — use another Upgrader"); return; }
        if (p.isDead()) return;
        if (!GemConfig.abilityEnabled(g.id, slot)) { deny(p, "This ability has been disabled by an operator"); return; }
        if (StatusEngine.castLocked(p)) { deny(p, "You cannot cast right now"); return; }
        long now = System.currentTimeMillis();
        long gcd = pl.getConfig().getLong("combat.global-cooldown-milliseconds", 900L);
        if (!pl.hasNoCooldown(p) && now - LAST_CAST.getOrDefault(p.getUniqueId(), 0L) < gcd) return;
        long rem = Cooldowns.remaining(p.getUniqueId(), st.token(), slot);
        if (!pl.hasNoCooldown(p) && rem > 0) {
            p.sendActionBar(Txt.join(Txt.t("⌛ ", Txt.WARN), Txt.t(g.ability(slot).name(), Txt.MUTED), Txt.t("  recharging  ", Txt.DIM), Txt.b(((rem + 999) / 1000) + "s", Txt.WARN)));
            Fx.play(p.getLocation(), "block.note_block.bass", 0.6f, 0.7f);
            return;
        }
        Ability ab = g.ability(slot);
        long ms = pl.hasNoCooldown(p) ? 0L : (long) (cooldownSeconds(g, slot, st) * 1000.0);
        Cooldowns.start(p.getUniqueId(), st.token(), slot, ms);
        Ctx c = new Ctx(p, g, st, slot);
        boolean ok;
        AbilityScope.Scope prevScope = AbilityScope.enter(new AbilityScope.Scope(g.id, slot));
        try {
            ok = ab.cast().run(c);
        } catch (Throwable t) {
            pl.getLogger().log(Level.SEVERE, "Ability " + g.id + "/" + ab.name() + " failed", t);
            ok = false;
            deny(p, "That ability malfunctioned");
        } finally {
            AbilityScope.restore(prevScope);
        }
        if (!ok) { Cooldowns.clear(p.getUniqueId(), st.token(), slot); return; }
        LAST_CAST.put(p.getUniqueId(), now);
        Hud.flash(p, Txt.join(Txt.b(g.symbol + "  ", g.rgb), Txt.grad(ab.name().toUpperCase(java.util.Locale.ROOT), true, g.rgb, 0xFFFFFF), Txt.t("   " + ab.kind().label, Txt.MUTED)), 28);
        if (slot == 3) Fx.play(p.getLocation(), "ui.toast.challenge_complete", 0.5f, 1.4f);
    }

    private static void deny(Player p, String why) {
        p.sendActionBar(Txt.t("✕  " + why, Txt.BAD));
        Fx.play(p.getLocation(), "block.note_block.bass", 0.6f, 0.6f);
    }

    public static void forget(UUID id) { LAST_CAST.remove(id); }
}
