package com.elementalgems.gems;

import com.elementalgems.ElementalGemsPlugin;
import com.elementalgems.core.*;
import com.elementalgems.fx.*;
import com.elementalgems.ui.Txt;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier.Operation;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.*;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.util.Vector;

import java.util.*;

/** Weather and storm gems: Tide, Gale, Volt, Glacier. */
public final class TempestGems {
    private TempestGems() { }

    public static List<Gem> all() { return List.of(new Tide(), new Gale(), new Volt(), new Glacier()); }

    private static Location bez(World w, Vector a, Vector b, Vector c, Vector d, double t) {
        double u = 1 - t;
        return new Location(w,
            u * u * u * a.getX() + 3 * u * u * t * b.getX() + 3 * u * t * t * c.getX() + t * t * t * d.getX(),
            u * u * u * a.getY() + 3 * u * u * t * b.getY() + 3 * u * t * t * c.getY() + t * t * t * d.getY(),
            u * u * u * a.getZ() + 3 * u * u * t * b.getZ() + 3 * u * t * t * c.getZ() + t * t * t * d.getZ());
    }

    // =====================================================================================  TIDE
    static final class Tide extends Gem {
        Tide() {
            super("tide", "Tide", 0x25DFFF, "◈", Role.SKIRMISHER, Material.HEART_OF_THE_SEA,
                "Rain, rip currents and the crushing pressure of the deep.",
                new Passive("Tidal Skin", "In water or rain you swim at full speed, move 22% faster, never run out of breath and slowly regenerate."),
                new Ability("Riptide Lunge", "➤", Material.TRIDENT, Kind.MOBILITY, 28,
                    "Rocket forward inside a spiralling jet of water, sweeping every foe aside for 2 hearts. Each enemy struck shaves 25% off the remaining cooldown.", Tide::lunge),
                new Ability("Hydro Prison", "◎", Material.PRISMARINE_CRYSTALS, Kind.CONTROL, 80,
                    "Seal a target inside a floating water sphere. They are lifted, helpless and slowly drowned for 2.8 seconds, then the bubble bursts and slams them down.", Tide::prison),
                new Ability("Leviathan", "≋", Material.NAUTILUS_SHELL, Kind.CATACLYSM, 240,
                    "Call a colossal sea serpent from the sky. It dives through the battlefield dragging enemies along, then crashes down in a devastating tidal blast.", Tide::leviathan));
        }

        @Override public void tick(Player p, GemState s) {
            World w = p.getWorld();
            boolean wet = p.isInWater() || (w.hasStorm() && p.getEyeLocation().getBlock().getLightFromSky() >= 14);
            if (!wet) return;
            Mods.setFor(p, Attribute.MOVEMENT_SPEED, "tide_skin", 0.22, Operation.MULTIPLY_SCALAR_1, 22);
            Mods.setFor(p, Attribute.WATER_MOVEMENT_EFFICIENCY, "tide_skin", 1.0, Operation.ADD_NUMBER, 22);
            p.setRemainingAir(p.getMaximumAir());
            Combat.heal(p, 0.35);
            Fx.spawn(Particle.FALLING_WATER, p.getLocation().add(0, 1.9, 0), 2, 0.3, 0.05, 0.3, 0);
        }

        @Override public void onUnequip(Player p) {
            Mods.clear(p, Attribute.MOVEMENT_SPEED, "tide_skin");
            Mods.clear(p, Attribute.WATER_MOVEMENT_EFFICIENCY, "tide_skin");
        }

        static boolean lunge(Ctx c) {
            Player p = c.p;
            Vector dir = c.dir();
            Set<UUID> struck = new HashSet<>();
            Fx.play(p.getLocation(), "item.trident.riptide_2", 1f, 1f);
            Fx.play(p.getLocation(), "entity.dolphin.jump", 1f, 0.9f);
            p.setFireTicks(0);
            Kit.dash(p, dir, p.isInWater() ? 1.9 : 1.5, 9, 0.22, i -> {
                Location body = p.getLocation().add(0, 0.9, 0);
                Fx.helix(body, dir.clone().multiply(-1), 3.4, 0.85, 1.3, i * 0.8, 16, q -> Fx.dust(q, i % 2 == 0 ? 0x25DFFF : 0xBFF4FF, 1.15f));
                Fx.spawn(Particle.SPLASH, body, 10, 0.4, 0.4, 0.4, 0.1);
                Fx.spawn(Particle.BUBBLE_POP, body, 3, 0.3, 0.3, 0.3, 0.02);
                for (LivingEntity f : c.foes(body, 1.9)) {
                    if (!struck.add(f.getUniqueId())) continue;
                    c.hurt(f, 2.0);
                    Vector side = dir.clone().crossProduct(new Vector(0, 1, 0)).normalize();
                    double sign = side.dot(f.getLocation().toVector().subtract(p.getLocation().toVector())) >= 0 ? 1 : -1;
                    Combat.shove(f, side.multiply(sign * 0.9).add(dir.clone().multiply(0.45)).setY(0.38));
                    c.refund(0.25);
                    Fx.burst(Kit.mid(f), 0x25DFFF, 1.0, 14);
                    Fx.play(f.getLocation(), "entity.player.splash.high_speed", 0.9f, 1.2f);
                }
                if (i == 8) { Fx.ring(p.getLocation().add(0, 0.2, 0), 1.6, 18, q -> Fx.spawn(Particle.SPLASH, q, 3, 0.1, 0.1, 0.1, 0.2)); }
            });
            return true;
        }

