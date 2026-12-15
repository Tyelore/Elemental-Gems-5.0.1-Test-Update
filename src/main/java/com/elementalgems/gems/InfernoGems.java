package com.elementalgems.gems;

import com.elementalgems.core.*;
import com.elementalgems.fx.*;
import com.elementalgems.ui.Txt;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier.Operation;
import org.bukkit.entity.*;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.util.Vector;

import java.util.*;

/** Heat, pressure and ash: Pyre, Magma, Cinder, Vapor. */
public final class InfernoGems {
    private InfernoGems() { }

    public static List<Gem> all() { return List.of(new Pyre(), new Magma(), new Cinder(), new Vapor()); }

    private static boolean fireDamage(EntityDamageEvent.DamageCause c, boolean lava) {
        return c == EntityDamageEvent.DamageCause.FIRE || c == EntityDamageEvent.DamageCause.FIRE_TICK
            || c == EntityDamageEvent.DamageCause.HOT_FLOOR || (lava && c == EntityDamageEvent.DamageCause.LAVA);
    }

    // =====================================================================================  PYRE
    static final class Pyre extends Gem {
        private static final Map<UUID, Double> HEAT = new HashMap<>();
        private static final Map<UUID, Long> FLARE_CD = new HashMap<>();

        Pyre() {
            super("pyre", "Pyre", 0xFF7A1A, "✹", Role.ARTILLERY, Material.BLAZE_POWDER,
                "A star that learned how to walk.",
                new Passive("Heat Build", "You are immune to fire. Sprinting charges your Heat; at 100% your next melee hit erupts in a Flare, blasting nearby enemies for 2 hearts and igniting them."),
                new Ability("Flame Whip", "∿", Material.BLAZE_ROD, Kind.CONTROL, 22,
                    "Crack a lash of living fire at an enemy within 15 blocks. It burns for 1.5 hearts and yanks them toward you.", Pyre::whip),
                new Ability("Phoenix Dive", "✦", Material.FIREWORK_STAR, Kind.MOBILITY, 70,
                    "Burst skyward on blazing wings, then plunge onto your aim. The impact detonates for 3 hearts in a wide fire blast. You take no fall damage.", Pyre::dive),
                new Ability("Supernova", "☀", Material.MAGMA_CREAM, Kind.CATACLYSM, 250,
                    "Hold a miniature sun overhead for 3 seconds as it swells and burns everything near you. Then it detonates in a 15 block blast that deals up to 5 hearts and ignites all.", Pyre::supernova));
        }

        @Override public void onDamaged(Player p, EntityDamageEvent e) { if (fireDamage(e.getCause(), false)) { e.setCancelled(true); p.setFireTicks(0); } }

        @Override public void tick(Player p, GemState s) {
            UUID id = p.getUniqueId();
            double h = HEAT.getOrDefault(id, 0.0);
            h = p.isSprinting() ? Math.min(100, h + 9) : Math.max(0, h - 3);
            HEAT.put(id, h);
            if (h >= 100) Fx.spawn(Particle.FLAME, p.getLocation().add(0, 1, 0), 3, 0.3, 0.5, 0.3, 0.02);
            if (p.getFireTicks() > 0) p.setFireTicks(0);
        }

        @Override public Component meter(Player p) {
            double h = HEAT.getOrDefault(p.getUniqueId(), 0.0);
            if (h < 1) return null;
            return Txt.join(Txt.t("♨ ", 0xFF7A1A), Txt.t(Txt.bar(h / 100.0, 6), h >= 100 ? 0xFFD24A : 0xFF7A1A));
        }

        @Override public void onUnequip(Player p) { HEAT.remove(p.getUniqueId()); }

        @Override public void onHit(Player p, LivingEntity victim, EntityDamageByEntityEvent e) {
            UUID id = p.getUniqueId();
            if (HEAT.getOrDefault(id, 0.0) < 100 || FLARE_CD.getOrDefault(id, 0L) > System.currentTimeMillis()) return;
            HEAT.put(id, 0.0);
            FLARE_CD.put(id, System.currentTimeMillis() + 6000L);
            Location at = Kit.mid(victim);
            Fx.burst(at, 0xFF7A1A, 2.8, 50);
            Fx.spawn(Particle.EXPLOSION, at, 1, 0, 0, 0, 0);
            Fx.spawn(Particle.FLAME, at, 60, 1.2, 1.0, 1.2, 0.08);
            Fx.play(at, "entity.generic.explode", 1f, 1.3f);
            for (LivingEntity f : Combat.foes(p, at, 3.5)) {
                Combat.hurt(p, f, 2.0);
                f.setFireTicks(80);
                Combat.away(at, f, 0.9, 0.45);
            }
        }

