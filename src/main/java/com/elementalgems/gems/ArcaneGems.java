package com.elementalgems.gems;

import com.elementalgems.core.*;
import com.elementalgems.fx.*;
import com.elementalgems.ui.Txt;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier.Operation;
import org.bukkit.entity.*;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.*;

/** Space, time, light and gravity: Rift, Chrono, Prism, Orbit. */
public final class ArcaneGems {
    private ArcaneGems() { }

    public static List<Gem> all() { return List.of(new Rift(), new Chrono(), new Prism(), new Orbit()); }

    private static boolean standable(Location feet) {
        World w = feet.getWorld();
        if (w == null || !w.isChunkLoaded(feet.getBlockX() >> 4, feet.getBlockZ() >> 4)) return false;
        return feet.getBlock().isPassable() && feet.clone().add(0, 1, 0).getBlock().isPassable();
    }

    // =====================================================================================  RIFT
    static final class Rift extends Gem {
        private static final Set<UUID> DANCE = new HashSet<>();
        private final Map<UUID, Long> phaseCd = new HashMap<>();

        Rift() {
            super("rift", "Rift", 0xA855F7, "◇", Role.SKIRMISHER, Material.ENDER_EYE,
                "Space is a suggestion. Rift has never taken suggestions.",
                new Passive("Phase Shift", "The first projectile aimed at you every 10 seconds phases harmlessly through your body."),
                new Ability("Rift Blink", "⇢", Material.ENDER_PEARL, Kind.MOBILITY, 22,
                    "Tear space open and step 12 blocks along your aim in an instant. Enemies caught on the line between are slashed for 1.5 hearts.", Rift::blink),
                new Ability("Twin Portals", "⟲", Material.CRYING_OBSIDIAN, Kind.ZONE, 75,
                    "Open one portal at your feet and a second where you aim. For 9 seconds anyone who steps through one is thrown out of the other: yours to flee through, or to trap an enemy with.", Rift::portals),
                new Ability("Rift Dance", "✂", Material.ECHO_SHARD, Kind.ASSAULT, 240,
                    "Mark up to four enemies, then blink between them in a flurry of void slashes: 2.5 hearts and a stun each. You are untouchable during the dance and snap back to where you began.", Rift::dance));
        }

        @Override public void onProjectileHit(Player p, ProjectileHitEvent e) {
            UUID id = p.getUniqueId();
            long now = System.currentTimeMillis();
            if (phaseCd.getOrDefault(id, 0L) > now) return;
            phaseCd.put(id, now + 10000L);
            e.setCancelled(true);
            Location at = p.getLocation().add(0, 1, 0);
            Fx.burst(at, 0xA855F7, 1.4, 24);
            Fx.spawn(Particle.REVERSE_PORTAL, at, 30, 0.4, 0.6, 0.4, 0.2);
            Fx.play(at, "entity.enderman.teleport", 0.9f, 1.8f);
            p.sendActionBar(Txt.t("◇  Phase Shift", 0xA855F7));
        }

        @Override public void onDamaged(Player p, EntityDamageEvent e) { if (DANCE.contains(p.getUniqueId())) e.setCancelled(true); }
        @Override public void onUnequip(Player p) { DANCE.remove(p.getUniqueId()); }

        static boolean blink(Ctx c) {
            Player p = c.p;
            Location eye = c.eye();
            Vector d = eye.getDirection().normalize();
            RayTraceResult r = p.getWorld().rayTraceBlocks(eye, d, 12, FluidCollisionMode.NEVER, true);
            double dist = r == null ? 12 : Math.max(0, r.getHitPosition().distance(eye.toVector()) - 0.7);
            Location dest = null;
            for (double t = dist; t >= 1.0 && dest == null; t -= 0.5) {
                Location cand = eye.clone().add(d.clone().multiply(t)).subtract(0, 1.62, 0);
                if (standable(cand)) dest = cand;
            }
            if (dest == null) return c.fail("No room to blink");
            Location from = p.getLocation();
            for (LivingEntity f : Combat.foesLine(p, from.clone().add(0, 1, 0), d, from.distance(dest), 1.3)) {
                c.hurt(f, 1.5);
                Fx.burst(Kit.mid(f), 0xA855F7, 1.2, 16);
                Fx.play(f.getLocation(), "entity.player.attack.sweep", 1f, 0.7f);
            }
            Fx.line(from.clone().add(0, 1, 0), dest.clone().add(0, 1, 0), 0.3, q -> { Fx.dust(q, 0xA855F7, 1.3f); if (Fx.rnd() < 0.3) Fx.spawn(Particle.PORTAL, q, 2, 0.1, 0.1, 0.1, 0.3); });
            Fx.ring(from.clone().add(0, 1, 0), new Vector(0, 0, 1), 1.0, 20, 0, q -> Fx.dust(q, 0xE0B3FF, 1.2f));
            Fx.spawn(Particle.REVERSE_PORTAL, from.clone().add(0, 1, 0), 50, 0.3, 0.6, 0.3, 0.3);
            Fx.play(from, "entity.enderman.teleport", 1.2f, 1.5f);
            dest.setYaw(from.getYaw());
            dest.setPitch(from.getPitch());
            p.teleport(dest);
            p.setFallDistance(0f);
            p.setVelocity(d.clone().multiply(0.35));
            Fx.burst(dest.clone().add(0, 1, 0), 0xA855F7, 2.0, 36);
            Fx.spawn(Particle.PORTAL, dest.clone().add(0, 1, 0), 60, 0.4, 0.7, 0.4, 0.5);
            Fx.play(dest, "entity.enderman.teleport", 1.2f, 1.2f);
            return true;
        }