        static boolean prison(Ctx c) {
            LivingEntity t = c.aim(26);
            if (t == null) return c.fail("No target in sight");
            Player p = c.p;
            int dur = AbilityScope.dur(56);
            StatusEngine.applyExact(t, Status.STUN, dur, 1, 0.0, p);
            StatusEngine.applyExact(t, Status.WEIGHTLESS, dur, 1, 0.0, p);
            double startY = t.getLocation().getY(), r = Math.max(1.35, t.getWidth() + 0.9);
            Fx.play(t.getLocation(), "block.bubble_column.whirlpool_inside", 1.2f, 1.1f);
            Fx.play(t.getLocation(), "entity.elder_guardian.curse", 0.6f, 1.7f);
            Sched.loop(1, dur, i -> {
                if (!t.isValid() || t.isDead()) return false;
                Location m = Kit.mid(t);
                t.setVelocity(new Vector(0, t.getLocation().getY() < startY + 2.6 ? 0.14 : 0.0, 0));
                if (t instanceof Player tp) tp.setRemainingAir(0);
                Fx.sphere(m, r, 22, q -> Fx.dust(q, i % 3 == 0 ? 0xBFF4FF : 0x2EA8E6, 1.0f));
                if (i % 4 == 0) Fx.spawn(Particle.BUBBLE_POP, m, 6, r * 0.5, r * 0.5, r * 0.5, 0.02);
                if (i % 14 == 7) {
                    c.hurt(t, 0.55);
                    Fx.spawn(Particle.SPLASH, m, 24, 0.3, 0.5, 0.3, 0.2);
                    Fx.play(m, "entity.generic.swim", 0.8f, 0.8f);
                }
                return true;
            }, () -> {
                if (!t.isValid()) return;
                Location m = Kit.mid(t);
                c.hurt(t, 1.2);
                Fx.burst(m, 0x2EA8E6, 2.4, 40);
                Fx.spawn(Particle.SPLASH, m, 80, 1, 1, 1, 0.3);
                Fx.play(m, "entity.generic.splash", 1.3f, 0.8f);
                Combat.shove(t, new Vector(0, -0.9, 0));
            });
            return true;
        }

        static boolean leviathan(Ctx c) {
            Player p = c.p;
            World w = p.getWorld();
            Location target = c.aimPoint(34);
            Vector dir = Kit.horizontal(target.toVector().subtract(p.getLocation().toVector()));
            Vector p0 = p.getEyeLocation().toVector().add(dir.clone().multiply(-7)).add(new Vector(0, 17, 0));
            Vector p1 = p0.clone().add(dir.clone().multiply(15)).add(new Vector(0, 9, 0));
            Vector p2 = target.toVector().add(dir.clone().multiply(-6)).add(new Vector(0, 15, 0));
            Vector p3 = target.toVector();
            final int total = AbilityScope.dur(48);
            Deque<Location> trail = new ArrayDeque<>();
            Set<UUID> hit = new HashSet<>();
            Fx.play(p.getLocation(), "entity.ender_dragon.growl", 1.2f, 1.5f);
            Fx.play(p.getLocation(), "entity.elder_guardian.curse", 1.2f, 0.6f);
            Location[] last = {bez(w, p0, p1, p2, p3, 0)};
            Sched.loop(1, total + 1, i -> {
                if (!c.alive()) return false;
                double t = Math.min(1.0, i / (double) total);
                Location head = bez(w, p0, p1, p2, p3, t);
                Vector fwd = head.toVector().subtract(last[0].toVector());
                if (fwd.lengthSquared() > 1e-4) fwd.normalize(); else fwd = new Vector(0, -1, 0);
                last[0] = head.clone();
                trail.addFirst(head.clone());
                while (trail.size() > 22) trail.removeLast();
                List<Location> pts = new ArrayList<>(trail);
                for (int k = 0; k < pts.size(); k++) {
                    Location seg = pts.get(k);
                    Vector tan = k + 1 < pts.size() ? seg.toVector().subtract(pts.get(k + 1).toVector()) : fwd.clone();
                    if (tan.lengthSquared() < 1e-4) tan = fwd.clone();
                    double rad = 1.3 - 1.08 * k / 21.0;
                    int col = Fx.lerp(0xB8F7FF, 0x1E6FD0, k / 21.0);
                    Fx.ring(seg, tan.clone().normalize(), rad, 7, i * 0.5 + k * 0.4, q -> Fx.dust(q, col, 1.25f));
                }
                Fx.sphere(head, 1.2, 14, q -> Fx.dust(q, 0xE6FCFF, 1.3f));
                Vector side = fwd.clone().crossProduct(new Vector(0, 1, 0));
                if (side.lengthSquared() > 1e-4) {
                    side.normalize().multiply(0.55);
                    Location eye = head.clone().add(fwd.clone().multiply(0.8));
                    Fx.dust(eye.clone().add(side), 0xFFFFFF, 2.0f);
                    Fx.dust(eye.clone().subtract(side), 0xFFFFFF, 2.0f);
                }
                Fx.spawn(Particle.FALLING_WATER, head, 8, 0.7, 0.7, 0.7, 0);
                Fx.spawn(Particle.SPLASH, head, 6, 0.8, 0.8, 0.8, 0.1);
                if (i % 6 == 0) Fx.play(head, "entity.dolphin.splash", 1.4f, 0.6f);
                for (LivingEntity f : c.foes(head, 3.0)) {
                    if (hit.add(f.getUniqueId())) { c.hurt(f, 1.5); Fx.play(f.getLocation(), "entity.player.splash.high_speed", 1f, 0.8f); }
                    Combat.shove(f, fwd.clone().multiply(0.8).setY(0.25));
                }
                if (i == total) crash(c, head);
                return true;
            });
            return true;
        }