        static boolean whip(Ctx c) {
            LivingEntity t = c.aim(15);
            if (t == null) return c.fail("No target in range");
            Player p = c.p;
            Fx.play(p.getLocation(), "entity.blaze.shoot", 1f, 0.6f);
            Fx.play(p.getLocation(), "item.firecharge.use", 1f, 1.2f);
            Sched.loop(1, 7, i -> {
                if (!t.isValid()) return false;
                Location hand = p.getLocation().add(0, 1.2, 0), end = Kit.mid(t);
                Vector d = end.toVector().subtract(hand.toVector());
                double frac = (i + 1) / 7.0, len = d.length() * frac;
                Vector dir = d.clone().normalize();
                Vector[] bs = Fx.basis(dir);
                for (double s = 0; s <= len; s += 0.3) {
                    double amp = Math.sin(s * 1.6 + i * 1.3) * 0.5 * (1 - frac * 0.7);
                    Location q = hand.clone().add(dir.clone().multiply(s)).add(bs[0].clone().multiply(amp)).add(bs[1].clone().multiply(Math.cos(s * 1.6 + i) * 0.25));
                    Fx.dust(q, s % 0.9 < 0.45 ? 0xFF7A1A : 0xFFD24A, 1.25f);
                    if (Fx.rnd() < 0.25) Fx.spawn(Particle.FLAME, q, 1, 0.03, 0.03, 0.03, 0.01);
                }
                if (i == 6) {
                    Fx.burst(end, 0xFFD24A, 1.3, 20);
                    Fx.play(end, "entity.generic.explode", 0.5f, 1.9f);
                    Fx.play(end, "entity.blaze.hurt", 1f, 0.8f);
                    c.hurt(t, 1.5);
                    t.setFireTicks(80);
                    StatusEngine.apply(t, Status.SCORCH, 60, p);
                    Combat.toward(p.getLocation(), t, 1.5, 0.3);
                }
                return true;
            });
            return true;
        }

        private static void wings(Player p, Vector flat, int tick) {
            Vector side = flat.clone().crossProduct(new Vector(0, 1, 0)).normalize();
            Location body = p.getLocation().add(0, 1.1, 0);
            double flap = Math.sin(tick * 0.55) * 0.4;
            for (int sgn = -1; sgn <= 1; sgn += 2) for (int k = 0; k <= 9; k++) {
                double t = k / 9.0;
                Location q = body.clone().add(side.clone().multiply(sgn * (0.3 + t * 2.0)))
                    .add(0, 0.35 + Math.sin(t * Math.PI) * 0.9 - t * 0.45 + flap * t, 0).subtract(flat.clone().multiply(0.35 + t * 0.55));
                Fx.dust(q, Fx.lerp(0xFFD24A, 0xFF4A00, t), 1.25f);
                if (k >= 8) Fx.spawn(Particle.FLAME, q, 1, 0.05, 0.05, 0.05, 0.01);
            }
        }

        static boolean dive(Ctx c) {
            Player p = c.p;
            Vector flat = c.flat();
            boolean[] boom = {false};
            Fx.play(p.getLocation(), "entity.blaze.shoot", 1.2f, 0.5f);
            Fx.play(p.getLocation(), "entity.phantom.swoop", 1.2f, 1.6f);
            Mods.setFor(p, Attribute.FALL_DAMAGE_MULTIPLIER, "pyre_dive", -1.0, Operation.MULTIPLY_SCALAR_1, 120);
            Sched.loop(1, 70, i -> {
                if (!c.alive()) return false;
                wings(p, flat, i);
                Fx.spawn(Particle.FLAME, p.getLocation().add(0, 1, 0), 5, 0.3, 0.3, 0.3, 0.03);
                p.setFallDistance(0f);
                if (i < 10) {
                    p.setVelocity(flat.clone().multiply(0.5).setY(0.95 - 0.075 * i));
                } else {
                    Vector d = c.dir();
                    d.setY(Math.min(d.getY(), -0.55)).normalize().multiply(1.7);
                    p.setVelocity(d);
                    Fx.line(p.getLocation().add(0, 1, 0), p.getLocation().add(0, 3.2, 0), 0.4, q -> Fx.dust(q, 0xFF4A00, 1.3f));
                    if (p.isOnGround() || i > 40) { boom[0] = true; return false; }
                }
                return true;
            }, () -> {
                if (!p.isOnline()) return;
                Location at = p.getLocation();
                Fx.shock(at, 6.5, 6, 0xFF7A1A, Material.MAGMA_BLOCK);
                Fx.burst(at.clone().add(0, 0.6, 0), 0xFFB347, 3.5, 70);
                Fx.spawn(Particle.EXPLOSION_EMITTER, at, 1, 0, 0, 0, 0);
                Fx.spawn(Particle.FLAME, at, 120, 2.5, 0.4, 2.5, 0.12);
                Fx.play(at, "entity.generic.explode", 1.5f, 0.7f);
                Fx.play(at, "entity.blaze.death", 1.2f, 0.7f);
                for (LivingEntity f : c.foes(at, 5.5)) { c.hurt(f, 3.0); f.setFireTicks(100); Combat.away(at, f, 1.4, 0.8); }
            });
            return true;
        }