        private static void portalFx(Location base, Vector facing, int tick, int rgb) {
            Vector side = facing.clone().crossProduct(new Vector(0, 1, 0)).normalize();
            for (int k = 0; k < 28; k++) {
                double a = Math.PI * 2 * k / 28 + tick * 0.12;
                Location q = base.clone().add(side.clone().multiply(Math.cos(a) * 0.95)).add(0, 1.25 + Math.sin(a) * 1.3, 0);
                Fx.dust(q, k % 2 == 0 ? rgb : 0xE0B3FF, 1.2f);
            }
            for (int k = 0; k < 6; k++) {
                double a = Fx.rnd() * Math.PI * 2, rr = Fx.rnd() * 0.8;
                Fx.spawn(Particle.PORTAL, base.clone().add(side.clone().multiply(Math.cos(a) * rr)).add(0, 1.25 + Math.sin(a) * rr * 1.2, 0), 1, 0, 0, 0, 0.1);
            }
        }

        static boolean portals(Ctx c) {
            Player p = c.p;
            Vector flat = c.flat();
            Location a = Fx.ground(p.getLocation().add(flat.clone().multiply(1.8)));
            Location b = Fx.ground(c.aimPoint(22));
            if (b.distanceSquared(a) < 9) return c.fail("Aim farther away");
            Map<UUID, Long> used = new HashMap<>();
            Fx.play(a, "block.end_portal.spawn", 0.8f, 1.6f);
            Fx.play(b, "block.end_portal.spawn", 0.8f, 1.6f);
            Sched.loop(2, 90, i -> {
                if (!c.alive()) return false;
                portalFx(a, flat, i, 0x4DD0FF);
                portalFx(b, flat, i, 0xFF9A3D);
                long now = System.currentTimeMillis();
                for (int k = 0; k < 2; k++) {
                    Location src = k == 0 ? a : b, dst = k == 0 ? b : a;
                    for (Entity e : src.getWorld().getNearbyEntities(src.clone().add(0, 1.2, 0), 0.95, 1.4, 0.95)) {
                        if (!(e instanceof LivingEntity le) || !le.isValid() || le instanceof ArmorStand) continue;
                        if (used.getOrDefault(e.getUniqueId(), 0L) > now) continue;
                        used.put(e.getUniqueId(), now + 1400L);
                        Location out = dst.clone();
                        out.setYaw(le.getLocation().getYaw());
                        out.setPitch(le.getLocation().getPitch());
                        le.teleport(out);
                        le.setVelocity(flat.clone().multiply(0.6).setY(0.2));
                        Fx.burst(src.clone().add(0, 1, 0), 0x4DD0FF, 1.0, 16);
                        Fx.burst(dst.clone().add(0, 1, 0), 0xFF9A3D, 1.0, 16);
                        Fx.play(dst, "entity.enderman.teleport", 1f, 1.1f);
                    }
                }
                return true;
            });
            return true;
        }

        static boolean dance(Ctx c) {
            Player p = c.p;
            List<LivingEntity> foes = new ArrayList<>(c.foes(p.getLocation(), 24));
            if (foes.isEmpty()) return c.fail("No enemies nearby");
            foes.sort(Comparator.comparingDouble(f -> f.getLocation().distanceSquared(p.getLocation())));
            List<LivingEntity> marks = new ArrayList<>(foes.subList(0, Math.min(4, foes.size())));
            Location origin = p.getLocation().clone();
            UUID id = p.getUniqueId();
            DANCE.add(id);
            Fx.play(origin, "block.beacon.activate", 1.4f, 1.7f);
            Fx.play(origin, "entity.warden.sonic_charge", 1f, 1.5f);
            Sched.loop(2, 12, i -> {
                for (LivingEntity f : marks) {
                    if (!f.isValid()) continue;
                    Location top = f.getLocation().add(0, f.getHeight() + 0.8, 0);
                    Fx.ring(top, 0.5, 12, i * 0.6, q -> Fx.dust(q, 0xA855F7, 1.2f));
                    Fx.line(top.clone().add(-0.35, 0, 0), top.clone().add(0.35, 0, 0), 0.12, q -> Fx.dust(q, 0xFFFFFF, 0.8f));
                    Fx.line(top.clone().add(0, -0.35, 0), top.clone().add(0, 0.35, 0), 0.12, q -> Fx.dust(q, 0xFFFFFF, 0.8f));
                    Fx.line(p.getLocation().add(0, 1, 0), Kit.mid(f), 0.6, q -> Fx.dust(q, 0xA855F7, 0.9f));
                }
                return true;
            }, () -> {
                int steps = marks.size();
                for (int k = 0; k < steps; k++) {
                    final LivingEntity f = marks.get(k);
                    final int kk = k;
                    Sched.later(6L * (k + 1), () -> {
                        if (!c.alive() || !f.isValid()) return;
                        Location tl = f.getLocation();
                        Vector behind = tl.getDirection().setY(0);
                        behind = behind.lengthSquared() < 1e-4 ? new Vector(1, 0, 0) : behind.normalize().multiply(-1.4);
                        Location dest = tl.clone().add(behind);
                        if (!standable(dest)) dest = tl.clone().add(behind.clone().multiply(-1));
                        if (!standable(dest)) dest = tl.clone();
                        Location from = p.getLocation();
                        Fx.line(from.clone().add(0, 1, 0), dest.clone().add(0, 1, 0), 0.3, q -> Fx.dust(q, 0xA855F7, 1.2f));
                        Fx.spawn(Particle.REVERSE_PORTAL, from.clone().add(0, 1, 0), 30, 0.3, 0.6, 0.3, 0.3);
                        dest.setDirection(Kit.mid(f).toVector().subtract(dest.clone().add(0, 1.5, 0).toVector()));
                        p.teleport(dest);
                        p.setFallDistance(0f);
                        Location m = Kit.mid(f);
                        Vector sd = m.toVector().subtract(dest.toVector()).setY(0).normalize();
                        for (int arc = 0; arc < 3; arc++) {
                            final int ai = arc;
                            Fx.arc(m, sd, 1.4, -70 + ai * 15, 70 - ai * 15, 18, q -> Fx.dust(q.clone().add(0, (ai - 1) * 0.35, 0), ai == 1 ? 0xFFFFFF : 0xA855F7, 1.3f));
                        }
                        Fx.spawn(Particle.SWEEP_ATTACK, m, 3, 0.4, 0.4, 0.4, 0);
                        Fx.play(m, "entity.player.attack.sweep", 1.2f, 0.6f + kk * 0.15f);
                        Fx.play(m, "entity.enderman.hurt", 1f, 1.6f);
                        c.hurt(f, 2.5);
                        c.apply(f, Status.STUN, 10);
                    });
                }
                Sched.later(6L * (steps + 1) + 2, () -> {
                    if (p.isOnline() && !p.isDead()) {
                        Location from = p.getLocation();
                        Fx.line(from.clone().add(0, 1, 0), origin.clone().add(0, 1, 0), 0.3, q -> Fx.dust(q, 0xE0B3FF, 1.2f));
                        origin.setYaw(from.getYaw());
                        origin.setPitch(from.getPitch());
                        p.teleport(origin);
                        Fx.burst(origin.clone().add(0, 1, 0), 0xA855F7, 2.5, 40);
                        Fx.play(origin, "entity.enderman.teleport", 1.3f, 0.8f);
                    }
                    DANCE.remove(id);
                });
            });
            return true;
        }
    }

