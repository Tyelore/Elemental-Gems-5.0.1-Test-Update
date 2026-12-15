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
import org.bukkit.entity.*;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.*;

/** Earth, life and rot: Terra, Flora, Mire, Decay. */
public final class TerraneGems {
    private TerraneGems() { }

    public static List<Gem> all() { return List.of(new Terra(), new Flora(), new Mire(), new Decay()); }

    // =====================================================================================  TERRA
    static final class Terra extends Gem {
        private static final Set<UUID> TITAN = new HashSet<>();
        private final Map<UUID, Long> shellCd = new HashMap<>(), shellUntil = new HashMap<>();

        Terra() {
            super("terra", "Terra", 0xB5895A, "▲", Role.VANGUARD, Material.DEEPSLATE,
                "Mountains do not run. They simply arrive.",
                new Passive("Bedrock Will", "You resist 35% of all knockback. Once every two minutes, dropping below 35% health forms a stone shell: 3 absorption hearts and half damage for 5 seconds."),
                new Ability("Stone Pillar", "▲", Material.STONE_BRICKS, Kind.MOBILITY, 32,
                    "Command the earth to lift you on a rising stone pillar, throwing nearby enemies aside. The pillar crumbles after 6 seconds and your landing is cushioned.", Terra::pillar),
                new Ability("Fault Line", "⌇", Material.DEEPSLATE_BRICKS, Kind.CONTROL, 80,
                    "Split the ground in an 18 block crack. Enemies on it are launched for 2.5 hearts and left Grounded, unable to jump for 3.5 seconds.", Terra::fault),
                new Ability("Colossus", "⛰", Material.NETHERITE_BLOCK, Kind.TRANSFORM, 260,
                    "Grow into a titan for 12 seconds: 60% bigger, 5 extra hearts, immune to knockback, longer reach. Melee hits and hard landings send out shockwaves.", Terra::colossus));
        }

        @Override public void onEquip(Player p) { Mods.set(p, Attribute.KNOCKBACK_RESISTANCE, "terra_will", 0.35, Operation.ADD_NUMBER); }

        @Override public void onUnequip(Player p) {
            Mods.clear(p, Attribute.KNOCKBACK_RESISTANCE, "terra_will");
            if (TITAN.remove(p.getUniqueId())) clearTitan(p);
        }

        private static void clearTitan(Player p) {
            for (Attribute a : List.of(Attribute.SCALE, Attribute.MAX_HEALTH, Attribute.KNOCKBACK_RESISTANCE, Attribute.ENTITY_INTERACTION_RANGE,
                Attribute.STEP_HEIGHT, Attribute.MOVEMENT_SPEED, Attribute.ATTACK_DAMAGE)) Mods.clear(p, a, "terra_titan");
        }

        @Override public void onDamaged(Player p, EntityDamageEvent e) {
            UUID id = p.getUniqueId();
            long now = System.currentTimeMillis();
            if (shellUntil.getOrDefault(id, 0L) > now) { e.setDamage(e.getDamage() * 0.5); return; }
            if (shellCd.getOrDefault(id, 0L) < now && p.getHealth() - e.getFinalDamage() <= Mods.max(p) * 0.35 && p.getHealth() > 0) {
                shellUntil.put(id, now + 5000L);
                shellCd.put(id, now + 120000L);
                p.setAbsorptionAmount(Math.max(p.getAbsorptionAmount(), 6.0));
                e.setDamage(e.getDamage() * 0.5);
                Location at = p.getLocation().add(0, 1, 0);
                Fx.play(at, "block.deepslate.break", 1.6f, 0.6f);
                Fx.play(at, "entity.iron_golem.repair", 1.2f, 0.7f);
                Fx.blocks(at, Material.DEEPSLATE, 50, 0.7);
                Sched.loop(2, 25, i -> {
                    Fx.ring(p.getLocation().add(0, 0.2 + i * 0.07, 0), 0.9, 8, i * 0.5, q -> Fx.blocks(q, Material.STONE, 1, 0.02));
                    return p.isOnline() && shellUntil.getOrDefault(id, 0L) > System.currentTimeMillis();
                });
            }
        }

        @Override public void onHit(Player p, LivingEntity victim, EntityDamageByEntityEvent e) {
            if (!TITAN.contains(p.getUniqueId())) return;
            Location at = victim.getLocation();
            Fx.shock(at, 3.6, 4, 0xA38B5A, Material.STONE);
            Fx.play(at, "entity.iron_golem.attack", 1.2f, 0.6f);
            for (LivingEntity f : Combat.foes(p, at, 3.6)) { if (f != victim) Combat.hurt(p, f, 1.0); Combat.shove(f, new Vector(0, 0.5, 0)); }
        }