        private static void crash(Ctx c, Location at) {
            Fx.shock(at, 9, 8, 0x4CC9F0, Material.PRISMARINE);
            Fx.burst(at.clone().add(0, 1, 0), 0x6FE0FF, 4.5, 90);
            Fx.spawn(Particle.SPLASH, at, 300, 3, 1.5, 3, 0.4);
            Fx.spawn(Particle.BUBBLE_POP, at, 60, 3, 1, 3, 0.1);
            Fx.play(at, "entity.generic.explode", 1.5f, 0.6f);
            Fx.play(at, "entity.generic.splash", 1.6f, 0.5f);
            Fx.play(at, "block.conduit.deactivate", 1.5f, 0.6f);
            Set<UUID> pushed = new HashSet<>();
            for (LivingEntity f : c.foes(at, 7)) { c.hurt(f, 3.0); Combat.away(at, f, 1.5, 0.9); pushed.add(f.getUniqueId()); }
            Sched.loop(1, 10, i -> {
                double r = 7 + i * 0.7;
                Fx.ring(Fx.ground(at), r, (int) (r * 6), q -> Fx.dust(q, 0xB8F7FF, 1.1f));
                for (LivingEntity f : c.foes(at, r + 1)) if (pushed.add(f.getUniqueId())) Combat.away(at, f, 1.1, 0.35);
                return true;
            });
        }
    }

    // =====================================================================================  GALE
    static final class Gale extends Gem {
        private final Set<UUID> enabled = new HashSet<>();
        private final Map<UUID, Long> ready = new HashMap<>();

        Gale() {
            super("gale", "Gale", 0xEAF7FF, "✧", Role.SKIRMISHER, Material.PHANTOM_MEMBRANE,
                "Pressure fronts, jet streams and the roar before a storm.",
                new Passive("Updraft", "Press jump in mid-air to double jump, launching yourself in your look direction. Fall damage is halved. Recharges every 2.6 seconds."),
                new Ability("Compression Burst", "✺", Material.WIND_CHARGE, Kind.ASSAULT, 24,
                    "Fire a ball of compressed air that detonates on contact. Everything nearby is hurled away for 1.5 hearts, enemy projectiles are swatted aside, and standing close to the blast launches you too.", Gale::burst),
                new Ability("Wall of Wind", "▥", Material.FEATHER, Kind.DEFENSE, 70,
                    "Raise a roaring wall of wind for 5.5 seconds. Enemy arrows, tridents and pearls are destroyed on contact and enemies are blown back; you and your allies pass through freely.", Gale::wall),
                new Ability("Tempest Cyclones", "⟲", Material.BREEZE_ROD, Kind.CATACLYSM, 240,
                    "Unleash three roaming cyclones that spiral outward, then hunt the nearest enemies. Anything caught is lifted, spun and finally flung away, with fall damage softened.", Gale::cyclones));
        }

        @Override public void tick(Player p, GemState s) {
            GameMode gm = p.getGameMode();
            if ((gm == GameMode.SURVIVAL || gm == GameMode.ADVENTURE) && !p.getAllowFlight() && p.isOnGround()) {
                p.setAllowFlight(true);
                enabled.add(p.getUniqueId());
            }
        }

        @Override public void onUnequip(Player p) {
            if (enabled.remove(p.getUniqueId())) {
                GameMode gm = p.getGameMode();
                if (gm == GameMode.SURVIVAL || gm == GameMode.ADVENTURE) { p.setFlying(false); p.setAllowFlight(false); }
            }
        }

        @Override public void onDamaged(Player p, EntityDamageEvent e) {
            if (e.getCause() == EntityDamageEvent.DamageCause.FALL) e.setDamage(e.getDamage() * 0.5);
        }

        @Override public boolean onFlightToggle(Player p) {
            UUID id = p.getUniqueId();
            if (!enabled.contains(id)) return false;
            long now = System.currentTimeMillis();
            if (ready.getOrDefault(id, 0L) > now) return true;
            ready.put(id, now + 2600L);
            p.setFlying(false);
            p.setAllowFlight(false);
            Vector look = p.getLocation().getDirection().setY(0);
            Vector v = look.lengthSquared() > 0.01 ? look.normalize().multiply(0.42) : new Vector();
            p.setVelocity(v.setY(0.92));
            p.setFallDistance(0f);
            Location feet = p.getLocation();
            Fx.play(feet, "entity.breeze.jump", 1f, 1.3f);
            Fx.ring(feet.clone().add(0, 0.2, 0), 1.0, 16, q -> Fx.spawn(Particle.CLOUD, q, 1, 0.05, 0.02, 0.05, 0.08));
            Fx.sphere(feet.clone().add(0, 0.3, 0), 0.9, 14, q -> Fx.dust(q, 0xFFFFFF, 1.2f));
            Sched.loop(2, 40, i -> {
                if (!p.isOnline()) return false;
                GemState st = ElementalGemsPlugin.get().active(p);
                if (st == null || !st.id().equals("gale")) return false;
                if (p.isOnGround()) { p.setAllowFlight(true); return false; }
                return true;
            });
            return true;
        }

        static boolean burst(Ctx c) {
            Fx.play(c.feet(), "entity.breeze.shoot", 1f, 1.3f);
            Vector d = c.dir();
            Bolt.of(c.p, c.eye().add(d.clone().multiply(0.8)), d, 1.5, 30, 0.8)
                .trail(q -> {
                    Fx.dust(q, 0xFFFFFF, 1.3f);
                    Fx.ring(q, d, 0.45, 5, q.getX() * 3, r -> Fx.dust(r, 0xCFE9FF, 0.9f));
                    Fx.spawn(Particle.CLOUD, q, 1, 0.05, 0.05, 0.05, 0.0);
                })
                .onEnd(at -> detonate(c, at))
                .launch();
            return true;
        }