    // =====================================================================================  CHRONO
    static final class Chrono extends Gem {
        private record Snap(Location loc, double hp) { }
        private final Map<UUID, Deque<Snap>> history = new HashMap<>();
        private final Map<UUID, Integer> beat = new HashMap<>();

        Chrono() {
            super("chrono", "Chrono", 0xFFD36B, "◔", Role.CONTROLLER, Material.CLOCK,
                "There is always one more second. Chrono is the one who keeps it.",
                new Passive("Temporal Drag", "Projectiles that fly toward you within 10 blocks are caught in a time bubble and slow to a crawl, giving you time to step aside."),
                new Ability("Rewind", "↶", Material.RECOVERY_COMPASS, Kind.MOBILITY, 38,
                    "Wind time back four seconds. You snap back to where you stood, regain any health you lost since, and every negative status on you is undone.", Chrono::rewind),
                new Ability("Stasis", "⌛", Material.GOLD_BLOCK, Kind.CONTROL, 75,
                    "Lock an enemy outside of time for 2 seconds. They cannot move, act or be hurt, but every point of damage they would take is stored and unleashed the instant time resumes.", Chrono::stasis),
                new Ability("Time Stop", "◷", Material.NETHER_STAR, Kind.CATACLYSM, 260,
                    "Stop time for 4 seconds. Every enemy and projectile within 18 blocks freezes in place. You and your allies move freely, and all damage dealt to the frozen lands at once when time resumes.", Chrono::stop));
        }

        @Override public void tickFast(Player p, GemState s) {
            UUID id = p.getUniqueId();
            int b = beat.merge(id, 1, Integer::sum);
            if (b % 2 == 0) {
                Deque<Snap> h = history.computeIfAbsent(id, k -> new ArrayDeque<>());
                h.addFirst(new Snap(p.getLocation().clone(), p.getHealth()));
                while (h.size() > 26) h.removeLast();
            }
            Location pl = p.getLocation().add(0, 1, 0);
            for (Entity e : p.getWorld().getNearbyEntities(pl, 10, 10, 10, en -> en instanceof Projectile)) {
                Projectile pr = (Projectile) e;
                if (pr.isOnGround() || pr.isDead()) continue;
                if (pr.getShooter() instanceof Player sh && Combat.isAlly(p, sh)) continue;
                Vector v = pr.getVelocity();
                if (v.lengthSquared() < 0.03) continue;
                Vector to = pl.toVector().subtract(pr.getLocation().toVector());
                if (to.lengthSquared() < 0.01 || v.clone().normalize().dot(to.normalize()) < 0.25) continue;
                pr.setVelocity(v.multiply(0.72));
                Fx.dust(pr.getLocation(), 0xFFD36B, 1.0f, 3, 0.15);
                Fx.ring(pr.getLocation(), 0.35, 6, b * 0.4, q -> Fx.dust(q, 0xFFF1C2, 0.7f));
            }
        }

        @Override public void onUnequip(Player p) { history.remove(p.getUniqueId()); beat.remove(p.getUniqueId()); }