        static boolean pillar(Ctx c) {
            Player p = c.p;
            Location base = p.getLocation();
            boolean terrain = Protection.canEdit(p, base, Material.STONE_BRICKS);
            Material[] mats = {Material.STONE_BRICKS, Material.POLISHED_ANDESITE, Material.CRACKED_STONE_BRICKS, Material.ANDESITE};
            Fx.play(base, "block.stone.break", 1.6f, 0.5f);
            Fx.play(base, "entity.iron_golem.damage", 1.2f, 0.6f);
            Fx.shock(base, 4.5, 6, 0xA38B5A, Material.STONE);
            for (LivingEntity f : c.foes(base, 3.5)) { c.hurt(f, 1.0); Combat.away(base, f, 0.9, 0.7); }
            Mods.setFor(p, Attribute.FALL_DAMAGE_MULTIPLIER, "terra_pillar", -0.7, Operation.MULTIPLY_SCALAR_1, 200);
            Sched.loop(1, 8, i -> {
                if (!c.alive()) return false;
                Vector old = p.getVelocity();
                p.setVelocity(new Vector(old.getX() * 0.5, 0.8, old.getZ() * 0.5));
                p.setFallDistance(0f);
                Block under = p.getLocation().subtract(0, 1.0, 0).getBlock();
                if (terrain && under.getType().isAir()) TempBlocks.place(p, under, mats[i % mats.length], 120);
                Fx.blocks(p.getLocation(), Material.STONE, 8, 0.5);
                Fx.ring(p.getLocation().add(0, 0.1, 0), 1.0, 10, q -> Fx.dust(q, 0xA38B5A, 1.3f));
                return true;
            }, () -> {
                Fx.play(p.getLocation(), "block.stone.place", 1.2f, 0.6f);
                if (terrain) {
                    Block top = p.getLocation().subtract(0, 1.0, 0).getBlock();
                    if (top.getType().isAir()) TempBlocks.place(p, top, Material.STONE_BRICKS, 110);
                }
            });
            return true;
        }

        static boolean fault(Ctx c) {
            Player p = c.p;
            Vector dir = c.flat();
            Location start = p.getLocation();
            Set<UUID> hit = new HashSet<>();
            Fx.play(start, "entity.warden.sonic_boom", 0.7f, 0.5f);
            Fx.play(start, "block.deepslate.break", 1.6f, 0.5f);
            Sched.loop(1, 11, i -> {
                for (int s = 0; s < 2; s++) {
                    double dist = 1.0 + (i * 2 + s) * 0.8;
                    Location pt = Fx.ground(start.clone().add(dir.clone().multiply(dist)));
                    Material under = pt.clone().subtract(0, 0.3, 0).getBlock().getType();
                    Material m = under.isSolid() ? under : Material.STONE;
                    Fx.blocks(pt, m, 14, 0.5);
                    Fx.dust(pt, 0x3B2F22, 1.6f, 6, 0.4);
                    Disp.block(pt, i % 2 == 0 ? Material.DEEPSLATE : Material.STONE, 0.55f, 1.5f, 0.55f, (float) (Fx.rnd() * 360), 12, true, false);
                    Fx.play(pt, "block.stone.break", 0.8f, 0.5f + (float) Fx.rnd() * 0.4f);
                    for (LivingEntity f : c.foes(pt.clone().add(0, 1, 0), 2.0)) {
                        if (!hit.add(f.getUniqueId())) continue;
                        c.hurt(f, 2.5);
                        Combat.shove(f, new Vector(0, 0.95, 0));
                        c.apply(f, Status.GROUNDED, 70);
                        Fx.burst(Kit.mid(f), 0xA38B5A, 1.6, 20);
                    }
                }
                return true;
            });
            return true;
        }

        static boolean colossus(Ctx c) {
            Player p = c.p;
            UUID id = p.getUniqueId();
            int dur = AbilityScope.dur(240);
            TITAN.add(id);
            Mods.setFor(p, Attribute.SCALE, "terra_titan", 0.6, Operation.ADD_NUMBER, dur);
            Mods.setFor(p, Attribute.MAX_HEALTH, "terra_titan", 10.0, Operation.ADD_NUMBER, dur);
            Mods.setFor(p, Attribute.KNOCKBACK_RESISTANCE, "terra_titan", 1.0, Operation.ADD_NUMBER, dur);
            Mods.setFor(p, Attribute.ENTITY_INTERACTION_RANGE, "terra_titan", 1.5, Operation.ADD_NUMBER, dur);
            Mods.setFor(p, Attribute.STEP_HEIGHT, "terra_titan", 0.6, Operation.ADD_NUMBER, dur);
            Mods.setFor(p, Attribute.MOVEMENT_SPEED, "terra_titan", -0.08, Operation.MULTIPLY_SCALAR_1, dur);
            Mods.setFor(p, Attribute.ATTACK_DAMAGE, "terra_titan", 3.0, Operation.ADD_NUMBER, dur);
            p.setHealth(Math.min(Mods.max(p), p.getHealth() + 10.0));
            Location at = p.getLocation();
            Fx.shock(at, 9, 8, 0xA38B5A, Material.DEEPSLATE);
            Fx.blocks(at.clone().add(0, 1, 0), Material.DEEPSLATE, 120, 1.2);
            Fx.play(at, "entity.ravager.roar", 1.5f, 0.5f);
            Fx.play(at, "entity.iron_golem.repair", 1.5f, 0.5f);
            for (LivingEntity f : c.foes(at, 6)) { Combat.away(at, f, 1.1, 0.5); c.hurt(f, 1.0); }
            Kit.timer(p, Txt.b("⛰  COLOSSUS", 0xB5895A), BossBar.Color.YELLOW, dur, () -> TITAN.contains(id));
            boolean[] airborne = {false};
            float[] maxFall = {0f};
            Sched.loop(1, dur, i -> {
                if (!c.alive() || !TITAN.contains(id)) return false;
                if (!p.isOnGround()) { airborne[0] = true; maxFall[0] = Math.max(maxFall[0], p.getFallDistance()); }
                else if (airborne[0]) {
                    airborne[0] = false;
                    if (maxFall[0] >= 2.5) {
                        Location l = p.getLocation();
                        Fx.shock(l, 7, 6, 0xA38B5A, Material.STONE);
                        Fx.play(l, "entity.generic.explode", 1.2f, 0.5f);
                        for (LivingEntity f : c.foes(l, 6)) { c.hurt(f, 2.5); Combat.away(l, f, 1.1, 0.7); }
                    }
                    maxFall[0] = 0f;
                }
                if (i % 9 == 0 && p.isOnGround() && p.getVelocity().lengthSquared() > 0.004) {
                    Fx.ring(p.getLocation().add(0, 0.1, 0), 1.7, 14, q -> Fx.blocks(q, Material.DIRT, 1, 0.05));
                    Fx.play(p.getLocation(), "entity.iron_golem.step", 1.0f, 0.5f);
                }
                return true;
            }, () -> {
                if (!TITAN.remove(id)) return;
                clearTitan(p);
                Fx.blocks(p.getLocation().add(0, 1, 0), Material.DEEPSLATE, 80, 1.0);
                Fx.play(p.getLocation(), "block.deepslate.break", 1.5f, 0.6f);
            });
            return true;
        }
    }