        static boolean supernova(Ctx c) {
            Player p = c.p;
            Location origin = p.getLocation().clone();
            Mods.setFor(p, Attribute.MOVEMENT_SPEED, "pyre_nova", -0.6, Operation.MULTIPLY_SCALAR_1, 66);
            Kit.timer(p, Txt.b("☀  SUPERNOVA", 0xFF7A1A), BossBar.Color.RED, 62, c::alive);
            Fx.play(origin, "block.respawn_anchor.charge", 1.6f, 0.5f);
            Fx.play(origin, "entity.warden.sonic_charge", 1.0f, 0.6f);
            Location[] sunPos = {p.getLocation().add(0, 5.5, 0)};
            Sched.loop(1, 62, i -> {
                if (!c.alive()) return false;
                Location sun = p.getLocation().add(0, 5.5 + Math.sin(i * 0.2) * 0.2, 0);
                sunPos[0] = sun;
                double r = 0.6 + 3.4 * i / 61.0;
                Fx.sphere(sun, r, 44, q -> Fx.fade(q, 0xFFF2B0, 0xFF5A00, 1.7f));
                Fx.sphere(sun, r * 1.35, 22, q -> Fx.dust(q, 0xFF7A1A, 1.3f));
                for (int k = 0; k < 6; k++) {
                    double a = i * 0.12 + k * Math.PI / 3;
                    Vector d = new Vector(Math.cos(a), Math.sin(i * 0.05 + k) * 0.6, Math.sin(a)).normalize();
                    Fx.line(sun, sun.clone().add(d.multiply(r * 2.3)), 0.45, q -> Fx.dust(q, 0xFFD24A, 1.1f));
                }
                for (int k = 0; k < 4; k++) {
                    Vector d = new Vector(Fx.rnd(-1, 1), Fx.rnd(-0.4, 1), Fx.rnd(-1, 1)).normalize();
                    double dist = 11 - (i % 12) * 0.9;
                    Fx.spawn(Particle.FLAME, sun.clone().add(d.multiply(Math.max(1.5, dist))), 1, 0, 0, 0, 0);
                }
                if (i % 10 == 0) for (LivingEntity f : c.foes(origin, 10)) { Combat.dot(p, f, 0.4); f.setFireTicks(60); }
                if (i % 8 == 0) Fx.ring(Fx.ground(origin), 15, 90, q -> Fx.dust(Fx.ground(q), 0xFF5A00, 1.2f));
                if (i % 14 == 0) Fx.play(sun, "block.fire.ambient", 1.5f, 0.6f);
                return true;
            }, () -> {
                if (!p.isOnline() || p.isDead()) return;
                Location center = sunPos[0].clone();
                Fx.play(center, "entity.generic.explode", 2.0f, 0.5f);
                Fx.play(center, "entity.dragon_fireball.explode", 2.0f, 0.6f);
                Fx.play(center, "item.firecharge.use", 2.0f, 0.5f);
                Fx.spawn(Particle.EXPLOSION_EMITTER, center, 3, 1.5, 1.5, 1.5, 0);
                Location ground = Fx.ground(p.getLocation());
                Set<UUID> hit = new HashSet<>();
                Sched.loop(1, 9, i -> {
                    double r = 15.0 * (i + 1) / 9.0;
                    Fx.sphere(center, r, 130, q -> Fx.fade(q, 0xFFF2B0, 0xFF3A00, 1.9f));
                    Fx.ring(ground, r, (int) (r * 7), q -> { Fx.spawn(Particle.FLAME, Fx.ground(q), 1, 0.1, 0.1, 0.1, 0.05); });
                    for (LivingEntity f : c.foes(center, r + 1)) {
                        if (!hit.add(f.getUniqueId())) continue;
                        double d = f.getLocation().distance(ground);
                        c.hurt(f, d < 5 ? 5.0 : d < 10 ? 3.5 : 2.0);
                        f.setFireTicks(120);
                        Combat.away(ground, f, 1.8, 0.8);
                    }
                    return true;
                });
            });
            return true;
        }
    }

    // =====================================================================================  MAGMA
    static final class Magma extends Gem {
        Magma() {
            super("magma", "Magma", 0xD9420B, "♦", Role.ARTILLERY, Material.MAGMA_BLOCK,
                "Slow. Heavy. Molten. Impossible to put out.",
                new Passive("Molten Core", "Immune to fire and lava, and lava slowly heals you. Enemies who stand beside you catch fire."),
                new Ability("Lava Bomb", "●", Material.FIRE_CHARGE, Kind.ZONE, 26,
                    "Lob a molten bomb. It splashes for 2 hearts and leaves a lava pool for 5 seconds that burns anyone inside.", Magma::bomb),
                new Ability("Eruption Line", "⌇", Material.NETHERRACK, Kind.ASSAULT, 70,
                    "Crack the earth open in a 16 block line of geysers that erupt one after another, launching enemies for 2 hearts and setting them alight.", Magma::line),
                new Ability("Volcano", "▲", Material.BASALT, Kind.CATACLYSM, 260,
                    "Raise a volcano at your aim point. For 8 seconds it spews lava bombs onto the battlefield, each marked by a glowing warning ring before it lands for 2.5 hearts.", Magma::volcano));
        }

        @Override public void onDamaged(Player p, EntityDamageEvent e) { if (fireDamage(e.getCause(), true)) { e.setCancelled(true); p.setFireTicks(0); } }

        @Override public void tick(Player p, GemState s) {
            if (p.getFireTicks() > 0) p.setFireTicks(0);
            if (p.getLocation().getBlock().getType() == Material.LAVA) { Combat.heal(p, 1.2); Fx.spawn(Particle.LAVA, p.getLocation().add(0, 1, 0), 2, 0.3, 0.3, 0.3, 0); }
            for (LivingEntity f : Combat.foes(p, p.getLocation().add(0, 1, 0), 2.8)) {
                f.setFireTicks(Math.max(f.getFireTicks(), 60));
                Combat.dot(p, f, 0.25);
            }
            Fx.spawn(Particle.DRIPPING_LAVA, p.getLocation().add(0, 1.9, 0), 1, 0.3, 0.1, 0.3, 0);
        }

        static boolean bomb(Ctx c) {
            Fx.play(c.feet(), "entity.blaze.shoot", 1.2f, 0.5f);
            Bolt.of(c.p, c.eye().add(c.dir().multiply(0.8)), c.dir().add(new Vector(0, 0.1, 0)), 1.3, 34, 0.7)
                .gravity(0.05)
                .trail(q -> { Fx.spawn(Particle.FLAME, q, 2, 0.1, 0.1, 0.1, 0.01); Fx.dust(q, 0xD9420B, 1.7f, 2, 0.1); Fx.spawn(Particle.DRIPPING_LAVA, q, 1, 0.1, 0.1, 0.1, 0); })
                .onEntity((at, e) -> { c.hurt(e, 2.0); e.setFireTicks(80); })
                .onEnd(at -> pool(c, at))
                .launch();
            return true;
        }