        static boolean rewind(Ctx c) {
            Player p = c.p;
            Chrono self = (Chrono) c.gem;
            Deque<Snap> h = self.history.get(p.getUniqueId());
            if (h == null || h.size() < 8) return c.fail("Not enough time has passed");
            List<Snap> list = new ArrayList<>(h);
            Snap target = null;
            for (int i = Math.min(list.size() - 1, 20); i >= 4 && target == null; i--) if (standable(list.get(i).loc())) target = list.get(i);
            if (target == null) return c.fail("The past is blocked");
            Location from = p.getLocation();
            Location to = target.loc().clone();
            if (to.getWorld() != from.getWorld()) return c.fail("The past is elsewhere");
            for (Snap s : list) Fx.dust(s.loc().clone().add(0, 1, 0), 0xFFD36B, 1.1f);
            Fx.line(from.clone().add(0, 1, 0), to.clone().add(0, 1, 0), 0.4, q -> Fx.dust(q, 0xFFF1C2, 1.1f));
            Fx.play(from, "block.amethyst_block.resonate", 1.4f, 0.5f);
            Fx.play(from, "entity.enderman.teleport", 1f, 0.5f);
            p.teleport(to);
            p.setFallDistance(0f);
            p.setVelocity(new Vector());
            double max = Mods.max(p);
            p.setHealth(Math.min(max, Math.max(p.getHealth(), target.hp())));
            StatusEngine.cleanse(p);
            p.setFireTicks(0);
            Sched.loop(1, 14, i -> {
                double r = 0.4 + i * 0.12;
                Fx.ring(p.getLocation().add(0, 1.0, 0), new Vector(0, 0, 1), r, 24, i * 0.3, q -> Fx.dust(q, 0xFFD36B, 1.1f));
                Fx.ring(p.getLocation().add(0, 1.0, 0), new Vector(1, 0, 0), r, 24, -i * 0.3, q -> Fx.dust(q, 0xFFF1C2, 1.0f));
                return true;
            });
            Fx.play(to, "block.amethyst_block.chime", 1.4f, 1.6f);
            return true;
        }

        private static void dial(Location center, Vector facing, double r, int tick, int hands) {
            Vector side = facing.clone().crossProduct(new Vector(0, 1, 0));
            if (side.lengthSquared() < 1e-4) side = new Vector(1, 0, 0);
            side.normalize();
            for (int k = 0; k < 12; k++) {
                double a = Math.PI * 2 * k / 12;
                Fx.dust(center.clone().add(side.clone().multiply(Math.cos(a) * r)).add(0, Math.sin(a) * r, 0), k % 3 == 0 ? 0xFFFFFF : 0xFFD36B, k % 3 == 0 ? 1.4f : 1.0f);
            }
            for (int h = 0; h < hands; h++) {
                double a = tick * (h == 0 ? 0.25 : 0.04) + h * 2.0, len = r * (h == 0 ? 0.85 : 0.55);
                Location tip = center.clone().add(side.clone().multiply(Math.cos(a) * len)).add(0, Math.sin(a) * len, 0);
                Fx.line(center, tip, 0.25, q -> Fx.dust(q, 0xFFF1C2, 1.0f));
            }
        }

        static boolean stasis(Ctx c) {
            LivingEntity t = c.aim(24);
            if (t == null) return c.fail("No target in sight");
            Player p = c.p;
            StatusEngine.apply(t, Status.STASIS, 40, p);
            Fx.play(t.getLocation(), "block.beacon.deactivate", 1.4f, 0.6f);
            Fx.play(t.getLocation(), "block.amethyst_block.resonate", 1.4f, 0.5f);
            Vector face = p.getLocation().toVector().subtract(t.getLocation().toVector());
            Sched.loop(2, 20, i -> {
                if (!t.isValid()) return false;
                Location m = Kit.mid(t);
                dial(m, face, 1.3, i, 2);
                Fx.spawn(Particle.END_ROD, m, 2, 0.4, 0.6, 0.4, 0.0);
                if (i % 5 == 0) Fx.play(m, "block.note_block.hat", 1f, 0.5f + (i % 10) * 0.05f);
                return true;
            });
            return true;
        }

        static boolean stop(Ctx c) {
            Player p = c.p;
            Location center = p.getLocation().clone();
            double radius = 18;
            int dur = AbilityScope.dur(80);
            Set<UUID> held = new HashSet<>();
            Map<UUID, Vector> frozen = new HashMap<>();
            Map<UUID, Boolean> grav = new HashMap<>();
            Mods.setFor(p, Attribute.MOVEMENT_SPEED, "chrono_stop", 0.2, Operation.MULTIPLY_SCALAR_1, dur);
            Kit.timer(p, Txt.b("◷  TIME STOP", 0xFFD36B), BossBar.Color.YELLOW, dur, c::alive);
            Fx.play(center, "block.beacon.deactivate", 1.8f, 0.5f);
            Fx.play(center, "entity.warden.sonic_boom", 1.2f, 0.5f);
            Fx.play(center, "block.amethyst_block.resonate", 2f, 0.5f);
            Fx.shock(center, radius, 10, 0xFFD36B, Material.GOLD_BLOCK);
            Sched.loop(1, dur, i -> {
                if (!c.alive()) return false;
                Location ground = Fx.ground(center).add(0, 0.1, 0);
                if (i % 2 == 0) {
                    Fx.ring(ground, radius, 90, q -> Fx.dust(Fx.ground(q), 0xFFD36B, 1.2f));
                    Fx.ring(ground, radius * 0.55, 54, q -> Fx.dust(Fx.ground(q), 0xFFF1C2, 1.0f));
                    for (int k = 0; k < 12; k++) {
                        double a = Math.PI * 2 * k / 12;
                        Fx.line(ground.clone().add(Math.cos(a) * radius * 0.5, 0, Math.sin(a) * radius * 0.5), ground.clone().add(Math.cos(a) * radius * 0.58, 0, Math.sin(a) * radius * 0.58), 0.3, q -> Fx.dust(q, 0xFFFFFF, 1.2f));
                    }
                    double[] ang = {i * 0.16, i * 0.016};
                    for (int h = 0; h < 2; h++) {
                        double len = radius * (h == 0 ? 0.52 : 0.34);
                        Fx.line(ground, ground.clone().add(Math.cos(ang[h]) * len, 0, Math.sin(ang[h]) * len), 0.45, q -> Fx.dust(q, 0xFFFFFF, 1.5f));
                    }
                    Fx.sphere(center.clone().add(0, 1, 0), radius, 60, q -> { if (Fx.rnd() < 0.35) Fx.dust(q, 0xFFE9A8, 0.9f); });
                }
                if (i % 20 == 0) Fx.play(center, "block.note_block.bell", 1.6f, 0.5f);
                for (LivingEntity f : c.foes(center, radius)) {
                    if (held.add(f.getUniqueId())) { StatusEngine.applyExact(f, Status.STASIS, dur - i, 1, 0.0, p); Fx.burst(Kit.mid(f), 0xFFD36B, 1.0, 14); }
                }
                for (Entity e : center.getWorld().getNearbyEntities(center, radius, radius, radius, en -> en instanceof Projectile)) {
                    Projectile pr = (Projectile) e;
                    if (pr.getShooter() instanceof Player sh && Combat.isAlly(p, sh)) continue;
                    if (frozen.putIfAbsent(pr.getUniqueId(), pr.getVelocity()) == null) { grav.put(pr.getUniqueId(), pr.hasGravity()); pr.setGravity(false); }
                    pr.setVelocity(new Vector());
                    if (i % 4 == 0) Fx.dust(pr.getLocation(), 0xFFD36B, 1.1f, 3, 0.1);
                }
                return true;
            }, () -> {
                for (Map.Entry<UUID, Vector> en : frozen.entrySet()) {
                    Entity e = Bukkit.getEntity(en.getKey());
                    if (e instanceof Projectile pr && pr.isValid()) { pr.setGravity(grav.getOrDefault(en.getKey(), true)); pr.setVelocity(en.getValue()); }
                }
                Fx.play(center, "block.beacon.activate", 1.8f, 1.4f);
                Fx.burst(center.clone().add(0, 1, 0), 0xFFD36B, radius * 0.4, 120);
            });
            return true;
        }
    }