    // =====================================================================================  FLORA
    static final class Flora extends Gem {
        Flora() {
            super("flora", "Flora", 0xF58BCB, "❀", Role.VANGUARD, Material.PINK_PETALS,
                "A garden that bites back.",
                new Passive("Verdant Aura", "On living ground or in daylight you slowly regenerate, and trusted allies within 8 blocks regenerate with you. Petals drift wherever you walk."),
                new Ability("Vine Grapple", "⥁", Material.VINE, Kind.MOBILITY, 20,
                    "Lash out with a thorned vine and reel yourself to whatever it catches. Snagging an enemy hurts them for 1.5 hearts and roots them when you arrive.", Flora::grapple),
                new Ability("Bloom", "❁", Material.PINK_TULIP, Kind.SUPPORT, 75,
                    "Grow a giant flower for 7 seconds. Every second it heals you and your trusted allies 1.5 hearts, while enemies inside are tangled once and pricked by thorns.", Flora::bloom),
                new Ability("World Tree", "♣", Material.CHERRY_SAPLING, Kind.SUPPORT, 270,
                    "Raise a colossal blossoming tree for 11 seconds. It heals and shields you and your allies in a wide sanctuary while its roots seize and thrash every enemy inside.", Flora::tree));
        }

        private static final Set<Material> LIVING = EnumSet.of(Material.GRASS_BLOCK, Material.MOSS_BLOCK, Material.PODZOL, Material.MYCELIUM,
            Material.ROOTED_DIRT, Material.DIRT, Material.FLOWERING_AZALEA_LEAVES, Material.OAK_LEAVES, Material.CHERRY_LEAVES, Material.JUNGLE_LEAVES);

        @Override public void tick(Player p, GemState s) {
            Location l = p.getLocation();
            boolean ground = LIVING.contains(l.clone().subtract(0, 0.2, 0).getBlock().getType());
            boolean sun = p.getWorld().isDayTime() && l.getBlock().getLightFromSky() >= 14;
            if (ground || sun) { Combat.heal(p, 0.3); Fx.spawn(Particle.HAPPY_VILLAGER, l.clone().add(0, 1.1, 0), 1, 0.3, 0.3, 0.3, 0); }
            for (Player a : Combat.allies(p, l, 8)) { Combat.heal(a, 0.25); Fx.spawn(Particle.HEART, a.getLocation().add(0, 2.1, 0), 1, 0.2, 0.1, 0.2, 0); }
            Fx.spawn(Particle.CHERRY_LEAVES, l.clone().add(0, 2.2, 0), 1, 0.5, 0.2, 0.5, 0);
        }

        private static void vine(Location a, Location b, int phase) {
            Vector d = b.toVector().subtract(a.toVector());
            double len = d.length();
            if (len < 0.1) return;
            Vector dir = d.clone().multiply(1.0 / len);
            Vector[] bs = Fx.basis(dir);
            for (double t = 0; t <= len; t += 0.4) {
                double sway = Math.sin(t * 1.3 + phase * 0.8) * 0.14 * Math.min(1.0, t / 2.0);
                Location q = a.clone().add(dir.clone().multiply(t)).add(bs[0].clone().multiply(sway)).add(bs[1].clone().multiply(Math.cos(t * 1.1 + phase) * 0.1));
                Fx.dust(q, ((int) (t * 5) & 1) == 0 ? 0x3FA34D : 0x7BD66B, 1.15f);
                if (Fx.rnd() < 0.08) Fx.spawn(Particle.COMPOSTER, q, 1, 0.05, 0.05, 0.05, 0);
            }
        }

