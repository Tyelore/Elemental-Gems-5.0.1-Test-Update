package com.elementalgems.core;

import com.elementalgems.fx.Sched;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.function.IntConsumer;

/** Reusable ability building blocks. */
public final class Kit {
    private Kit() { }

    /** Drives the player along {@code dir} for {@code ticks}. perTick receives the tick index. */
    public static void dash(Player p, Vector dir, double speed, int ticks, double lift, IntConsumer perTick) {
        Vector d = dir.clone().normalize();
        Sched.loop(1, ticks, i -> {
            if (!p.isOnline() || p.isDead()) return false;
            double decay = 1.0 - 0.025 * i;
            Vector v = d.clone().multiply(speed * decay);
            if (p.isOnGround() || i == 0) v.setY(Math.max(v.getY(), lift));
            p.setVelocity(v);
            p.setFallDistance(0f);
            if (perTick != null) perTick.accept(i);
            return true;
        });
    }

    /** Boss-bar countdown shown only to {@code p}. Stops early if {@code live} turns false. */
    public static void timer(Player p, Component title, BossBar.Color color, int ticks, java.util.function.BooleanSupplier live) {
        BossBar bar = BossBar.bossBar(title, 1f, color, BossBar.Overlay.PROGRESS);
        p.showBossBar(bar);
        Sched.loop(2, ticks / 2 + 1, i -> {
            if (!p.isOnline() || !live.getAsBoolean()) return false;
            bar.progress((float) Math.max(0.0, 1.0 - (i * 2.0) / ticks));
            return true;
        }, () -> p.hideBossBar(bar));
    }

    public static Vector horizontal(Vector v) {
        Vector h = v.clone().setY(0);
        return h.lengthSquared() < 1e-6 ? new Vector(0, 0, 1) : h.normalize();
    }

    public static Location mid(org.bukkit.entity.LivingEntity e) { return e.getLocation().add(0, e.getHeight() * 0.5, 0); }
}