        private static void detonate(Ctx c, Location at) {
            Player p = c.p;
            Fx.play(at, "entity.generic.explode", 0.9f, 1.7f);
            Fx.play(at, "entity.breeze.wind_burst", 1.3f, 0.9f);
            Fx.burst(at, 0xFFFFFF, 2.6, 36);
            Fx.spawn(Particle.GUST, at, 1, 0, 0, 0, 0);
            Sched.loop(1, 5, i -> { Fx.sphere(at, 1.2 + i * 1.1, 26, q -> Fx.dust(q, 0xE6F4FF, 1.4f)); return true; });
            for (LivingEntity f : c.foes(at, 5.3)) { c.hurt(f, 1.5); Combat.away(at, f, 1.5, 0.62); }
            Vector rel = p.getLocation().add(0, 1, 0).toVector().subtract(at.toVector());
            if (rel.lengthSquared() < 3.6 * 3.6) {
                if (rel.lengthSquared() < 0.01) rel = new Vector(0, 1, 0);
                p.setVelocity(rel.normalize().multiply(1.15).add(new Vector(0, 0.35, 0)));
                p.setFallDistance(0f);
            }
            for (Entity e : at.getWorld().getNearbyEntities(at, 5.5, 5.5, 5.5))
                if (e instanceof Projectile pr && !(pr.getShooter() instanceof Player sh && Combat.isAlly(p, sh)))
                    pr.setVelocity(pr.getLocation().toVector().subtract(at.toVector()).normalize().multiply(1.4));
        }

        static boolean wall(Ctx c) {
            Player p = c.p;
            Vector fwd = c.flat();
            Location center = p.getLocation().add(fwd.clone().multiply(4.5));
            Vector side = fwd.clone().crossProduct(new Vector(0, 1, 0)).normalize();
            double half = 4.5, height = 5.0;
            Fx.play(center, "entity.breeze.idle_air", 1.4f, 0.8f);
            Fx.play(center, "item.elytra.flying", 1.0f, 0.6f);
            Sched.loop(2, 55, i -> {
                if (!c.alive()) return false;
                for (double u = -half; u <= half; u += 0.9) for (double h = 0; h <= height; h += 0.9) {
                    double wave = Math.sin(i * 0.7 + u * 0.7 + h * 0.9) * 0.25;
                    Location q = center.clone().add(side.clone().multiply(u)).add(0, h, 0).add(fwd.clone().multiply(wave));
                    if (Fx.rnd() < 0.55) Fx.dust(q, ((int) ((u + h) * 10) & 1) == 0 ? 0xFFFFFF : 0xBFE3FF, 1.1f);
                    else if (Fx.rnd() < 0.12) Fx.spawn(Particle.CLOUD, q, 1, 0, 0, 0, 0.0);
                }
                for (Entity e : center.getWorld().getNearbyEntities(center.clone().add(0, height / 2, 0), half + 1.5, height / 2 + 1.5, half + 1.5)) {
                    Vector rel = e.getLocation().toVector().subtract(center.toVector());
                    double along = rel.dot(side), depth = rel.dot(fwd), up = rel.getY();
                    if (Math.abs(along) > half + 0.6 || up < -0.5 || up > height + 0.5 || Math.abs(depth) > 1.3) continue;
                    if (e instanceof Projectile pr) {
                        if (pr.getShooter() instanceof Player sh && Combat.isAlly(p, sh)) continue;
                        Fx.burst(pr.getLocation(), 0xFFFFFF, 0.6, 10);
                        pr.remove();
                    } else if (e instanceof LivingEntity le && Combat.valid(p, le)) {
                        Combat.shove(le, fwd.clone().multiply(depth >= 0 ? 0.95 : -0.95).setY(0.28));
                    }
                }
                return true;
            });
            return true;
        }

        static boolean cyclones(Ctx c) {
            Player p = c.p;
            Location origin = p.getLocation();
            Location[] cy = new Location[3];
            for (int k = 0; k < 3; k++) cy[k] = origin.clone().add(Math.cos(k * 2.094) * 2.0, 0, Math.sin(k * 2.094) * 2.0);
            Set<UUID> carried = new HashSet<>();
            Fx.play(origin, "entity.breeze.wind_burst", 1.6f, 0.5f);
            Fx.play(origin, "entity.phantom.flap", 1.5f, 0.5f);
            Material debris = origin.clone().subtract(0, 1, 0).getBlock().getType();
            if (!debris.isSolid()) debris = Material.DIRT;
            final Material dm = debris;
            Sched.loop(1, 130, i -> {
                if (!c.alive()) return false;
                for (int k = 0; k < 3; k++) {
                    Location at = cy[k];
                    LivingEntity tgt = pick(c, at, k);
                    Vector mv;
                    if (i < 14) mv = new Vector(Math.cos(k * 2.094 + i * 0.15), 0, Math.sin(k * 2.094 + i * 0.15)).multiply(0.35);
                    else if (tgt != null && tgt.getLocation().distanceSquared(at) > 2.0)
                        mv = tgt.getLocation().toVector().subtract(at.toVector()).setY(0).normalize().multiply(0.3);
                    else mv = c.flat().multiply(0.1);
                    at.add(mv);
                    at.setY(Fx.ground(at).getY());
                    for (double h = 0; h < 8; h += 0.8) {
                        double r = 0.5 + h * 0.3;
                        Fx.ring(at.clone().add(0, h, 0), r, 4, i * 0.55 + h * 0.9, q -> Fx.dust(q, 0xF2FAFF, 1.3f));
                    }
                    Fx.blocks(at.clone().add(0, 1 + Fx.rnd() * 5, 0), dm, 2, 0.6);
                    Fx.spawn(Particle.CLOUD, at.clone().add(0, 4, 0), 3, 1.4, 3.0, 1.4, 0.02);
                    if (i % 12 == k) Fx.play(at, "entity.breeze.idle_ground", 1.2f, 0.7f);
                    for (LivingEntity f : c.foes(at.clone().add(0, 4, 0), 4.6)) {
                        Vector toC = at.toVector().subtract(f.getLocation().toVector()).setY(0);
                        if (toC.length() > 3.1 || f.getLocation().getY() < at.getY() - 1 || f.getLocation().getY() > at.getY() + 9.5) continue;
                        Vector tang = new Vector(-toC.getZ(), 0, toC.getX());
                        if (tang.lengthSquared() > 1e-4) tang.normalize().multiply(0.28);
                        double rise = f.getLocation().getY() < at.getY() + 7.0 ? 0.52 : 0.1;
                        Vector pull = toC.lengthSquared() > 0.04 ? toC.normalize().multiply(0.12) : new Vector();
                        Combat.shove(f, pull.add(tang).setY(rise));
                        if (i % 10 == 0) c.hurt(f, 0.5);
                        carried.add(f.getUniqueId());
                    }
                }
                return true;
            }, () -> {
                for (int k = 0; k < 3; k++) {
                    Location at = cy[k];
                    Fx.burst(at.clone().add(0, 2, 0), 0xFFFFFF, 3.0, 40);
                    Fx.play(at, "entity.breeze.wind_burst", 1.4f, 0.7f);
                    for (LivingEntity f : c.foes(at.clone().add(0, 4, 0), 5.0)) {
                        if (!carried.contains(f.getUniqueId())) continue;
                        c.hurt(f, 1.0);
                        Combat.away(at, f, 1.4, 0.45);
                        Mods.setFor(f, Attribute.FALL_DAMAGE_MULTIPLIER, "gale_soft", -0.8, Operation.MULTIPLY_SCALAR_1, 80);
                    }
                }
            });
            return true;
        }

