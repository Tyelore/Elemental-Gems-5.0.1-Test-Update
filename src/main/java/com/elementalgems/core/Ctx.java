package com.elementalgems.core;

import com.elementalgems.fx.Fx;
import com.elementalgems.ui.Txt;
import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.List;

/** Everything an ability script needs, with the common queries pre-wired. */
public final class Ctx {
    public final Player p;
    public final Gem gem;
    public final GemState state;
    public final int slot;
    public final Ability ability;

    public Ctx(Player p, Gem gem, GemState state, int slot) {
        this.p = p; this.gem = gem; this.state = state; this.slot = slot; this.ability = gem.ability(slot);
    }

    public int rgb() { return gem.rgb; }
    public Location eye() { return p.getEyeLocation(); }
    public Location feet() { return p.getLocation(); }
    public Location chest() { return p.getLocation().add(0, 1.0, 0); }
    public Vector dir() { return p.getEyeLocation().getDirection().normalize(); }

    /** Horizontal look direction (never zero). */
    public Vector flat() {
        Vector v = p.getEyeLocation().getDirection().setY(0);
        return v.lengthSquared() < 1e-6 ? new Vector(0, 0, 1) : v.normalize();
    }

    public boolean alive() { return p.isOnline() && !p.isDead(); }

    public List<LivingEntity> foes(Location c, double r) { return Combat.foes(p, c, r); }
    public LivingEntity aim(double range) { return Combat.aim(p, range, 1.5); }
    public Location aimPoint(double range) { return Combat.aimPoint(p, range); }
    public void hurt(LivingEntity e, double hearts) { Combat.hurt(p, e, hearts); }
    public void apply(LivingEntity e, Status s, int ticks) { StatusEngine.apply(e, s, ticks, p); }
    public void sound(String key, float vol, float pitch) { Fx.play(p.getLocation(), key, vol, pitch); }
    public void refund(double fraction) { Cooldowns.shave(p.getUniqueId(), state.token(), slot, fraction); }

    /** Fails the cast with a short action-bar reason and returns false (cooldown is refunded). */
    public boolean fail(String why) {
        p.sendActionBar(Txt.t("✕  " + why, Txt.BAD));
        return false;
    }
}