    // =====================================================================================  PRISM
    static final class Prism extends Gem {
        Prism() {
            super("prism", "Prism", 0xFFB3F0, "◆", Role.ARTILLERY, Material.AMETHYST_SHARD,
                "Light has never been this angry.",
                new Passive("Refraction", "Arrows you fire split into three: the main shot plus two prismatic copies at a slight angle, each dealing half damage."),
                new Ability("Refract Bolt", "⌁", Material.SPYGLASS, Kind.ASSAULT, 20,
                    "Fire a beam of light that ricochets off walls up to three times. It deals 2 hearts and gains 0.7 hearts of damage with every bounce, rewarding bank shots.", Prism::bolt),
                new Ability("Mirror Pane", "▭", Material.GLASS_PANE, Kind.DEFENSE, 65,
                    "Conjure a huge mirror for 6 seconds. Enemy arrows, tridents and fireballs that strike it are reflected back at their owners; enemies are shoved away from its surface.", Prism::pane),
                new Ability("Spectrum Cannon", "☼", Material.BEACON, Kind.CATACLYSM, 260,
                    "Charge a prism for 2 seconds, then unleash a seven-colour beam that sweeps a 40 degree arc across 30 blocks. Enemies caught are burned repeatedly for up to 5 hearts. Walls block it.", Prism::cannon));
        }

        @Override public void onShoot(Player p, EntityShootBowEvent e) {
            if (!(e.getProjectile() instanceof AbstractArrow base)) return;
            for (int sgn = -1; sgn <= 1; sgn += 2) {
                Vector v = base.getVelocity().rotateAroundY(Math.toRadians(7.0 * sgn));
                p.getWorld().spawn(base.getLocation(), Arrow.class, ar -> {
                    ar.setShooter(p);
                    ar.setVelocity(v);
                    ar.setDamage(base.getDamage() * 0.5);
                    ar.setCritical(base.isCritical());
                    ar.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
                    ar.setFireTicks(base.getFireTicks());
                });
                Fx.spawn(Particle.END_ROD, base.getLocation(), 4, 0.1, 0.1, 0.1, 0.02);
            }
            Fx.play(p.getLocation(), "block.amethyst_block.chime", 0.8f, 1.7f);
        }

        static boolean bolt(Ctx c) {
            Fx.play(c.feet(), "block.amethyst_block.resonate", 1f, 1.8f);
            Fx.play(c.feet(), "entity.glow_squid.squirt", 0.6f, 1.8f);
            int[] bounces = {0};
            double[] dist = {0};
            Bolt.of(c.p, c.eye().add(c.dir().multiply(0.6)).subtract(0, 0.2, 0), c.dir(), 2.6, 52, 0.5).bounce(3)
                .trail(q -> {
                    dist[0] += 0.55;
                    int col = Fx.rainbow(dist[0] * 0.04 + bounces[0] * 0.2);
                    Fx.dust(q, col, 1.35f);
                    Fx.spawn(Particle.END_ROD, q, 1, 0, 0, 0, 0);
                })
                .onBlock(at -> {
                    bounces[0]++;
                    Fx.burst(at, Fx.rainbow(bounces[0] * 0.25), 1.2, 22);
                    Fx.play(at, "block.amethyst_block.hit", 1.2f, 1.2f + bounces[0] * 0.25f);
                })
                .onEntity((at, e) -> {
                    c.hurt(e, 2.0 + 0.7 * bounces[0]);
                    Fx.burst(at, Fx.rainbow(Fx.rnd()), 1.6, 30);
                    Fx.play(at, "entity.player.levelup", 0.7f, 2.0f);
                })
                .launch();
            return true;
        }