        static boolean grapple(Ctx c) {
            Player p = c.p;
            Location eye = c.eye();
            RayTraceResult r = p.getWorld().rayTrace(eye, eye.getDirection(), 28, FluidCollisionMode.NEVER, true, 0.7, e -> Combat.valid(p, e));
            if (r == null) return c.fail("Nothing to latch onto");
            Vector hv = r.getHitPosition();
            Location hit = new Location(p.getWorld(), hv.getX(), hv.getY(), hv.getZ());
            LivingEntity target = r.getHitEntity() instanceof LivingEntity le ? le : null;
            Fx.play(eye, "block.vine.step", 1.3f, 0.7f);
            Fx.play(eye, "entity.fishing_bobber.throw", 1f, 0.7f);
            Sched.loop(1, 24, i -> {
                if (!c.alive()) return false;
                Location hand = p.getLocation().add(0, 1.2, 0);
                Location end = target != null && target.isValid() ? Kit.mid(target) : hit;
                Location tip = hand.clone().add(end.toVector().subtract(hand.toVector()).multiply(Math.min(1.0, (i + 1) / 3.0)));
                vine(hand, tip, i);
                if (i < 2) return true;
                Vector toward = end.toVector().subtract(p.getLocation().add(0, 1, 0).toVector());
                if (toward.length() < 2.3) return false;
                p.setVelocity(toward.normalize().multiply(Math.min(1.25, 0.5 + i * 0.12)));
                p.setFallDistance(0f);
                return true;
            }, () -> {
                Fx.burst(hit, 0x3FA34D, 1.2, 18);
                if (target != null && target.isValid() && target.getLocation().distanceSquared(p.getLocation()) < 25) {
                    c.hurt(target, 1.5);
                    c.apply(target, Status.ROOT, 24);
                    Fx.spawn(Particle.COMPOSTER, Kit.mid(target), 24, 0.4, 0.6, 0.4, 0.1);
                    Fx.play(target.getLocation(), "block.sweet_berry_bush.pick_berries", 1.3f, 0.7f);
                }
            });
            return true;
        }

        static boolean bloom(Ctx c) {
            Player p = c.p;
            Location base = Fx.ground(c.aimPoint(20));
            Set<UUID> tangled = new HashSet<>();
            Fx.play(base, "block.azalea_leaves.break", 1.5f, 0.6f);
            Fx.play(base, "block.big_dripleaf.tilt_down", 1.2f, 0.7f);
            BlockDisplay stem = Disp.block(base, Material.LIME_CONCRETE, 0.16f, 0.05f, 0.16f, 0f, 150, true, false);
            Sched.later(2, () -> Disp.reshape(stem, 0.16f, 2.1f, 0.16f, 0f, 10, true));
            Sched.later(12, () -> {
                Location top = base.clone().add(0, 2.15, 0);
                Disp.block(top, Material.YELLOW_CONCRETE, 0.55f, 0.28f, 0.55f, 0f, 138, false, true);
                for (int k = 0; k < 6; k++) {
                    Location pet = top.clone().add(Math.cos(k * Math.PI / 3) * 0.6, -0.05, Math.sin(k * Math.PI / 3) * 0.6);
                    Disp.block(pet, Material.PINK_CONCRETE, 0.8f, 0.1f, 0.42f, k * 60f, 138, false, true);
                }
                Fx.burst(top, 0xF58BCB, 1.6, 30);
            });
            Sched.loop(2, 70, i -> {
                if (!c.alive()) return false;
                if (i % 2 == 0) Fx.ring(base.clone().add(0, 0.15, 0), 5, 36, i * 0.1, q -> Fx.dust(q, i % 4 == 0 ? 0xF58BCB : 0xFFE3F1, 1.1f));
                Fx.spawn(Particle.CHERRY_LEAVES, base.clone().add(0, 3.2, 0), 3, 2.5, 0.5, 2.5, 0);
                if (i >= 6 && i % 10 == 6) {
                    for (Player a : Combat.allies(p, base, 5)) heal(a, base);
                    if (p.getLocation().distanceSquared(base) <= 25) heal(p, base);
                    for (LivingEntity f : c.foes(base, 5)) {
                        c.hurt(f, 0.5);
                        if (tangled.add(f.getUniqueId())) { c.apply(f, Status.ROOT, 24); Fx.spawn(Particle.COMPOSTER, f.getLocation().add(0, 0.3, 0), 18, 0.3, 0.2, 0.3, 0.1); }
                    }
                }
                return true;
            });
            return true;
        }

        private static void heal(Player a, Location from) {
            Combat.heal(a, 3.0);
            Fx.spawn(Particle.HEART, a.getLocation().add(0, 2.0, 0), 3, 0.3, 0.2, 0.3, 0);
            Fx.line(from.clone().add(0, 2.1, 0), a.getLocation().add(0, 1, 0), 0.5, q -> Fx.dust(q, 0xFFB6DD, 0.9f));
        }