        private static LivingEntity pick(Ctx c, Location from, int k) {
            List<LivingEntity> list = new ArrayList<>(c.foes(from, 30));
            if (list.isEmpty()) return null;
            list.sort(Comparator.comparingDouble(e -> e.getLocation().distanceSquared(from)));
            return list.get(Math.min(k, list.size() - 1));
        }
    }

    // =====================================================================================  VOLT
    static final class Volt extends Gem {
        private static final Map<UUID, Double> CHARGE = new HashMap<>();
        private static final Set<UUID> AVATAR = new HashSet<>();

        Volt() {
            super("volt", "Volt", 0xFFF05A, "ϟ", Role.SKIRMISHER, Material.LIGHTNING_ROD,
                "A living capacitor: build the charge, then spend it all at once.",
                new Passive("Static Charge", "Sprinting builds up to 5 charges (twice as fast in rain). At full charge your next melee hit discharges, chaining 2 hearts of lightning through up to three enemies and stunning the first."),
                new Ability("Arc Bolt", "ϟ", Material.COPPER_INGOT, Kind.ASSAULT, 20,
                    "Snap lightning onto the target in your crosshair. It chains through up to five enemies, each hop weaker, briefly stunning everything it touches.", Volt::arc),
                new Ability("Rail Surge", "➤", Material.LIGHTNING_ROD, Kind.MOBILITY, 60,
                    "Blast along the ground as a bolt of lightning, shocking everyone you pass through for 1.5 hearts and stunning them. You keep a burst of extra speed afterwards.", Volt::rail),
                new Ability("Thunder Avatar", "⚡", Material.NETHER_STAR, Kind.TRANSFORM, 230,
                    "Become the storm for 9 seconds. You are much faster, every melee hit chains lightning to three more enemies, and the sky calls down a strike on your nearest foe every second. It ends in a stunning discharge.", Volt::avatar));
        }

        static void addCharge(Player p, double n) { CHARGE.merge(p.getUniqueId(), n, (a, b) -> Math.min(5.0, a + b)); }

        @Override public void tick(Player p, GemState s) {
            if (p.isSprinting()) {
                double rate = p.getWorld().hasStorm() ? 0.34 : 0.17;
                double before = CHARGE.getOrDefault(p.getUniqueId(), 0.0);
                addCharge(p, rate);
                if (Math.floor(before) < Math.floor(CHARGE.get(p.getUniqueId()))) {
                    Fx.play(p.getLocation(), "block.beacon.power_select", 0.5f, 1.6f + (float) before * 0.12f);
                    Fx.spawn(Particle.ELECTRIC_SPARK, p.getLocation().add(0, 1, 0), 10, 0.4, 0.5, 0.4, 0.2);
                }
            }
        }

        @Override public Component meter(Player p) {
            double ch = CHARGE.getOrDefault(p.getUniqueId(), 0.0);
            if (AVATAR.contains(p.getUniqueId())) return Txt.b("⚡ AVATAR", 0xFFF05A);
            StringBuilder on = new StringBuilder(), off = new StringBuilder();
            for (int i = 0; i < 5; i++) (i < (int) ch ? on : off).append(i < (int) ch ? "⚡" : "·");
            return Txt.join(Txt.t(on.toString(), 0xFFF05A), Txt.t(off.toString(), Txt.DIM));
        }

        @Override public void onUnequip(Player p) {
            UUID id = p.getUniqueId();
            if (AVATAR.remove(id)) { Mods.clear(p, Attribute.MOVEMENT_SPEED, "volt_avatar"); Mods.clear(p, Attribute.ATTACK_SPEED, "volt_avatar"); }
            CHARGE.remove(id);
        }