        static boolean pane(Ctx c) {
            Player p = c.p;
            Vector fwd = c.flat();
            Vector side = fwd.clone().crossProduct(new Vector(0, 1, 0)).normalize();
            Location center = p.getLocation().add(fwd.clone().multiply(3.5));
            double half = 3.2, height = 4.2;
            Fx.play(center, "block.amethyst_cluster.place", 1.5f, 1.2f);
            Fx.play(center, "block.glass.place", 1.4f, 1.6f);
            Sched.loop(2, 60, i -> {
                if (!c.alive()) return false;
                for (double u = -half; u <= half; u += 0.8) for (double h = 0; h <= height; h += 0.8) {
                    boolean edge = Math.abs(u) > half - 0.5 || h < 0.4 || h > height - 0.5;
                    double glint = Math.sin(i * 0.5 + u * 0.8 - h * 0.6);
                    if (edge || glint > 0.85) Fx.dust(center.clone().add(side.clone().multiply(u)).add(0, h, 0), edge ? 0xFFFFFF : Fx.rainbow((u + h) * 0.08 + i * 0.03), edge ? 1.2f : 1.0f);
                }
                for (Entity e : center.getWorld().getNearbyEntities(center.clone().add(0, height / 2, 0), half + 2, height / 2 + 2, half + 2)) {
                    Vector rel = e.getLocation().toVector().subtract(center.toVector());
                    double along = rel.dot(side), depth = rel.dot(fwd);
                    if (Math.abs(along) > half + 0.5 || rel.getY() < -0.5 || rel.getY() > height + 0.5 || Math.abs(depth) > 1.4) continue;
                    if (e instanceof Projectile pr) {
                        if (pr.getShooter() instanceof Player sh && Combat.isAlly(p, sh)) continue;
                        Vector v = pr.getVelocity();
                        Vector reflected = v.clone().subtract(fwd.clone().multiply(2 * v.dot(fwd)));
                        pr.setVelocity(reflected.multiply(1.1));
                        pr.setShooter(p);
                        Fx.burst(pr.getLocation(), 0xFFFFFF, 1.0, 20);
                        Fx.play(pr.getLocation(), "block.amethyst_block.hit", 1.3f, 1.8f);
                    } else if (e instanceof LivingEntity le && Combat.valid(p, le)) {
                        Combat.shove(le, fwd.clone().multiply(depth >= 0 ? 0.8 : -0.8).setY(0.2));
                    }
                }
                return true;
            });
            return true;
        }

        static boolean cannon(Ctx c) {
            Player p = c.p;
            Vector aim0 = c.flat();
            Mods.setFor(p, Attribute.MOVEMENT_SPEED, "prism_charge", -0.65, Operation.MULTIPLY_SCALAR_1, 80);
            Fx.play(p.getLocation(), "block.beacon.power_select", 1.6f, 0.6f);
            Fx.play(p.getLocation(), "block.amethyst_block.resonate", 1.8f, 0.5f);
            Kit.timer(p, Txt.b("☼  SPECTRUM CANNON", 0xFFB3F0), BossBar.Color.PINK, 76, c::alive);
            Map<UUID, Integer> lastHit = new HashMap<>();
            Sched.loop(1, 76, i -> {
                if (!c.alive()) return false;
                Location core = p.getLocation().add(0, 1.4, 0).add(aim0.clone().multiply(1.2));
                if (i < 44) {
                    double r = 0.25 + 0.55 * i / 43.0;
                    for (int k = 0; k < 7; k++) {
                        double a = i * 0.25 + k * Math.PI * 2 / 7, rad = 3.5 * (1.0 - i / 44.0) + 0.3;
                        Location orb = core.clone().add(Math.cos(a) * rad, Math.sin(a * 1.3) * rad * 0.7, Math.sin(a) * rad);
                        Fx.line(orb, core, 0.5, q -> Fx.dust(q, Fx.rainbow(0), 0.8f));
                        Fx.dust(orb, Fx.rainbow(k / 7.0), 1.6f);
                    }
                    for (int k = 0; k < 6; k++) {
                        double a = Math.PI * 2 * k / 6 + i * 0.3;
                        Vector v = new Vector(Math.cos(a), (k % 2 == 0 ? 1 : -1) * 0.8, Math.sin(a)).normalize().multiply(r);
                        Fx.line(core.clone().add(v), core.clone().add(v.clone().multiply(-1)), 0.18, q -> Fx.dust(q, 0xFFFFFF, 0.9f));
                    }
                    if (i % 10 == 0) Fx.play(core, "block.beacon.ambient", 1.5f, 0.6f + i * 0.03f);
                    return true;
                }
                int f = i - 44;
                double yaw = -20 + 40.0 * f / 31.0;
                Vector d = aim0.clone().rotateAroundY(Math.toRadians(yaw));
                d.setY(p.getLocation().getDirection().getY() * 0.35).normalize();
                RayTraceResult br = p.getWorld().rayTraceBlocks(core, d, 30, FluidCollisionMode.NEVER, true);
                double len = br == null ? 30 : br.getHitPosition().distance(core.toVector());
                Vector[] bs = Fx.basis(d);
                for (double s = 0; s <= len; s += 0.9) {
                    Location q = core.clone().add(d.clone().multiply(s));
                    for (int k = 0; k < 7; k++) {
                        double a = f * 0.35 + k * Math.PI * 2 / 7 + s * 0.15;
                        Fx.dust(q.clone().add(bs[0].clone().multiply(Math.cos(a) * 0.9)).add(bs[1].clone().multiply(Math.sin(a) * 0.9)), Fx.rainbow(k / 7.0 + s * 0.01), 1.3f);
                    }
                    Fx.dust(q, 0xFFFFFF, 1.8f);
                }
                Location end = core.clone().add(d.clone().multiply(len));
                Fx.burst(end, Fx.rainbow(f * 0.05), 1.4, 16);
                if (f % 6 == 0) Fx.play(core, "entity.warden.sonic_boom", 0.7f, 1.5f);
                for (LivingEntity v : Combat.foesLine(p, core, d, len, 1.5)) {
                    if (f - lastHit.getOrDefault(v.getUniqueId(), -99) < 8) continue;
                    lastHit.put(v.getUniqueId(), f);
                    c.hurt(v, 1.25);
                    Fx.burst(Kit.mid(v), Fx.rainbow(Fx.rnd()), 1.2, 16);
                }
                return true;
            });
            return true;
        }
    }