        static boolean tree(Ctx c) {
            Player p = c.p;
            Location base = Fx.ground(c.aimPoint(20));
            double radius = 12;
            int life = AbilityScope.dur(220);
            Fx.play(base, "entity.ravager.roar", 1.2f, 0.6f);
            Fx.play(base, "block.azalea_leaves.break", 1.6f, 0.5f);
            Fx.shock(base, radius, 12, 0x6BD66B, Material.MOSS_BLOCK);
            BlockDisplay trunk = Disp.block(base, Material.CHERRY_LOG, 2.2f, 0.1f, 2.2f, 0f, life, true, false);
            Sched.later(2, () -> Disp.reshape(trunk, 2.2f, 13f, 2.2f, 0f, 40, true));
            Sched.later(30, () -> {
                Location top = base.clone().add(0, 12.5, 0);
                float[][] blobs = {{10f, 3.4f}, {7.5f, 3.2f}, {5f, 2.6f}};
                for (int k = 0; k < blobs.length; k++) {
                    BlockDisplay leaf = Disp.block(top.clone().add(0, k * 1.9 - 1.2, 0), Material.CHERRY_LEAVES, 0.5f, 0.5f, 0.5f, k * 22f, life - 30, false, false);
                    final int kk = k;
                    Sched.later(2, () -> Disp.reshape(leaf, blobs[kk][0], blobs[kk][1], blobs[kk][0], kk * 22f, 24, false));
                }
                Fx.burst(top, 0xF58BCB, 5.0, 80);
            });
            Set<UUID> seized = new HashSet<>();
            Sched.loop(2, life / 2, i -> {
                if (!c.alive()) return false;
                Fx.spawn(Particle.CHERRY_LEAVES, base.clone().add(0, 8, 0), 14, radius * 0.5, 4, radius * 0.5, 0);
                if (i % 2 == 0) Fx.ring(Fx.ground(base), radius, 70, i * 0.05, q -> Fx.dust(Fx.ground(q), 0xFFB6DD, 1.2f));
                if (i % 10 == 5 && i > 18) {
                    for (Player a : Combat.allies(p, base, radius)) { Combat.heal(a, 4.0); a.setAbsorptionAmount(Math.min(6.0, a.getAbsorptionAmount() + 2.0)); Fx.spawn(Particle.HEART, a.getLocation().add(0, 2, 0), 3, 0.3, 0.2, 0.3, 0); }
                    if (p.getLocation().distanceSquared(base) <= radius * radius) { Combat.heal(p, 4.0); p.setAbsorptionAmount(Math.min(6.0, p.getAbsorptionAmount() + 2.0)); Fx.spawn(Particle.HEART, p.getLocation().add(0, 2, 0), 3, 0.3, 0.2, 0.3, 0); }
                }
                if (i % 25 == 12 && i > 18) {
                    for (LivingEntity f : c.foes(base, radius)) {
                        c.hurt(f, 1.5);
                        c.apply(f, Status.ROOT, 30);
                        seized.add(f.getUniqueId());
                        Fx.ring(f.getLocation().add(0, 0.1, 0), 0.8, 12, q -> Fx.dust(q, 0x3FA34D, 1.3f));
                        Fx.column(f.getLocation(), 1.6, 0.4, q -> Fx.dust(q, 0x2E7D32, 1.2f));
                        Fx.play(f.getLocation(), "block.roots.break", 1.4f, 0.6f);
                        Disp.block(f.getLocation(), Material.MANGROVE_ROOTS, 0.9f, 1.2f, 0.9f, (float) (Fx.rnd() * 360), 28, true, false);
                    }
                }
                return true;
            }, () -> { Fx.burst(base.clone().add(0, 10, 0), 0xF58BCB, 6.0, 90); Fx.play(base, "block.azalea_leaves.break", 1.6f, 0.4f); });
            return true;
        }
    }

    // =====================================================================================  MIRE
    static final class Mire extends Gem {
        private static final Map<UUID, int[]> STACKS = new HashMap<>();   // {count}
        private static final Map<UUID, Long> EXPIRES = new HashMap<>();

        Mire() {
            super("mire", "Mire", 0x7A5A32, "◍", Role.CONTROLLER, Material.MUD,
                "The swamp never forgets, and it never lets go.",
                new Passive("Mudskin", "Every hit you take hardens your hide: each stack (max 5, 8 seconds) reduces damage by 5%. Stacks refresh with each hit."),
                new Ability("Mud Glob", "◍", Material.CLAY_BALL, Kind.CONTROL, 26,
                    "Lob a heavy glob of mud. Where it lands a bog forms for 6 seconds: enemies in it are Bogged: half speed and almost no jumping.", Mire::glob),
                new Ability("Mud Surge", "≈", Material.PACKED_MUD, Kind.ASSAULT, 75,
                    "Send a rolling wall of mud 14 blocks forward. It shoves enemies along for 2 hearts and leaves them Bogged for 4 seconds.", Mire::surge),
                new Ability("Quagmire", "◉", Material.MANGROVE_ROOTS, Kind.ZONE, 250,
                    "Drown the area around you in a swamp for 10 seconds. Enemies inside are Bogged and grabbed by mud hands every couple of seconds; you move faster and keep full Mudskin.", Mire::quagmire));
        }

        static void setStacks(Player p, int n) { STACKS.computeIfAbsent(p.getUniqueId(), k -> new int[1])[0] = n; EXPIRES.put(p.getUniqueId(), System.currentTimeMillis() + 8000L); }
        static int stacks(Player p) {
            Long exp = EXPIRES.get(p.getUniqueId());
            if (exp == null || exp < System.currentTimeMillis()) return 0;
            int[] s = STACKS.get(p.getUniqueId());
            return s == null ? 0 : s[0];
        }