        @Override public void onHit(Player p, LivingEntity victim, EntityDamageByEntityEvent e) {
            UUID id = p.getUniqueId();
            if (AVATAR.contains(id)) {
                List<LivingEntity> ch = chain(p, victim, 3, 6.5);
                Location from = Kit.mid(victim);
                for (LivingEntity f : ch) if (f != victim) { zap(from, Kit.mid(f)); Combat.hurt(p, f, 1.0); from = Kit.mid(f); }
            } else if (CHARGE.getOrDefault(id, 0.0) >= 5.0) {
                CHARGE.put(id, 0.0);
                List<LivingEntity> ch = chain(p, victim, 3, 6.5);
                Location from = p.getLocation().add(0, 1.4, 0);
                double dmg = 2.0;
                for (int k = 0; k < ch.size(); k++) {
                    LivingEntity f = ch.get(k);
                    zap(from, Kit.mid(f));
                    Combat.hurt(p, f, dmg);
                    if (k == 0) StatusEngine.apply(f, Status.STUN, 14, p);
                    from = Kit.mid(f);
                    dmg *= 0.8;
                }
                Fx.play(victim.getLocation(), "entity.lightning_bolt.thunder", 0.7f, 1.7f);
            }
        }

        static void zap(Location a, Location b) {
            Fx.zap(a, b, 5, 0.35, q -> Fx.dust(q, 0xFFF05A, 1.05f));
            Fx.zap(a, b, 5, 0.2, q -> { if (Fx.rnd() < 0.4) Fx.dust(q, 0xFFFFFF, 0.8f); });
            Fx.spawn(Particle.ELECTRIC_SPARK, b, 8, 0.25, 0.25, 0.25, 0.15);
        }

        static List<LivingEntity> chain(Player p, LivingEntity first, int links, double hop) {
            List<LivingEntity> out = new ArrayList<>();
            out.add(first);
            LivingEntity cur = first;
            while (out.size() < links) {
                LivingEntity best = null;
                double bd = hop * hop;
                for (LivingEntity f : Combat.foes(p, Kit.mid(cur), hop)) {
                    if (out.contains(f)) continue;
                    double d = f.getLocation().distanceSquared(cur.getLocation());
                    if (d < bd) { bd = d; best = f; }
                }
                if (best == null) break;
                out.add(best);
                cur = best;
            }
            return out;
        }

        static boolean arc(Ctx c) {
            LivingEntity first = c.aim(24);
            if (first == null) return c.fail("No target in sight");
            List<LivingEntity> chain = chain(c.p, first, 5, 7.5);
            Location origin = c.eye().add(c.dir().multiply(0.6)).subtract(0, 0.3, 0);
            double dmg = 2.2;
            Fx.play(c.feet(), "entity.lightning_bolt.thunder", 0.6f, 1.9f);
            for (int k = 0; k < chain.size(); k++) {
                final LivingEntity f = chain.get(k);
                final double hearts = dmg;
                final Location a = k == 0 ? origin : Kit.mid(chain.get(k - 1));
                Sched.later(k * 2L + 1, () -> {
                    if (!f.isValid()) return;
                    zap(a, Kit.mid(f));
                    c.hurt(f, hearts);
                    c.apply(f, Status.STUN, 8);
                    addCharge(c.p, 0.5);
                    Fx.play(f.getLocation(), "entity.lightning_bolt.impact", 0.5f, 2.0f);
                });
                dmg *= 0.82;
            }
            return true;
        }

        static boolean rail(Ctx c) {
            Player p = c.p;
            Vector dir = c.dir();
            dir.setY(Math.max(-0.25, Math.min(0.3, dir.getY()))).normalize();
            Location start = p.getLocation().add(0, 1, 0);
            Set<UUID> struck = new HashSet<>();
            Mods.setFor(p, Attribute.MOVEMENT_SPEED, "volt_rail", 0.4, Operation.MULTIPLY_SCALAR_1, AbilityScope.dur(80));
            Fx.play(start, "entity.lightning_bolt.thunder", 0.8f, 1.6f);
            Fx.play(start, "item.trident.thunder", 1f, 1.5f);
            Kit.dash(p, dir, 2.25, 6, 0.1, i -> {
                Location here = p.getLocation().add(0, 1, 0);
                Fx.zap(here.clone().subtract(dir.clone().multiply(2.4)), here, 3, 0.25, q -> Fx.dust(q, 0xFFF05A, 1.25f));
                Fx.column(p.getLocation().subtract(dir.clone().multiply(1.6)), 1.8, 0.45, q -> Fx.dust(q, 0xFFFFFF, 0.9f));
                for (LivingEntity f : c.foes(here, 2.0)) {
                    if (!struck.add(f.getUniqueId())) continue;
                    c.hurt(f, 1.5);
                    c.apply(f, Status.STUN, 8);
                    zap(here, Kit.mid(f));
                }
            });
            Sched.later(8, () -> {
                Location end = p.getLocation().add(0, 1, 0);
                Sched.loop(1, 10, i -> { Fx.zap(start, end, 14, 0.45, q -> Fx.dust(q, 0xFFF05A, 1.1f)); return true; });
            });
            addCharge(p, 2);
            return true;
        }