        private static void pool(Ctx c, Location at) {
            Location center = Fx.ground(at);
            double r = 3.4;
            Fx.play(center, "block.lava.pop", 1.6f, 0.6f);
            Fx.play(center, "entity.generic.explode", 0.8f, 0.9f);
            Fx.burst(center.clone().add(0, 0.5, 0), 0xFF6A00, 2.4, 40);
            for (LivingEntity f : c.foes(center, 3.0)) { c.hurt(f, 1.0); Combat.away(center, f, 0.6, 0.4); }
            Sched.loop(5, 20, i -> {
                if (!c.alive()) return false;
                Fx.disc(center.clone().add(0, 0.08, 0), r, 4, 22, q -> Fx.dust(q, Fx.rnd() < 0.5 ? 0xFF5A00 : 0xFFA21A, 1.5f));
                Fx.spawn(Particle.LAVA, center.clone().add(0, 0.3, 0), 2, r * 0.4, 0.1, r * 0.4, 0);
                Fx.spawn(Particle.FLAME, center.clone().add(0, 0.2, 0), 4, r * 0.4, 0.05, r * 0.4, 0.01);
                if (i % 2 == 0) for (LivingEntity f : c.foes(center, r)) { c.hurt(f, 0.4); f.setFireTicks(60); StatusEngine.apply(f, Status.SCORCH, 30, c.p); }
                return true;
            });
        }

        static boolean line(Ctx c) {
            Player p = c.p;
            Vector dir = c.flat();
            Location start = p.getLocation();
            Set<UUID> hit = new HashSet<>();
            Fx.play(start, "entity.warden.sonic_boom", 0.6f, 0.5f);
            Fx.play(start, "block.lava.extinguish", 1.5f, 0.5f);
            for (int g = 0; g < 8; g++) {
                final int gi = g;
                Sched.later(2L * g + 1, () -> {
                    Location pt = Fx.ground(start.clone().add(dir.clone().multiply(2.0 + gi * 2.0)));
                    Fx.play(pt, "entity.generic.explode", 0.6f, 0.7f + gi * 0.05f);
                    Fx.play(pt, "block.lava.pop", 1.4f, 0.6f);
                    for (int k = 0; k < 3; k++) {
                        BlockDisplay chunk = Disp.block(pt.clone().add(Fx.rnd(-0.4, 0.4), 0.3, Fx.rnd(-0.4, 0.4)), Material.MAGMA_BLOCK, 0.5f, 18);
                        Sched.later(1, () -> Disp.glide(chunk, pt.clone().add(Fx.rnd(-0.8, 0.8), 3.5 + Fx.rnd() * 1.5, Fx.rnd(-0.8, 0.8)), 6));
                        Sched.later(8, () -> Disp.glide(chunk, pt.clone().add(Fx.rnd(-1.5, 1.5), 0.2, Fx.rnd(-1.5, 1.5)), 8));
                    }
                    Sched.loop(1, 6, i -> {
                        Fx.column(pt, 1.0 + i * 1.0, 0.4, q -> { Fx.spawn(Particle.FLAME, q, 1, 0.25, 0.05, 0.25, 0.02); Fx.dust(q, 0xFF5A00, 1.6f); });
                        Fx.spawn(Particle.LAVA, pt.clone().add(0, i, 0), 3, 0.3, 0.3, 0.3, 0);
                        return true;
                    });
                    Fx.dust(pt, 0x2A1A12, 1.6f, 12, 0.7);
                    for (LivingEntity f : c.foes(pt.clone().add(0, 1, 0), 1.9)) {
                        if (!hit.add(f.getUniqueId())) continue;
                        c.hurt(f, 2.0);
                        f.setFireTicks(60);
                        Combat.shove(f, new Vector(0, 1.0, 0));
                    }
                });
            }
            return true;
        }

        static boolean volcano(Ctx c) {
            Player p = c.p;
            Location base = Fx.ground(c.aimPoint(24));
            int life = AbilityScope.dur(190);
            Fx.play(base, "entity.generic.explode", 1.4f, 0.4f);
            Fx.play(base, "entity.ender_dragon.growl", 1.2f, 0.5f);
            Fx.shock(base, 8, 8, 0xD9420B, Material.BASALT);
            for (int k = 0; k < 6; k++) {
                final int kk = k;
                float size = 9.5f - k * 1.45f;
                BlockDisplay layer = Disp.block(base.clone().add(0, kk * 0.9 + 0.1, 0), kk % 2 == 0 ? Material.BASALT : Material.BLACKSTONE, 0.5f, 0.05f, 0.5f, kk * 17f, life, true, false);
                Sched.later(2L + kk * 3L, () -> Disp.reshape(layer, size, 1.0f, size, kk * 17f, 8, true));
            }
            Location top = base.clone().add(0, 5.6, 0);
            BlockDisplay magma = Disp.block(top.clone().add(0, 0.1, 0), Material.MAGMA_BLOCK, 0.2f, 0.1f, 0.2f, 0f, life, true, true);
            Sched.later(22, () -> Disp.reshape(magma, 2.2f, 0.5f, 2.2f, 45f, 6, true));
            Fx.play(base, "block.lava.ambient", 2f, 0.5f);
            Sched.loop(2, life / 2, i -> {
                if (!c.alive()) return false;
                if (i > 10) {
                    Fx.spawn(Particle.LARGE_SMOKE, top, 6, 0.6, 0.4, 0.6, 0.06);
                    Fx.spawn(Particle.CAMPFIRE_SIGNAL_SMOKE, top, 1, 0.4, 0.2, 0.4, 0.05);
                    Fx.spawn(Particle.ASH, top.clone().add(0, 3, 0), 20, 3, 3, 3, 0.02);
                    Fx.spawn(Particle.LAVA, top, 3, 0.5, 0.2, 0.5, 0);
                    Fx.dust(top.clone().add(Fx.rnd(-0.8, 0.8), 0.3, Fx.rnd(-0.8, 0.8)), 0xFF5A00, 2.0f, 4, 0.4);
                }
                if (i >= 14 && i < life / 2 - 8 && i % 4 == 0) launch(c, top, base);
                return true;
            }, () -> { Fx.burst(top, 0xD9420B, 4.0, 60); Fx.blocks(top, Material.BASALT, 70, 2.5); Fx.play(base, "block.basalt.break", 1.8f, 0.5f); });
            return true;
        }