        @Override public void onDamaged(Player p, EntityDamageEvent e) {
            int n = stacks(p);
            if (n > 0) e.setDamage(e.getDamage() * (1.0 - 0.05 * n));
            if (e.getCause() == EntityDamageEvent.DamageCause.FALL) return;
            setStacks(p, Math.min(5, n + 1));
            Fx.dust(p.getLocation().add(0, 1, 0), 0x7A5A32, 1.4f, 10, 0.4);
            Fx.play(p.getLocation(), "block.mud.hit", 0.8f, 0.8f + n * 0.1f);
        }

        @Override public Component meter(Player p) {
            int n = stacks(p);
            if (n == 0) return null;
            return Txt.join(Txt.t("▮".repeat(n), 0xB88A52), Txt.t("▯".repeat(5 - n), Txt.DIM));
        }

        @Override public void onUnequip(Player p) { STACKS.remove(p.getUniqueId()); EXPIRES.remove(p.getUniqueId()); }

        static boolean glob(Ctx c) {
            Fx.play(c.feet(), "entity.slime.squish", 1.2f, 0.6f);
            Bolt.of(c.p, c.eye().add(c.dir().multiply(0.7)), c.dir().multiply(1.0).add(new Vector(0, 0.12, 0)), 1.25, 30, 0.7)
                .gravity(0.045)
                .trail(q -> { Fx.blocks(q, Material.MUD, 2, 0.1); Fx.dust(q, 0x5B3F22, 1.6f, 2, 0.1); })
                .onEntity((at, e) -> c.hurt(e, 1.5))
                .onEnd(at -> bog(c, at))
                .launch();
            return true;
        }

        private static void bog(Ctx c, Location at) {
            Location center = Fx.ground(at);
            double r = 3.8;
            Fx.play(center, "entity.slime.squish", 1.5f, 0.5f);
            Fx.play(center, "block.mud.place", 1.5f, 0.5f);
            Fx.blocks(center.clone().add(0, 0.6, 0), Material.MUD, 50, 0.9);
            Sched.loop(5, 24, i -> {
                if (!c.alive()) return false;
                Fx.disc(center.clone().add(0, 0.1, 0), r, 4, 24, q -> Fx.dust(q, Fx.rnd() < 0.5 ? 0x5B3F22 : 0x3E2B17, 1.5f));
                Fx.spawn(Particle.BUBBLE_POP, center.clone().add(0, 0.2, 0), 4, r * 0.5, 0.1, r * 0.5, 0.0);
                if (i % 3 == 0) Fx.blocks(center.clone().add((Fx.rnd() - 0.5) * r, 0.3, (Fx.rnd() - 0.5) * r), Material.MUD, 4, 0.1);
                for (LivingEntity f : c.foes(center, r)) { StatusEngine.apply(f, Status.BOG, 14, c.p); }
                return true;
            });
        }

        static boolean surge(Ctx c) {
            Player p = c.p;
            Vector dir = c.flat();
            Vector side = dir.clone().crossProduct(new Vector(0, 1, 0)).normalize();
            Location start = p.getLocation().add(dir.clone().multiply(1.5));
            Set<UUID> hit = new HashSet<>();
            List<BlockDisplay> wave = new ArrayList<>();
            for (int k = -2; k <= 2; k++) {
                Location at = Fx.ground(start.clone().add(side.clone().multiply(k * 1.25)));
                wave.add(Disp.block(at.clone().add(0, 0.55, 0), k % 2 == 0 ? Material.MUD : Material.PACKED_MUD, 1.5f, 1.2f, 1.5f, (float) Math.toDegrees(Math.atan2(-dir.getX(), dir.getZ())), 24, false, false));
            }
            Fx.play(start, "block.mud.break", 1.6f, 0.5f);
            Fx.play(start, "entity.ravager.step", 1.4f, 0.6f);
            Sched.loop(1, 16, i -> {
                Location center = start.clone().add(dir.clone().multiply(i * 0.9));
                for (int k = 0; k < wave.size(); k++) {
                    Location at = Fx.ground(center.clone().add(side.clone().multiply((k - 2) * 1.25)));
                    Disp.glide(wave.get(k), at.add(0, 0.55 + Math.sin(i * 0.8 + k) * 0.18, 0), 1);
                    Fx.blocks(at.clone().add(0, 0.4, 0), Material.MUD, 3, 0.4);
                    Fx.dust(at, 0x5B3F22, 1.6f, 3, 0.4);
                }
                for (LivingEntity f : c.foes(center.clone().add(0, 0.8, 0), 3.2)) {
                    if (Math.abs(f.getLocation().toVector().subtract(center.toVector()).dot(side)) > 3.4) continue;
                    if (hit.add(f.getUniqueId())) { c.hurt(f, 2.0); c.apply(f, Status.BOG, 80); Fx.burst(Kit.mid(f), 0x5B3F22, 1.4, 20); }
                    Combat.shove(f, dir.clone().multiply(0.85).setY(0.2));
                }
                return true;
            }, () -> {
                Location end = start.clone().add(dir.clone().multiply(14.4));
                Fx.blocks(end.clone().add(0, 0.7, 0), Material.MUD, 60, 1.5);
                Fx.play(end, "block.mud.place", 1.6f, 0.6f);
            });
            return true;
        }