    // =====================================================================================  ORBIT
    static final class Orbit extends Gem {
        Orbit() {
            super("orbit", "Orbit", 0x7B5CFF, "⊚", Role.CONTROLLER, Material.ENDER_PEARL,
                "Everything falls toward something. Orbit chooses what.",
                new Passive("Zero-G", "Hold sneak in mid-air and gravity all but vanishes: you drift and glide with no fall damage until you let go."),
                new Ability("Crush Shot", "⬇", Material.OBSIDIAN, Kind.CONTROL, 24,
                    "Fire a gravity slug. It deals 2 hearts and Crushes the target for 3.5 seconds: heavy gravity, no jumping and slower movement. Airborne targets are slammed into the ground for 2 more hearts.", Orbit::crush),
                new Ability("Gravity Well", "◌", Material.DRAGON_BREATH, Kind.ZONE, 80,
                    "Open an inverted-gravity sphere at your aim for 5 seconds. Enemies drift upward and gather at its core, then gravity snaps back and slams them down for 2 hearts.", Orbit::well),
                new Ability("Singularity", "⚫", Material.BLACK_CONCRETE, Kind.CATACLYSM, 255,
                    "Birth a black hole. For 5 seconds it drags every enemy within 16 blocks toward it, crushing those near the core, then implodes in a 10 block blast for 4 hearts.", Orbit::singularity));
        }

        @Override public void tickFast(Player p, GemState s) {
            if (!p.isOnGround() && p.isSneaking() && !p.isInWater()) {
                Mods.setFor(p, Attribute.GRAVITY, "orbit_zerog", -0.072, Operation.ADD_NUMBER, 8);
                p.setFallDistance(0f);
                Fx.ring(p.getLocation().add(0, 1, 0), 0.7, 3, Math.random() * 6, q -> Fx.dust(q, 0x7B5CFF, 0.9f));
            }
        }

        @Override public void onUnequip(Player p) { Mods.clear(p, Attribute.GRAVITY, "orbit_zerog"); }

        static boolean crush(Ctx c) {
            Player p = c.p;
            Fx.play(c.feet(), "entity.warden.sonic_charge", 0.8f, 1.6f);
            Bolt.of(p, c.eye().add(c.dir().multiply(0.7)).subtract(0, 0.2, 0), c.dir(), 2.2, 34, 0.55)
                .trail(q -> {
                    Fx.dust(q, 0x2B1B5C, 1.5f, 2, 0.05);
                    Fx.spawn(Particle.REVERSE_PORTAL, q, 1, 0.05, 0.05, 0.05, 0.05);
                    Fx.ring(q, c.dir(), 0.4, 5, q.getX() * 4, r -> Fx.dust(r, 0x7B5CFF, 0.9f));
                })
                .onEntity((at, e) -> {
                    boolean air = !e.isOnGround();
                    c.hurt(e, 2.0);
                    StatusEngine.apply(e, Status.CRUSHED, 70, p);
                    Fx.play(at, "entity.generic.explode", 0.7f, 0.5f);
                    Fx.play(at, "block.anvil.land", 0.8f, 0.5f);
                    Sched.loop(1, 8, i -> { Fx.ring(Kit.mid(e).add(0, 1.2, 0), 1.4 - i * 0.15, 14, q -> Fx.dust(q, 0x7B5CFF, 1.2f)); return e.isValid(); });
                    if (air) {
                        Combat.shove(e, new Vector(0, -1.8, 0));
                        Sched.loop(1, 30, i -> {
                            if (!e.isValid()) return false;
                            if (e.isOnGround()) {
                                c.hurt(e, 2.0);
                                Fx.shock(e.getLocation(), 3.5, 4, 0x7B5CFF, Material.OBSIDIAN);
                                Fx.play(e.getLocation(), "entity.generic.explode", 1f, 0.6f);
                                return false;
                            }
                            return true;
                        });
                    }
                })
                .onBlock(at -> Fx.burst(at, 0x7B5CFF, 1.0, 14))
                .launch();
            return true;
        }