        private static void launch(Ctx c, Location top, Location base) {
            List<LivingEntity> foes = new ArrayList<>(c.foes(base, 22));
            Location target;
            if (!foes.isEmpty() && Fx.rnd() < 0.65) {
                LivingEntity f = foes.get((int) (Fx.rnd() * foes.size()));
                target = f.getLocation().add(f.getVelocity().multiply(10));
            } else {
                double a = Fx.rnd() * Math.PI * 2, r = 4 + Fx.rnd() * 11;
                target = base.clone().add(Math.cos(a) * r, 0, Math.sin(a) * r);
            }
            target = Fx.ground(target);
            final Location land = target;
            final int n = 22;
            double g = 0.06;
            Vector v = new Vector((land.getX() - top.getX()) / n, 0, (land.getZ() - top.getZ()) / n);
            v.setY((land.getY() - top.getY() + g * n * (n + 1) / 2.0) / n);
            Fx.play(top, "entity.blaze.shoot", 1.6f, 0.5f);
            Fx.play(top, "entity.generic.explode", 0.8f, 1.3f);
            Fx.burst(top, 0xFF5A00, 1.2, 14);
            Bolt.of(c.p, top.clone(), v.clone().normalize(), v.length(), 60, 0.4).gravity(g).ghost()
                .trail(q -> { Fx.spawn(Particle.FLAME, q, 2, 0.15, 0.15, 0.15, 0.01); Fx.dust(q, 0xFF5A00, 2.0f, 2, 0.15); Fx.spawn(Particle.LARGE_SMOKE, q, 1, 0.1, 0.1, 0.1, 0.01); })
                .onEnd(at -> {
                    Location hit = Fx.ground(at);
                    Fx.burst(hit.clone().add(0, 0.5, 0), 0xFF5A00, 2.8, 50);
                    Fx.spawn(Particle.EXPLOSION, hit, 2, 0.5, 0.2, 0.5, 0);
                    Fx.blocks(hit, Material.MAGMA_BLOCK, 24, 0.8);
                    Fx.play(hit, "entity.generic.explode", 1.2f, 0.8f);
                    for (LivingEntity f : c.foes(hit, 3.2)) { c.hurt(f, 2.5); f.setFireTicks(80); Combat.away(hit, f, 0.9, 0.5); }
                }).launch();
            Sched.loop(2, n / 2, i -> {
                double r = 3.0 * (1.0 - i / (n / 2.0)) + 0.5;
                Fx.ring(land.clone().add(0, 0.1, 0), r, 18, q -> Fx.dust(q, 0xFFD24A, 1.3f));
                return true;
            });
        }
    }

    // =====================================================================================  CINDER
    static final class Cinder extends Gem {
        private final Map<UUID, Integer> tiles = new HashMap<>();

        Cinder() {
            super("cinder", "Cinder", 0xB9AFA7, "✺", Role.ARTILLERY, Material.CHARCOAL,
                "Light the fuse. Walk away. Count to three.",
                new Passive("Ember Trail", "Sprinting scatters glowing embers behind you. Enemies who touch one are scorched for 0.5 hearts and gain an Ember mark."),
                new Ability("Cinder Darts", "➶", Material.ARROW, Kind.ASSAULT, 18,
                    "Throw three smouldering darts in a fan. Each deals 1 heart and plants an Ember mark on its target, up to five per enemy.", Cinder::darts),
                new Ability("Flashpoint", "✸", Material.FLINT_AND_STEEL, Kind.ASSAULT, 55,
                    "Ignite every Ember within 25 blocks at once. Each mark detonates for 1 heart apiece (6 hearts on a full stack) and every target shaves 10% off the cooldown.", Cinder::flashpoint),
                new Ability("Pyroclastic Flow", "≋", Material.COAL_BLOCK, Kind.CATACLYSM, 250,
                    "Release a rolling wall of ash and fire that sweeps 26 blocks forward, searing and carrying everyone in it. Each enemy it touches is branded with Embers and detonated at the end.", Cinder::flow));
        }

        @Override public void tick(Player p, GemState s) {
            if (!p.isSprinting() || !p.isOnGround()) return;
            UUID id = p.getUniqueId();
            int n = tiles.getOrDefault(id, 0);
            if (n >= 7) return;
            tiles.put(id, n + 1);
            Location at = Fx.ground(p.getLocation());
            Set<UUID> marked = new HashSet<>();
            Sched.loop(4, 16, i -> {
                Fx.disc(at.clone().add(0, 0.05, 0), 1.0, 2, 8, q -> { if (Fx.rnd() < 0.5) Fx.spawn(Particle.SMALL_FLAME, q, 1, 0.05, 0.05, 0.05, 0.005); else Fx.dust(q, 0xFF7A1A, 0.95f); });
                Fx.spawn(Particle.ASH, at, 2, 0.4, 0.2, 0.4, 0.0);
                for (LivingEntity f : Combat.foes(p, at.clone().add(0, 0.5, 0), 1.3))
                    if (marked.add(f.getUniqueId())) {
                        Combat.hurt(p, f, 0.5);
                        StatusEngine.apply(f, Status.MARK, 160, 1, 0, p);
                        Fx.burst(Kit.mid(f), 0xFF7A1A, 0.8, 10);
                    }
                return true;
            }, () -> tiles.merge(id, -1, Integer::sum));
        }