        static boolean quagmire(Ctx c) {
            Player p = c.p;
            Location center = p.getLocation().clone();
            double radius = 12;
            int dur = AbilityScope.dur(200);
            Fx.play(center, "entity.warden.emerge", 1.2f, 0.7f);
            Fx.play(center, "block.mud.place", 1.8f, 0.4f);
            Fx.shock(center, radius, 10, 0x5B3F22, Material.MUD);
            Kit.timer(p, Txt.b("◉  QUAGMIRE", 0xB88A52), BossBar.Color.GREEN, dur, c::alive);
            Sched.loop(2, dur / 2, i -> {
                if (!c.alive()) return false;
                for (int k = 0; k < 22; k++) {
                    double a = Fx.rnd() * Math.PI * 2, r = Math.sqrt(Fx.rnd()) * radius;
                    Location q = Fx.ground(center.clone().add(Math.cos(a) * r, 0, Math.sin(a) * r));
                    if (k % 3 == 0) Fx.dust(q, 0x4A3418, 1.7f);
                    else if (k % 3 == 1) Fx.spawn(Particle.BUBBLE_POP, q, 1, 0.2, 0.05, 0.2, 0);
                    else Fx.blocks(q.add(0, 0.2, 0), Material.MUD, 2, 0.1);
                }
                if (i % 5 == 0) Fx.ring(Fx.ground(center), radius, 80, q -> Fx.dust(Fx.ground(q), 0x6E8B3D, 1.2f));
                if (p.getLocation().distanceSquared(center) < radius * radius) {
                    Mods.setFor(p, Attribute.MOVEMENT_SPEED, "mire_domain", 0.25, Operation.MULTIPLY_SCALAR_1, 6);
                    setStacks(p, 5);
                }
                List<LivingEntity> foes = new ArrayList<>(c.foes(center, radius));
                for (LivingEntity f : foes) StatusEngine.apply(f, Status.BOG, 10, p);
                if (i % 18 == 6 && !foes.isEmpty()) {
                    Collections.shuffle(foes);
                    for (LivingEntity f : foes.subList(0, Math.min(3, foes.size()))) {
                        c.hurt(f, 1.5);
                        c.apply(f, Status.ROOT, 26);
                        Fx.play(f.getLocation(), "block.mud.break", 1.4f, 0.5f);
                        for (int k = 0; k < 3; k++) {
                            double a = k * 2.094 + Fx.rnd();
                            BlockDisplay hand = Disp.block(f.getLocation().add(Math.cos(a) * 0.7, 0, Math.sin(a) * 0.7), Material.MUD, 0.45f, 0.05f, 0.45f, (float) (a * 57.3), 26, true, false);
                            Sched.later(1, () -> Disp.reshape(hand, 0.45f, 1.7f, 0.45f, 0f, 5, true));
                        }
                    }
                }
                return true;
            });
            return true;
        }
    }

    // =====================================================================================  DECAY
    static final class Decay extends Gem {
        Decay() {
            super("decay", "Decay", 0x85609B, "☣", Role.VANGUARD, Material.WITHER_ROSE,
                "Everything ends. Decay simply makes it faster.",
                new Passive("Atrophy", "Melee hits wither the target: each stack (max 6, 8 seconds) removes 0.75 hearts of their maximum health, and every hit mends you slightly."),
                new Ability("Rot Bolt", "☣", Material.SPIDER_EYE, Kind.ASSAULT, 22,
                    "Throw a lump of rot. It bursts into spores for 2 hearts, inflicts Rot (damage over time with reduced healing) and strips every beneficial potion effect from enemies it touches.", Decay::bolt),
                new Ability("Grave Wither", "✝", Material.DEEPSLATE_TILES, Kind.ZONE, 85,
                    "Plant a cursed grave for 7 seconds. Inside it healing is blocked, absorption hearts rot away and enemies steadily lose maximum health.", Decay::grave),
                new Ability("Entropy", "∞", Material.WITHER_SKELETON_SKULL, Kind.CATACLYSM, 255,
                    "A wave of decay sweeps 18 blocks out. Every enemy it touches loses 40% of their maximum health for 12 seconds, is stripped of buffs, and has all their gem cooldowns extended.", Decay::entropy));
        }

        @Override public void onHit(Player p, LivingEntity victim, EntityDamageByEntityEvent e) {
            StatusEngine.apply(victim, Status.ATROPHY, 160, 1, 1.5, p);
            Combat.heal(p, 0.5);
            Fx.spawn(Particle.ASH, Kit.mid(victim), 12, 0.3, 0.5, 0.3, 0.02);
            Fx.dust(Kit.mid(victim), 0x85609B, 1.3f, 6, 0.3);
        }

