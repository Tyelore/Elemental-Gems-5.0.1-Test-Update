package com.elementalgems.ui;

import com.elementalgems.core.Gem;
import com.elementalgems.fx.Fx;
import com.elementalgems.fx.Sched;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Player;

import java.time.Duration;

/** The Tier Ⅲ ceremony: a pillar of light, a spiralling crown, a title for everyone nearby. */
public final class Awakening {
    private Awakening() { }

    public static void play(Player p, Gem g) {
        Bukkit.broadcast(Txt.join(Msg.prefix(), Txt.b(p.getName(), g.rgb), Txt.t(" has awakened the ", Txt.MUTED), Txt.b(g.symbol + " " + g.name, g.rgb), Txt.t(" gem!", Txt.MUTED)));
        Title title = Title.title(Txt.grad(g.name.toUpperCase(java.util.Locale.ROOT) + " AWAKENED", true, g.rgb, 0xFFFFFF),
            Txt.t(p.getName() + " unlocked their ultimate", Txt.MUTED),
            Title.Times.times(Duration.ofMillis(300), Duration.ofMillis(2400), Duration.ofMillis(700)));
        Location at = p.getLocation();
        for (Player o : Bukkit.getOnlinePlayers()) {
            if (o.getWorld() != at.getWorld() || o.getLocation().distanceSquared(at) > 120 * 120) continue;
            o.showTitle(title);
            o.playSound(o.getLocation(), "minecraft:ui.toast.challenge_complete", 0.8f, 1.0f);
        }
        Fx.play(at, "block.beacon.activate", 2f, 1.3f);
        Fx.play(at, "entity.ender_dragon.growl", 1.2f, 1.6f);
        Fx.play(at, "item.totem.use", 1.2f, 1.4f);
        Sched.loop(2, 45, i -> {
            if (!p.isOnline()) return false;
            Location base = p.getLocation();
            for (double y = 0; y < 30; y += 0.6) Fx.dust(base.clone().add(0, y, 0), g.rgb, 1.3f);
            Fx.helix(base, new org.bukkit.util.Vector(0, 1, 0), 9, 1.4 - Math.min(0.9, i * 0.02), 2.5, i * 0.5, 36, q -> Fx.fade(q, g.rgb, 0xFFFFFF, 1.1f));
            Fx.helix(base, new org.bukkit.util.Vector(0, 1, 0), 9, 1.4 - Math.min(0.9, i * 0.02), 2.5, i * 0.5 + Math.PI, 36, q -> Fx.fade(q, g.rgb, 0xFFFFFF, 1.1f));
            if (i % 4 == 0) Fx.ring(Fx.ground(base), 0.5 + i * 0.12, 36, q -> Fx.dust(q, g.rgb, 1.3f));
            Fx.spawn(Particle.END_ROD, base.clone().add(0, 1 + i * 0.12, 0), 4, 0.5, 0.5, 0.5, 0.05);
            return true;
        });
    }
}