        @Override public void onUnequip(Player p) { tiles.remove(p.getUniqueId()); }

        static boolean darts(Ctx c) {
            Fx.play(c.feet(), "entity.blaze.shoot", 1f, 1.7f);
            Fx.play(c.feet(), "entity.arrow.shoot", 1f, 1.4f);
            for (int a = -1; a <= 1; a++) {
                Vector d = c.dir().rotateAroundY(Math.toRadians(a * 9.0));
                Bolt.of(c.p, c.eye().add(d.clone().multiply(0.7)).subtract(0, 0.2, 0), d, 1.8, 26, 0.45)
                    .trail(q -> { Fx.spawn(Particle.SMALL_FLAME, q, 1, 0.02, 0.02, 0.02, 0); Fx.dust(q, 0xFF7A1A, 0.9f); if (Fx.rnd() < 0.2) Fx.spawn(Particle.ASH, q, 1, 0.05, 0.05, 0.05, 0); })
                    .onEntity((at, e) -> {
                        c.hurt(e, 1.0);
                        StatusEngine.apply(e, Status.MARK, 160, 1, 0, c.p);
                        Fx.burst(at, 0xFF7A1A, 0.7, 10);
                        Fx.play(at, "block.fire.extinguish", 0.8f, 1.8f);
                    })
                    .onBlock(at -> Fx.spawn(Particle.SMALL_FLAME, at, 6, 0.1, 0.1, 0.1, 0.02))
                    .launch();
            }
            return true;
        }

        static boolean flashpoint(Ctx c) {
            List<LivingEntity> marked = new ArrayList<>();
            for (LivingEntity f : c.foes(c.feet(), 25)) if (StatusEngine.stacks(f, Status.MARK) > 0) marked.add(f);
            if (marked.isEmpty()) return c.fail("No Embers to ignite");
            Fx.play(c.feet(), "item.flintandsteel.use", 1.2f, 0.8f);
            for (int k = 0; k < marked.size(); k++) {
                final LivingEntity f = marked.get(k);
                final int n = StatusEngine.stacks(f, Status.MARK);
                Sched.later(1 + k * 2L, () -> {
                    if (!f.isValid()) return;
                    Location m = Kit.mid(f);
                    Fx.line(c.chest(), m, 0.4, q -> { Fx.dust(q, 0xFF7A1A, 1.2f); if (Fx.rnd() < 0.3) Fx.spawn(Particle.FLAME, q, 1, 0, 0, 0, 0.01); });
                    c.hurt(f, 1.0 * n + (n >= 5 ? 1.0 : 0.0));
                    StatusEngine.clear(f, Status.MARK);
                    if (n >= 3) f.setFireTicks(80);
                    Combat.shove(f, new Vector(0, 0.35 + 0.1 * n, 0));
                    Fx.burst(m, 0xFF7A1A, 1.0 + n * 0.4, 20 + n * 6);
                    Fx.spawn(Particle.EXPLOSION, m, 1, 0, 0, 0, 0);
                    Fx.play(m, "entity.generic.explode", 0.9f, 1.4f);
                });
            }
            c.refund(Math.min(0.5, 0.1 * marked.size()));
            return true;
        }

        static boolean flow(Ctx c) {
            Player p = c.p;
            Vector dir = c.flat();
            Vector side = dir.clone().crossProduct(new Vector(0, 1, 0)).normalize();
            Location start = p.getLocation().add(dir.clone().multiply(2));
            Map<UUID, Integer> touched = new HashMap<>();
            Fx.play(start, "entity.ender_dragon.growl", 1.2f, 0.5f);
            Fx.play(start, "entity.blaze.ambient", 1.6f, 0.5f);
            final int total = AbilityScope.dur(65);
            Sched.loop(1, total, i -> {
                if (!c.alive()) return false;
                Location front = start.clone().add(dir.clone().multiply(i * 0.4));
                for (double u = -5.5; u <= 5.5; u += 0.75) {
                    Location col = Fx.ground(front.clone().add(side.clone().multiply(u)).add(dir.clone().multiply(Math.sin(u * 0.9 + i * 0.3) * 0.5)));
                    for (int k = 0; k < 4; k++) {
                        double h = Fx.rnd() * 5.0;
                        Location q = col.clone().add(Fx.rnd(-0.4, 0.4), h, Fx.rnd(-0.6, 0.2));
                        if (h < 1.6 && Fx.rnd() < 0.7) Fx.spawn(Particle.FLAME, q, 1, 0.1, 0.1, 0.1, 0.02);
                        else Fx.dust(q, h > 3.2 ? 0x2B2B2B : 0x5C5C5C, 2.0f);
                    }
                    if (Fx.rnd() < 0.3) Fx.spawn(Particle.LARGE_SMOKE, col.clone().add(0, 2.5 + Fx.rnd() * 2, 0), 1, 0.2, 0.2, 0.2, 0.02);
                    if (Fx.rnd() < 0.1) Fx.spawn(Particle.LAVA, col.clone().add(0, 0.6, 0), 1, 0.2, 0.2, 0.2, 0);
                }
                if (i % 8 == 0) Fx.play(front, "block.fire.ambient", 1.6f, 0.5f);
                for (LivingEntity f : c.foes(front.clone().add(0, 2, 0), 6.8)) {
                    Vector rel = f.getLocation().toVector().subtract(front.toVector());
                    if (Math.abs(rel.dot(side)) > 5.9 || Math.abs(rel.dot(dir)) > 1.9 || rel.getY() > 5.5) continue;
                    if (!touched.containsKey(f.getUniqueId())) { c.hurt(f, 2.0); touched.put(f.getUniqueId(), 0); }
                    f.setFireTicks(60);
                    Combat.shove(f, dir.clone().multiply(0.55).setY(0.12));
                    if (i % 10 == 0) { c.hurt(f, 0.6); StatusEngine.apply(f, Status.MARK, 200, 1, 0, p); }
                }
                return true;
            }, () -> {
                for (UUID id : touched.keySet()) {
                    Entity e = Bukkit.getEntity(id);
                    if (!(e instanceof LivingEntity f) || !f.isValid()) continue;
                    int n = StatusEngine.stacks(f, Status.MARK);
                    if (n <= 0) continue;
                    Location m = Kit.mid(f);
                    c.hurt(f, 1.0 * n);
                    StatusEngine.clear(f, Status.MARK);
                    Fx.burst(m, 0xFF7A1A, 1.6 + n * 0.3, 30);
                    Fx.spawn(Particle.EXPLOSION, m, 1, 0, 0, 0, 0);
                    Fx.play(m, "entity.generic.explode", 1f, 1.1f);
                }
            });
            return true;
        }
    }