        static boolean well(Ctx c) {
            Player p = c.p;
            Location center = c.aimPoint(20).add(0, 3.0, 0);
            double r = 6.0;
            Fx.play(center, "block.end_portal.spawn", 1.6f, 0.5f);
            Fx.play(center, "entity.warden.sonic_charge", 1.2f, 0.5f);
            Sched.loop(2, 50, i -> {
                if (!c.alive()) return false;
                Fx.sphere(center, r, 60, q -> Fx.dust(q, i % 2 == 0 ? 0x7B5CFF : 0x2B1B5C, 1.2f));
                Fx.sphere(center, 0.7, 14, q -> Fx.dust(q, 0xE0D4FF, 1.4f));
                Fx.ring(center, new Vector(0.3, 1, 0.1).normalize(), r * 0.7, 24, i * 0.35, q -> Fx.dust(q, 0xB9A4FF, 1.0f));
                for (int k = 0; k < 6; k++) {
                    double a = Fx.rnd() * Math.PI * 2, rr = Fx.rnd() * r;
                    Location from = center.clone().add(Math.cos(a) * rr, Fx.rnd(-r, r) * 0.5, Math.sin(a) * rr);
                    Fx.line(from, from.clone().add(center.toVector().subtract(from.toVector()).multiply(0.25)), 0.25, q -> Fx.dust(q, 0xB9A4FF, 0.8f));
                }
                for (LivingEntity f : c.foes(center, r)) {
                    StatusEngine.apply(f, Status.WEIGHTLESS, 8, 1, -0.02, p);
                    Vector pull = center.toVector().subtract(Kit.mid(f).toVector());
                    double d = pull.length();
                    Vector v = d > 0.8 ? pull.normalize().multiply(0.1) : new Vector();
                    if (f.getLocation().getY() < center.getY() + 1) v.setY(Math.max(v.getY(), 0.12));
                    if (f.getLocation().getY() > center.getY() + 2) v.setY(Math.min(v.getY(), 0.0));
                    f.setVelocity(f.getVelocity().multiply(0.6).add(v));
                }
                return true;
            }, () -> {
                Fx.burst(center, 0x7B5CFF, 3.0, 50);
                Fx.play(center, "entity.generic.explode", 1.2f, 0.5f);
                Fx.play(center, "block.anvil.land", 1.2f, 0.5f);
                for (LivingEntity f : c.foes(center, r + 1)) {
                    StatusEngine.apply(f, Status.CRUSHED, 40, p);
                    c.hurt(f, 2.0);
                    Combat.shove(f, new Vector(0, -2.0, 0));
                }
            });
            return true;
        }

        static boolean singularity(Ctx c) {
            Player p = c.p;
            Location center = c.aimPoint(24).add(0, 3.0, 0);
            double reach = 16;
            int pull = 100;
            Fx.play(center, "entity.ender_dragon.growl", 1.6f, 0.4f);
            Fx.play(center, "block.end_portal.spawn", 2f, 0.4f);
            Kit.timer(p, Txt.b("⚫  SINGULARITY", 0x7B5CFF), BossBar.Color.PURPLE, pull, c::alive);
            Sched.loop(1, pull, i -> {
                if (!c.alive()) return false;
                double grow = Math.min(1.0, i / 20.0), core = 1.4 * grow;
                Fx.sphere(center, core, 40, q -> Fx.dust(q, 0x050010, 2.0f));
                for (int disk = 0; disk < 2; disk++) {
                    Vector normal = disk == 0 ? new Vector(0.25, 1, 0.1).normalize() : new Vector(-0.2, 1, 0.3).normalize();
                    for (int ring = 0; ring < 3; ring++) {
                        double rr = 2.2 + ring * 0.9;
                        int col = Fx.lerp(0xFFB347, 0x7B5CFF, ring / 2.0);
                        Fx.ring(center, normal, rr * grow, 22, i * (0.5 - ring * 0.1) * (disk == 0 ? 1 : -1), q -> Fx.dust(q, col, 1.4f));
                    }
                }
                for (int k = 0; k < 5; k++) {
                    Vector d = new Vector(Fx.rnd(-1, 1), Fx.rnd(-1, 1), Fx.rnd(-1, 1)).normalize();
                    double start = 6 + Fx.rnd() * 8;
                    Fx.line(center.clone().add(d.clone().multiply(start)), center.clone().add(d.clone().multiply(start * 0.55)), 0.4, q -> Fx.spawn(Particle.REVERSE_PORTAL, q, 1, 0, 0, 0, 0.0));
                }
                if (i % 16 == 0) Fx.play(center, "block.portal.ambient", 1.6f, 0.4f);
                for (LivingEntity f : c.foes(center, reach)) {
                    Vector to = center.toVector().subtract(Kit.mid(f).toVector());
                    double d = to.length();
                    if (d < 0.5) continue;
                    double force = 0.1 + 0.2 * (1.0 - d / reach);
                    f.setVelocity(f.getVelocity().multiply(0.7).add(to.normalize().multiply(force)));
                    if (d < 3.5) {
                        StatusEngine.apply(f, Status.CRUSHED, 10, p);
                        if (i % 10 == 0) c.hurt(f, 0.6);
                    }
                }
                return true;
            }, () -> {
                if (!p.isOnline()) return;
                Fx.play(center, "entity.generic.explode", 2f, 0.4f);
                Fx.play(center, "entity.dragon_fireball.explode", 2f, 0.5f);
                Fx.spawn(Particle.EXPLOSION_EMITTER, center, 3, 1.2, 1.2, 1.2, 0);
                Location ground = Fx.ground(center);
                Set<UUID> hit = new HashSet<>();
                Sched.loop(1, 8, i -> {
                    double r = 10.0 * (i + 1) / 8.0;
                    Fx.sphere(center, r, 110, q -> Fx.fade(q, 0xE0D4FF, 0x7B5CFF, 1.7f));
                    Fx.ring(ground, r, (int) (r * 6), q -> Fx.dust(Fx.ground(q), 0x7B5CFF, 1.3f));
                    for (LivingEntity f : c.foes(center, r + 1)) {
                        if (!hit.add(f.getUniqueId())) continue;
                        c.hurt(f, 4.0);
                        StatusEngine.clear(f, Status.CRUSHED);
                        Combat.away(center, f, 1.8, 0.7);
                    }
                    return true;
                });
            });
            return true;
        }
    }
}