        static boolean avatar(Ctx c) {
            Player p = c.p;
            UUID id = p.getUniqueId();
            int dur = AbilityScope.dur(180);
            AVATAR.add(id);
            Mods.setFor(p, Attribute.MOVEMENT_SPEED, "volt_avatar", 0.45, Operation.MULTIPLY_SCALAR_1, dur);
            Mods.setFor(p, Attribute.ATTACK_SPEED, "volt_avatar", 0.35, Operation.MULTIPLY_SCALAR_1, dur);
            Kit.timer(p, Txt.b("⚡  THUNDER AVATAR", 0xFFF05A), BossBar.Color.YELLOW, dur, () -> AVATAR.contains(id));
            p.getWorld().strikeLightningEffect(p.getLocation());
            Fx.burst(p.getLocation().add(0, 1, 0), 0xFFF05A, 3.5, 60);
            Fx.play(p.getLocation(), "entity.lightning_bolt.thunder", 1.2f, 1.2f);
            Sched.loop(2, dur / 2, i -> {
                if (!c.alive() || !AVATAR.contains(id)) return false;
                Location b = p.getLocation().add(0, 1, 0);
                for (int k = 0; k < 3; k++) {
                    Vector d = new Vector(Fx.rnd(-1, 1), Fx.rnd(-0.6, 1), Fx.rnd(-1, 1)).normalize().multiply(Fx.rnd(1.0, 2.0));
                    Fx.zap(b, b.clone().add(d), 3, 0.25, q -> Fx.dust(q, 0xFFF05A, 1.0f));
                }
                Fx.ring(b.clone().add(0, 1.0, 0), 0.6, 6, i * 0.7, q -> Fx.dust(q, 0xFFFFFF, 1.1f));
                if (i % 10 == 4) {
                    List<LivingEntity> near = new ArrayList<>(c.foes(p.getLocation(), 14));
                    near.sort(Comparator.comparingDouble(e -> e.getLocation().distanceSquared(p.getLocation())));
                    if (!near.isEmpty()) {
                        LivingEntity t = near.get(0);
                        t.getWorld().strikeLightningEffect(t.getLocation());
                        c.hurt(t, 1.5);
                        c.apply(t, Status.STUN, 10);
                    }
                }
                return true;
            }, () -> {
                if (!AVATAR.remove(id) || !p.isOnline() || p.isDead()) return;
                Location at = p.getLocation();
                at.getWorld().strikeLightningEffect(at);
                Fx.shock(at, 10, 8, 0xFFF05A, Material.GOLD_BLOCK);
                Fx.burst(at.clone().add(0, 1, 0), 0xFFF05A, 5.0, 90);
                for (LivingEntity f : c.foes(at, 10)) { c.hurt(f, 3.0); c.apply(f, Status.STUN, 20); Combat.away(at, f, 1.0, 0.5); zap(at.clone().add(0, 1, 0), Kit.mid(f)); }
            });
            return true;
        }
    }

    // =====================================================================================  GLACIER
    static final class Glacier extends Gem {
        private static final Set<Material> ICY = EnumSet.of(Material.ICE, Material.PACKED_ICE, Material.BLUE_ICE, Material.FROSTED_ICE,
            Material.SNOW_BLOCK, Material.SNOW, Material.POWDER_SNOW);

        Glacier() {
            super("glacier", "Glacier", 0xBDEEFF, "❄", Role.CONTROLLER, Material.BLUE_ICE,
                "Slow, silent and absolute. Everything in its path eventually stops.",
                new Passive("Frost Walker", "Water near your feet freezes into temporary ice as you walk, ice and snow make you 20% faster, and powder snow can never freeze you."),
                new Ability("Ice Lance", "❄", Material.PRISMARINE_SHARD, Kind.ASSAULT, 18,
                    "Hurl a razor-sharp icicle across the arena. It deals 2 hearts and encases the target in ice for 1.3 seconds; frozen enemies take 25% more damage.", Glacier::lance),
                new Ability("Rink", "◌", Material.PACKED_ICE, Kind.ZONE, 70,
                    "Flash-freeze the ground around your aim point into a wide, slippery rink for 7 seconds. Enemies inside are chilled: slower movement and slower attacks.", Glacier::rink),
                new Ability("Blizzard", "✥", Material.SNOWBALL, Kind.CATACLYSM, 250,
                    "Summon a howling whiteout around you for 10 seconds. Enemies inside gain a Frostbite stack every second; at three stacks they freeze solid, then shatter for 3 hearts. You gain 30% speed inside it.", Glacier::blizzard));
        }

        @Override public void tick(Player p, GemState s) {
            p.setFreezeTicks(0);
            Location l = p.getLocation();
            if (ICY.contains(l.clone().subtract(0, 0.2, 0).getBlock().getType())) Mods.setFor(p, Attribute.MOVEMENT_SPEED, "glacier_ice", 0.2, Operation.MULTIPLY_SCALAR_1, 22);
            if (p.isInWater() || !p.isOnGround()) return;
            int y = l.getBlockY() - 1, placed = 0;
            for (int dx = -3; dx <= 3 && placed < 14; dx++) for (int dz = -3; dz <= 3 && placed < 14; dz++) {
                if (dx * dx + dz * dz > 10) continue;
                Block b = p.getWorld().getBlockAt(l.getBlockX() + dx, y, l.getBlockZ() + dz);
                if (b.getType() == Material.WATER && b.getRelative(BlockFace.UP).getType().isAir()
                    && TempBlocks.place(p, b, Material.FROSTED_ICE, 90, true)) {
                    placed++;
                    Fx.spawn(Particle.SNOWFLAKE, b.getLocation().add(0.5, 1.1, 0.5), 2, 0.2, 0.05, 0.2, 0.0);
                }
            }
        }

        @Override public void onUnequip(Player p) { Mods.clear(p, Attribute.MOVEMENT_SPEED, "glacier_ice"); }

        static boolean lance(Ctx c) {
            Player p = c.p;
            Fx.play(c.feet(), "entity.snowball.throw", 1f, 0.6f);
            Fx.play(c.feet(), "block.glass.break", 0.6f, 1.8f);
            Bolt.of(p, c.eye().add(c.dir().multiply(0.7)).subtract(0, 0.25, 0), c.dir(), 2.4, 36, 0.55)
                .trail(q -> {
                    Fx.spawn(Particle.END_ROD, q, 1, 0.02, 0.02, 0.02, 0.0);
                    Fx.dust(q, 0xBDEEFF, 1.3f);
                    if (Fx.rnd() < 0.3) Fx.spawn(Particle.SNOWFLAKE, q, 2, 0.15, 0.15, 0.15, 0.01);
                })
                .onEntity((at, e) -> {
                    c.hurt(e, 2.0);
                    c.apply(e, Status.FROZEN, 26);
                    StatusEngine.apply(e, Status.CHILL, 80, p);
                    Fx.burst(at, 0xBDEEFF, 1.4, 24);
                    Fx.blocks(at, Material.ICE, 20, 0.4);
                    Fx.play(at, "block.glass.break", 1f, 1.3f);
                    Fx.play(at, "entity.player.hurt_freeze", 1f, 1f);
                })
                .onBlock(at -> { Fx.blocks(at, Material.PACKED_ICE, 16, 0.3); Fx.play(at, "block.glass.break", 0.8f, 1.5f); })
                .launch();
            return true;
        }