    // =====================================================================================  VAPOR
    static final class Vapor extends Gem {
        private static final Map<UUID, Double> PRESSURE = new HashMap<>();
        private static final Map<UUID, Long> VENT_CD = new HashMap<>();

        Vapor() {
            super("vapor", "Vapor", 0xCFE8F0, "♨", Role.VANGUARD, Material.CAMPFIRE,
                "Pressure always finds a way out.",
                new Passive("Pressure Valve", "Damage you take builds Pressure. At 100% the valve blows: nearby enemies are blasted away, every negative status on you is purged, and the gauge resets."),
                new Ability("Steam Jet", "➤", Material.WHITE_CANDLE, Kind.MOBILITY, 26,
                    "Rocket through the air on a fully steerable jet of steam for about a second, scalding anything you pass through. Adds Pressure.", Vapor::jet),
                new Ability("Scald Burst", "☁", Material.POTION, Kind.ASSAULT, 60,
                    "Vent a cone of scalding steam for 2 hearts. Victims are shoved back and can barely heal for 8 seconds.", Vapor::burst),
                new Ability("Geyser Field", "♨", Material.BUBBLE_CORAL_BLOCK, Kind.CATACLYSM, 245,
                    "For 9 seconds a geyser bubbles up beneath every nearby enemy. After a short warning each one erupts for 2.5 hearts, launching them skyward. Keep moving.", Vapor::field));
        }

        static void addPressure(Player p, double n) {
            double v = Math.min(100.0, PRESSURE.getOrDefault(p.getUniqueId(), 0.0) + n);
            PRESSURE.put(p.getUniqueId(), v);
            if (v >= 100.0) vent(p);
        }

        private static void vent(Player p) {
            UUID id = p.getUniqueId();
            long now = System.currentTimeMillis();
            if (VENT_CD.getOrDefault(id, 0L) > now) { PRESSURE.put(id, 90.0); return; }
            VENT_CD.put(id, now + 8000L);
            PRESSURE.put(id, 0.0);
            StatusEngine.cleanse(p);
            Location at = p.getLocation().add(0, 1, 0);
            Fx.burst(at, 0xFFFFFF, 3.2, 60);
            Fx.spawn(Particle.CLOUD, at, 70, 1.2, 0.8, 1.2, 0.15);
            Fx.play(at, "block.fire.extinguish", 1.6f, 0.5f);
            Fx.play(at, "entity.generic.explode", 0.7f, 1.7f);
            Fx.shock(p.getLocation(), 6, 5, 0xE6F4FF, Material.WHITE_CONCRETE);
            for (LivingEntity f : Combat.foes(p, at, 5.5)) { Combat.hurt(p, f, 1.0); Combat.away(at, f, 1.5, 0.55); }
        }

        @Override public void onDamaged(Player p, EntityDamageEvent e) { Sched.later(1, () -> addPressure(p, e.getFinalDamage() * 7)); }

        @Override public void tick(Player p, GemState s) {
            UUID id = p.getUniqueId();
            double v = PRESSURE.getOrDefault(id, 0.0);
            if (v > 0) PRESSURE.put(id, Math.max(0, v - 3));
            if (v > 70) Fx.spawn(Particle.CLOUD, p.getLocation().add(0, 1.9, 0), 2, 0.2, 0.1, 0.2, 0.02);
        }

        @Override public Component meter(Player p) {
            double v = PRESSURE.getOrDefault(p.getUniqueId(), 0.0);
            if (v < 1) return null;
            return Txt.join(Txt.t("♨ ", 0xCFE8F0), Txt.t(Txt.bar(v / 100.0, 6), v > 75 ? 0xFF8A5C : 0xCFE8F0));
        }

        @Override public void onUnequip(Player p) { PRESSURE.remove(p.getUniqueId()); }