        static boolean bolt(Ctx c) {
            Fx.play(c.feet(), "entity.witch.throw", 1.2f, 0.6f);
            Bolt.of(c.p, c.eye().add(c.dir().multiply(0.7)), c.dir(), 0.95, 24, 0.7)
                .trail(q -> {
                    Fx.dust(q, 0x85609B, 1.5f, 2, 0.12);
                    Fx.spawn(Particle.SQUID_INK, q, 1, 0.05, 0.05, 0.05, 0.01);
                    Fx.spawn(Particle.SPORE_BLOSSOM_AIR, q, 1, 0.15, 0.15, 0.15, 0);
                })
                .onEnd(at -> {
                    Fx.burst(at, 0x85609B, 3.0, 50);
                    Fx.spawn(Particle.ASH, at, 80, 1.5, 1.2, 1.5, 0.02);
                    Fx.blocks(at, Material.DEAD_BUSH, 30, 1.0);
                    Fx.play(at, "entity.wither.hurt", 0.8f, 0.4f);
                    Fx.play(at, "block.sculk.spread", 1.5f, 0.6f);
                    for (LivingEntity f : c.foes(at, 3.6)) {
                        c.hurt(f, 2.0);
                        StatusEngine.apply(f, Status.ROT, 120, 2, 0, c.p);
                        purge(f);
                    }
                })
                .launch();
            return true;
        }

        static void purge(LivingEntity f) {
            for (PotionEffect pe : new ArrayList<>(f.getActivePotionEffects()))
                if (pe.getType().getCategory() == org.bukkit.potion.PotionEffectTypeCategory.BENEFICIAL) f.removePotionEffect(pe.getType());
        }

        static boolean grave(Ctx c) {
            Player p = c.p;
            Location center = Fx.ground(c.aimPoint(18));
            double r = 5;
            Fx.play(center, "block.sculk_shrieker.shriek", 1.4f, 0.5f);
            Fx.play(center, "entity.wither.spawn", 0.6f, 1.5f);
            Disp.block(center.clone().add(0, 0.6, 0), Material.POLISHED_DEEPSLATE, 0.95f, 1.2f, 0.3f, (float) (Fx.rnd() * 360), 150, false, false);
            Sched.loop(5, 28, i -> {
                if (!c.alive()) return false;
                Fx.ring(center.clone().add(0, 0.1, 0), r, 40, i * 0.2, q -> Fx.dust(Fx.ground(q), i % 2 == 0 ? 0x85609B : 0x3A2A44, 1.4f));
                Fx.spawn(Particle.SOUL, center.clone().add((Fx.rnd() - 0.5) * 2 * r, 0.3, (Fx.rnd() - 0.5) * 2 * r), 3, 0.1, 0.3, 0.1, 0.02);
                Fx.blocks(center.clone().add((Fx.rnd() - 0.5) * r, 0.2, (Fx.rnd() - 0.5) * r), Material.COARSE_DIRT, 3, 0.2);
                for (LivingEntity f : c.foes(center, r)) {
                    StatusEngine.apply(f, Status.ANTIHEAL, 25, 1, 1.0, p);
                    f.setAbsorptionAmount(0);
                    if (i % 4 == 0) { StatusEngine.apply(f, Status.ATROPHY, 120, 1, 1.5, p); Fx.spawn(Particle.ASH, Kit.mid(f), 10, 0.3, 0.5, 0.3, 0.02); }
                }
                return true;
            });
            return true;
        }

        static boolean entropy(Ctx c) {
            Player p = c.p;
            Location origin = p.getLocation().clone();
            double max = 18;
            Set<UUID> caught = new HashSet<>();
            Fx.play(origin, "entity.wither.spawn", 1.2f, 0.6f);
            Fx.play(origin, "block.sculk_catalyst.bloom", 1.6f, 0.5f);
            Fx.play(origin, "entity.warden.sonic_charge", 1.2f, 0.5f);
            Sched.loop(1, 30, i -> {
                double r = max * (i + 1) / 30.0;
                Fx.sphere(origin.clone().add(0, 1, 0), r, 90, q -> Fx.dust(q, Fx.rnd() < 0.5 ? 0x85609B : 0x2B1B35, 1.5f));
                Fx.ring(Fx.ground(origin), r, (int) (r * 7), q -> { Location g = Fx.ground(q); Fx.dust(g, 0x4B3B4F, 1.5f); if (Fx.rnd() < 0.2) Fx.blocks(g, Material.DEAD_BUSH, 1, 0.1); });
                for (LivingEntity f : c.foes(origin, r)) {
                    if (!caught.add(f.getUniqueId())) continue;
                    Mods.setFor(f, Attribute.MAX_HEALTH, "decay_entropy", -0.4, Operation.MULTIPLY_SCALAR_1, AbilityScope.dur(240));
                    purge(f);
                    StatusEngine.apply(f, Status.ROT, 160, 2, 0, p);
                    StatusEngine.apply(f, Status.ANTIHEAL, 160, 1, 0.7, p);
                    c.hurt(f, 1.5);
                    if (f instanceof Player vp) {
                        GemState st = ElementalGemsPlugin.get().active(vp);
                        if (st != null) for (int s = 1; s <= 3; s++) {
                            long rem = Cooldowns.remaining(vp.getUniqueId(), st.token(), s);
                            if (rem > 0) Cooldowns.start(vp.getUniqueId(), st.token(), s, rem + 8000L);
                            else Cooldowns.start(vp.getUniqueId(), st.token(), s, 5000L);
                        }
                        vp.sendActionBar(Txt.t("☣  Entropy withers your gem", 0x85609B));
                    }
                    Fx.burst(Kit.mid(f), 0x85609B, 1.8, 30);
                    Fx.play(f.getLocation(), "entity.wither.hurt", 1f, 0.5f);
                }
                return true;
            });
            return true;
        }
    }
}