        static boolean rink(Ctx c) {
            Player p = c.p;
            Location center = Fx.ground(c.aimPoint(18));
            double radius = 7.5;
            Fx.play(center, "block.powder_snow.break", 1.5f, 0.6f);
            Fx.play(center, "block.glass.break", 1.2f, 0.5f);
            Set<Long> done = new HashSet<>();
            Sched.loop(1, 8, i -> {
                double r = radius * (i + 1) / 8.0;
                Fx.ring(center, r, (int) (r * 8), q -> {
                    Location g = Fx.ground(q);
                    Fx.dust(g, 0xDFF7FF, 1.3f);
                    if (Fx.rnd() < 0.3) Fx.spawn(Particle.SNOWFLAKE, g, 1, 0.1, 0.1, 0.1, 0.0);
                    Block floor = g.clone().subtract(0, 0.2, 0).getBlock();
                    if (done.add(((long) floor.getX() << 40) ^ ((long) floor.getZ() << 16) ^ floor.getY())) TempBlocks.place(p, floor, Material.PACKED_ICE, 140);
                });
                return true;
            });
            for (LivingEntity f : c.foes(center, radius)) {
                StatusEngine.apply(f, Status.CHILL, 140, p);
                c.hurt(f, 1.0);
            }
            Sched.loop(10, 14, i -> {
                Fx.sphere(center.clone().add(0, 0.4, 0), radius, 34, q -> { if (q.getY() >= center.getY()) Fx.spawn(Particle.SNOWFLAKE, q, 1, 0.1, 0.1, 0.1, 0.0); });
                for (LivingEntity f : c.foes(center, radius)) StatusEngine.apply(f, Status.CHILL, 40, p);
                Mods.setFor(p, Attribute.MOVEMENT_SPEED, "glacier_rink", p.getLocation().distanceSquared(center) < radius * radius ? 0.3 : 0.0, Operation.MULTIPLY_SCALAR_1, 14);
                return true;
            });
            return true;
        }

        static boolean blizzard(Ctx c) {
            Player p = c.p;
            Location center = p.getLocation().clone();
            double radius = 12;
            int dur = AbilityScope.dur(200);
            Map<UUID, Integer> bite = new HashMap<>();
            Map<UUID, Long> immune = new HashMap<>();
            Fx.play(center, "entity.polar_bear.warning", 1.4f, 0.5f);
            Fx.play(center, "weather.rain.above", 1.5f, 0.5f);
            Kit.timer(p, Txt.b("❄  BLIZZARD", 0xBDEEFF), BossBar.Color.WHITE, dur, c::alive);
            Fx.shock(center, radius, 10, 0xDFF7FF, Material.SNOW_BLOCK);
            Sched.loop(2, dur / 2, i -> {
                if (!c.alive()) return false;
                for (int k = 0; k < 26; k++) {
                    double a = Fx.rnd() * Math.PI * 2, r = Math.sqrt(Fx.rnd()) * radius;
                    Location q = center.clone().add(Math.cos(a) * r, Fx.rnd() * 8.0, Math.sin(a) * r);
                    Fx.spawn(Particle.SNOWFLAKE, q, 1, 0.3, 0.3, 0.3, 0.02);
                    if (k % 5 == 0) Fx.dust(q, 0xF4FBFF, 1.4f);
                }
                if (i % 3 == 0) Fx.sphere(center, radius, 70, q -> { if (q.getY() >= center.getY() - 0.2) Fx.dust(q, 0xBDEEFF, 0.9f); });
                if (i % 12 == 0) Fx.play(center, "block.powder_snow.step", 1.5f, 0.5f);
                if (p.getLocation().distanceSquared(center) < radius * radius) Mods.setFor(p, Attribute.MOVEMENT_SPEED, "glacier_blizzard", 0.3, Operation.MULTIPLY_SCALAR_1, 8);
                if (i % 10 == 0) {
                    long now = System.currentTimeMillis();
                    for (LivingEntity f : c.foes(center, radius)) {
                        StatusEngine.apply(f, Status.CHILL, 40, p);
                        if (immune.getOrDefault(f.getUniqueId(), 0L) > now) continue;
                        int n = bite.merge(f.getUniqueId(), 1, Integer::sum);
                        Fx.spawn(Particle.SNOWFLAKE, f.getLocation().add(0, 1, 0), 10 * n, 0.3, 0.6, 0.3, 0.02);
                        if (n >= 3) {
                            bite.remove(f.getUniqueId());
                            immune.put(f.getUniqueId(), now + 6500L);
                            c.apply(f, Status.FROZEN, 50);
                            Fx.play(f.getLocation(), "block.glass.place", 1.2f, 0.6f);
                            Sched.later(51, () -> {
                                if (!f.isValid()) return;
                                c.hurt(f, 3.0);
                                Fx.burst(Kit.mid(f), 0xDFF7FF, 2.2, 40);
                                Fx.play(f.getLocation(), "block.glass.break", 1.4f, 0.8f);
                            });
                        }
                    }
                }
                return true;
            });
            return true;
        }
    }
}