        static boolean jet(Ctx c) {
            Player p = c.p;
            Set<UUID> scalded = new HashSet<>();
            Fx.play(p.getLocation(), "block.fire.extinguish", 1.5f, 0.6f);
            Fx.play(p.getLocation(), "entity.breeze.jump", 1.2f, 0.7f);
            Mods.setFor(p, Attribute.FALL_DAMAGE_MULTIPLIER, "vapor_jet", -1.0, Operation.MULTIPLY_SCALAR_1, 60);
            Sched.loop(1, 18, i -> {
                if (!c.alive()) return false;
                Vector d = p.getLocation().getDirection().normalize();
                p.setVelocity(d.clone().multiply(0.95 - i * 0.012));
                p.setFallDistance(0f);
                Location b = p.getLocation().add(0, 0.9, 0);
                Fx.spawn(Particle.CLOUD, b.clone().subtract(d.clone().multiply(0.7)), 7, 0.25, 0.25, 0.25, 0.03);
                Fx.spawn(Particle.CAMPFIRE_COSY_SMOKE, b.clone().subtract(d.clone().multiply(0.9)), 1, 0.15, 0.15, 0.15, 0.02);
                Fx.ring(b.clone().subtract(d.clone().multiply(1.1)), d, 0.55, 8, i * 0.6, q -> Fx.dust(q, 0xFFFFFF, 1.2f));
                for (LivingEntity f : c.foes(b, 1.8)) {
                    if (!scalded.add(f.getUniqueId())) continue;
                    c.hurt(f, 1.0);
                    StatusEngine.apply(f, Status.ANTIHEAL, 100, 1, 0.5, p);
                    Combat.shove(f, d.clone().crossProduct(new Vector(0, 1, 0)).normalize().multiply(0.7).setY(0.3));
                    Fx.spawn(Particle.CLOUD, Kit.mid(f), 14, 0.3, 0.4, 0.3, 0.05);
                }
                return true;
            }, () -> addPressure(p, 20));
            return true;
        }

        static boolean burst(Ctx c) {
            Player p = c.p;
            Location o = c.eye().subtract(0, 0.3, 0);
            Vector d = c.dir();
            Fx.play(o, "block.fire.extinguish", 1.6f, 0.5f);
            Fx.play(o, "entity.breeze.wind_burst", 1.2f, 1.4f);
            Sched.loop(1, 6, i -> {
                double dist = 1.5 + i * 1.3, rad = dist * Math.tan(Math.toRadians(35));
                Fx.ring(o.clone().add(d.clone().multiply(dist)), d, rad, (int) (10 + rad * 6), i * 0.4, q -> {
                    Fx.spawn(Particle.CLOUD, q, 1, 0.1, 0.1, 0.1, 0.02);
                    Fx.dust(q, 0xF4FBFF, 1.4f);
                });
                return true;
            });
            for (LivingEntity f : Combat.foesCone(p, o, d, 9.5, 35)) {
                c.hurt(f, 2.0);
                StatusEngine.apply(f, Status.ANTIHEAL, 160, 1, 0.6, p);
                Combat.away(p.getLocation(), f, 0.9, 0.3);
                Fx.spawn(Particle.CLOUD, Kit.mid(f), 20, 0.4, 0.5, 0.4, 0.06);
            }
            addPressure(p, 25);
            return true;
        }

        static boolean field(Ctx c) {
            Player p = c.p;
            Fx.play(p.getLocation(), "block.bubble_column.upwards_ambient", 1.6f, 0.5f);
            Kit.timer(p, Txt.b("♨  GEYSER FIELD", 0xCFE8F0), BossBar.Color.WHITE, 180, c::alive);
            Sched.loop(24, 8, i -> {
                if (!c.alive()) return false;
                List<LivingEntity> foes = new ArrayList<>(c.foes(p.getLocation(), 22));
                foes.sort(Comparator.comparingDouble(f -> f.getLocation().distanceSquared(p.getLocation())));
                for (LivingEntity f : foes.subList(0, Math.min(6, foes.size()))) {
                    Location spot = Fx.ground(f.getLocation());
                    Fx.play(spot, "block.lava.pop", 1.2f, 1.8f);
                    Sched.loop(2, 9, k -> {
                        Fx.ring(spot.clone().add(0, 0.1, 0), 1.9 - k * 0.15, 14, k * 0.5, q -> Fx.dust(q, k % 2 == 0 ? 0xFFFFFF : 0xCFE8F0, 1.3f));
                        Fx.spawn(Particle.BUBBLE_POP, spot.clone().add(0, 0.2, 0), 3, 0.7, 0.05, 0.7, 0);
                        return true;
                    }, () -> {
                        Fx.play(spot, "entity.generic.explode", 1.0f, 1.6f);
                        Fx.play(spot, "block.fire.extinguish", 1.5f, 0.6f);
                        Sched.loop(1, 8, k -> {
                            Fx.column(spot, 1.5 + k * 1.2, 0.45, q -> { Fx.spawn(Particle.CLOUD, q, 1, 0.3, 0.1, 0.3, 0.03); Fx.dust(q, 0xFFFFFF, 1.6f); });
                            return true;
                        });
                        for (LivingEntity v : c.foes(spot.clone().add(0, 1, 0), 2.1)) {
                            c.hurt(v, 2.5);
                            Combat.shove(v, new Vector(0, 1.3, 0));
                            StatusEngine.apply(v, Status.ANTIHEAL, 100, 1, 0.5, p);
                            Mods.setFor(v, Attribute.FALL_DAMAGE_MULTIPLIER, "vapor_soft", -0.7, Operation.MULTIPLY_SCALAR_1, 70);
                        }
                    });
                }
                return true;
            });
            return true;
        }
    }
}
