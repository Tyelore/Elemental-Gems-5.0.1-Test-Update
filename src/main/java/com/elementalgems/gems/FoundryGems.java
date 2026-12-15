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
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.*;
import java.util.function.Consumer;

/** Metal, blood, venom and sound: Alloy, Crimson, Toxin, Echo. */
public final class FoundryGems {
    private FoundryGems() { }

    public static List<Gem> all() { return List.of(new Alloy(), new Crimson(), new Toxin(), new Echo()); }

    private static final Set<UUID> MOON_SHIFTED = new HashSet<>();

    public static void cleanupAll() {
        for (UUID id : new ArrayList<>(MOON_SHIFTED)) { Player p = Bukkit.getPlayer(id); if (p != null) p.resetPlayerTime(); }
        MOON_SHIFTED.clear();
    }

    /** Expanding ground-hugging band. Entities are hit once as it passes; jump over it to dodge. */
    private static void wave(Ctx c, Location center, double maxR, int ticks, int rgb, Consumer<LivingEntity> onHit) {
        Location base = Fx.ground(center);
        Set<UUID> hit = new HashSet<>();
        Sched.loop(1, ticks, i -> {
            double r = maxR * (i + 1) / ticks;
            Fx.ring(base, r, (int) Math.max(18, r * 7), i * 0.1, q -> {
                Location g = Fx.ground(q);
                for (double h = 0.15; h < 1.2; h += 0.5) Fx.dust(g.clone().add(0, h, 0), rgb, 1.3f);
            });
            for (LivingEntity f : c.foes(base.clone().add(0, 0.8, 0), r + 1.2)) {
                if (hit.contains(f.getUniqueId())) continue;
                Vector rel = f.getLocation().toVector().subtract(base.toVector());
                double d = Math.sqrt(rel.getX() * rel.getX() + rel.getZ() * rel.getZ());
                if (Math.abs(d - r) > 1.2 || rel.getY() > 1.1) continue;
                hit.add(f.getUniqueId());
                onHit.accept(f);
            }
            return true;
        });
    }

    // =====================================================================================  ALLOY
    static final class Alloy extends Gem {
        private static final Map<UUID, Integer> PLATES = new HashMap<>();
        private static final Map<UUID, Long> NEXT = new HashMap<>();
        private static final Set<UUID> CHARGING = new HashSet<>();

        Alloy() {
            super("alloy", "Alloy", 0xC7D1D8, "▣", Role.VANGUARD, Material.IRON_INGOT,
                "Forged, folded and quenched. It does not break. It breaks you.",
                new Passive("Tempered Plating", "You wear three self-repairing plates. Each plate absorbs 40% of one incoming hit and shoves the attacker back. A spent plate regrows after 8 seconds."),
                new Ability("Shield Charge", "⛨", Material.SHIELD, Kind.MOBILITY, 28,
                    "Lower your shoulder and ram forward behind a massive shield. You take half damage while charging; everyone you slam takes 2 hearts and is stunned briefly.", Alloy::charge),
                new Ability("Anvil Drop", "▼", Material.ANVIL, Kind.ASSAULT, 70,
                    "Mark an area. After a short warning a giant anvil crashes down for 4 hearts, stuns everyone caught for 0.8 seconds and sends a shockwave outward.", Alloy::anvil),
                new Ability("Arsenal", "⚔", Material.NETHERITE_SWORD, Kind.CATACLYSM, 250,
                    "Conjure ten spectral blades above your shoulders, then hurl them one after another at the enemies around you. Each blade aims where its target is heading and deals 0.9 hearts with splash.", Alloy::arsenal));
        }

        @Override public void onEquip(Player p) { PLATES.put(p.getUniqueId(), 3); }
        @Override public void onUnequip(Player p) { PLATES.remove(p.getUniqueId()); CHARGING.remove(p.getUniqueId()); }

        @Override public void tick(Player p, GemState s) {
            UUID id = p.getUniqueId();
            int n = PLATES.getOrDefault(id, 3);
            if (n < 3 && NEXT.getOrDefault(id, 0L) < System.currentTimeMillis()) {
                PLATES.put(id, n + 1);
                NEXT.put(id, System.currentTimeMillis() + 8000L);
                Fx.play(p.getLocation(), "block.anvil.use", 0.5f, 1.8f);
                Fx.spawn(Particle.CRIT, p.getLocation().add(0, 1, 0), 10, 0.4, 0.5, 0.4, 0.2);
            }
        }

        @Override public Component meter(Player p) {
            int n = PLATES.getOrDefault(p.getUniqueId(), 3);
            return Txt.join(Txt.t("◆".repeat(n), 0xC7D1D8), Txt.t("◇".repeat(3 - n), Txt.DIM));
        }

        @Override public void onDamaged(Player p, EntityDamageEvent e) {
            UUID id = p.getUniqueId();
            if (CHARGING.contains(id)) { e.setDamage(e.getDamage() * 0.5); return; }
            EntityDamageEvent.DamageCause cause = e.getCause();
            if (cause == EntityDamageEvent.DamageCause.FALL || cause == EntityDamageEvent.DamageCause.VOID || cause == EntityDamageEvent.DamageCause.STARVATION
                || cause == EntityDamageEvent.DamageCause.SUFFOCATION || cause == EntityDamageEvent.DamageCause.DROWNING || cause == EntityDamageEvent.DamageCause.KILL) return;
            int n = PLATES.getOrDefault(id, 0);
            if (n <= 0) return;
            PLATES.put(id, n - 1);
            if (n == 3) NEXT.put(id, System.currentTimeMillis() + 8000L);
            e.setDamage(e.getDamage() * 0.6);
            Location at = p.getLocation().add(0, 1.1, 0);
            Fx.spawn(Particle.CRIT, at, 20, 0.5, 0.5, 0.5, 0.4);
            Fx.spawn(Particle.ELECTRIC_SPARK, at, 14, 0.5, 0.5, 0.5, 0.3);
            Fx.dust(at, 0xC7D1D8, 1.6f, 10, 0.5);
            Fx.play(at, "item.shield.block", 1.2f, 0.9f);
            if (e instanceof EntityDamageByEntityEvent ee && ee.getDamager() instanceof LivingEntity att && Combat.valid(p, att)) Combat.away(p.getLocation(), att, 0.7, 0.25);
        }

        private static float yawOf(Vector d) { return (float) Math.toDegrees(Math.atan2(-d.getX(), d.getZ())); }

        static boolean charge(Ctx c) {
            Player p = c.p;
            Vector dir = c.flat();
            UUID id = p.getUniqueId();
            CHARGING.add(id);
            Set<UUID> hit = new HashSet<>();
            ItemDisplay shield = Disp.item(p.getLocation().add(dir.clone().multiply(1.3)).add(0, 1.0, 0), new ItemStack(Material.SHIELD), 2.0f, yawOf(dir), 16, true);
            Fx.play(p.getLocation(), "entity.iron_golem.attack", 1.4f, 0.6f);
            Fx.play(p.getLocation(), "item.armor.equip_iron", 1.4f, 0.6f);
            Kit.dash(p, dir, 1.25, 10, 0.12, i -> {
                Location front = p.getLocation().add(dir.clone().multiply(1.5)).add(0, 1.0, 0);
                Disp.glide(shield, front, 1);
                Fx.spawn(Particle.CRIT, front, 6, 0.4, 0.5, 0.4, 0.3);
                Fx.dust(front, 0xC7D1D8, 1.5f, 6, 0.45);
                Fx.ring(p.getLocation().add(0, 0.1, 0), 0.9, 8, i * 0.7, q -> Fx.spawn(Particle.SMOKE, q, 1, 0.05, 0.02, 0.05, 0.01));
                for (LivingEntity f : c.foes(front, 1.9)) {
                    if (!hit.add(f.getUniqueId())) continue;
                    c.hurt(f, 2.0);
                    c.apply(f, Status.STUN, 8);
                    Combat.shove(f, dir.clone().multiply(1.1).setY(0.35));
                    Fx.burst(Kit.mid(f), 0xC7D1D8, 1.5, 24);
                    Fx.play(f.getLocation(), "item.shield.block", 1.6f, 0.6f);
                    Fx.play(f.getLocation(), "block.anvil.land", 0.8f, 1.2f);
                }
            });
            Sched.later(12, () -> { CHARGING.remove(id); Fx.shock(p.getLocation(), 3.5, 4, 0xC7D1D8, Material.IRON_BLOCK); });
            return true;
        }

        static boolean anvil(Ctx c) {
            Player p = c.p;
            Location spot = Fx.ground(c.aimPoint(22));
            double r = 3.4;
            Fx.play(spot, "block.anvil.place", 1.4f, 0.5f);
            Sched.loop(2, 11, i -> {
                double rr = r * (1.0 - i / 12.0) + 0.4;
                Fx.ring(spot.clone().add(0, 0.1, 0), r, 30, q -> Fx.dust(q, 0xFF4A4A, 1.2f));
                Fx.ring(spot.clone().add(0, 0.1, 0), rr, 24, q -> Fx.dust(q, 0xFFD2D2, 1.2f));
                if (i % 3 == 0) Fx.play(spot, "block.note_block.bit", 1.2f, 0.5f + i * 0.1f);
                return true;
            }, () -> {
                Location top = spot.clone().add(0, 18, 0);
                BlockDisplay anvil = Disp.block(top, Material.ANVIL, 3.0f, 3.0f, 3.0f, (float) (Fx.rnd() * 90), 50, true, false);
                Sched.later(1, () -> Disp.glide(anvil, spot, 7));
                Sched.later(8, () -> {
                    Fx.shock(spot, 7, 6, 0xC7D1D8, Material.IRON_BLOCK);
                    Fx.burst(spot.clone().add(0, 1, 0), 0xC7D1D8, 2.5, 50);
                    Fx.spawn(Particle.CRIT, spot, 80, 2, 0.5, 2, 0.5);
                    Fx.play(spot, "block.anvil.land", 2f, 0.5f);
                    Fx.play(spot, "entity.generic.explode", 1.2f, 0.7f);
                    for (LivingEntity f : c.foes(spot, 6)) {
                        double d = f.getLocation().distance(spot);
                        c.hurt(f, d < r + 0.6 ? 4.0 : 2.0);
                        if (d < r + 0.6) c.apply(f, Status.STUN, 16);
                        Combat.away(spot, f, 1.1, 0.55);
                    }
                });
            });
            return true;
        }

        static boolean arsenal(Ctx c) {
            Player p = c.p;
            final int count = 10;
            Vector fwd = c.flat();
            Vector side = fwd.clone().crossProduct(new Vector(0, 1, 0)).normalize();
            Material[] types = {Material.NETHERITE_SWORD, Material.DIAMOND_SWORD, Material.IRON_SWORD};
            ItemDisplay[] swords = new ItemDisplay[count];
            Location[] home = new Location[count];
            Fx.play(p.getLocation(), "item.armor.equip_netherite", 1.6f, 0.6f);
            Fx.play(p.getLocation(), "block.anvil.use", 1.4f, 0.6f);
            Fx.play(p.getLocation(), "block.beacon.activate", 1.4f, 1.6f);
            for (int k = 0; k < count; k++) {
                double u = (k - (count - 1) / 2.0) / ((count - 1) / 2.0);
                home[k] = p.getLocation().add(0, 2.5 + (1 - u * u) * 0.9, 0).subtract(fwd.clone().multiply(1.4)).add(side.clone().multiply(u * 3.6));
                swords[k] = Disp.item(p.getLocation().add(0, 1.2, 0), new ItemStack(types[k % 3]), 1.5f, 0f, 90, true);
                Disp.aimItem(swords[k], fwd.clone().setY(0.5), 1.5f);
            }
            Sched.loop(1, 20, i -> {
                if (!c.alive()) return false;
                for (int k = 0; k < count; k++) {
                    Location target = p.getLocation().add(home[k].toVector().subtract(c.feet().toVector())).add(0, Math.sin(i * 0.3 + k) * 0.12, 0);
                    Disp.glide(swords[k], target, 2);
                    Disp.aimItem(swords[k], fwd.clone().setY(0.55), 1.5f);
                    if (i % 3 == 0) Fx.spawn(Particle.END_ROD, target, 1, 0.1, 0.1, 0.1, 0.0);
                }
                return true;
            }, () -> {
                List<LivingEntity> foes = new ArrayList<>(c.foes(p.getLocation(), 28));
                foes.sort(Comparator.comparingDouble(f -> f.getLocation().distanceSquared(p.getLocation())));
                for (int k = 0; k < count; k++) {
                    final int kk = k;
                    final LivingEntity tgt = foes.isEmpty() ? null : foes.get(k % foes.size());
                    Sched.later(2L * k + 1, () -> fire(c, swords[kk], tgt, fwd));
                }
            });
            return true;
        }

        private static void fire(Ctx c, ItemDisplay sword, LivingEntity tgt, Vector fwd) {
            if (sword == null || !sword.isValid()) return;
            Location start = sword.getLocation();
            Location aim;
            if (tgt != null && tgt.isValid()) aim = Kit.mid(tgt).add(tgt.getVelocity().multiply(Math.min(12.0, start.distance(tgt.getLocation()) / 2.0)));
            else aim = start.clone().add(fwd.clone().multiply(24));
            Vector dir = aim.toVector().subtract(start.toVector());
            if (dir.lengthSquared() < 0.01) dir = fwd.clone();
            double total = dir.length();
            dir.normalize();
            Disp.aimItem(sword, dir, 1.6f);
            Fx.play(start, "item.trident.throw", 1.2f, 1.4f);
            final Vector d = dir;
            double[] dist = {0};
            Sched.loop(1, 30, i -> {
                if (!sword.isValid()) return false;
                dist[0] += 2.1;
                Location next = start.clone().add(d.clone().multiply(Math.min(dist[0], total)));
                if (!next.getBlock().isPassable() || dist[0] >= total) {
                    impact(c, next, tgt);
                    Disp.kill(sword);
                    return false;
                }
                Disp.glide(sword, next, 1);
                Fx.dust(next, 0xC7D1D8, 1.2f, 2, 0.05);
                Fx.spawn(Particle.CRIT, next, 1, 0.05, 0.05, 0.05, 0.0);
                return true;
            }, () -> Disp.kill(sword));
        }

        private static void impact(Ctx c, Location at, LivingEntity tgt) {
            Fx.burst(at, 0xC7D1D8, 1.4, 22);
            Fx.spawn(Particle.EXPLOSION, at, 1, 0, 0, 0, 0);
            Fx.spawn(Particle.CRIT, at, 24, 0.5, 0.5, 0.5, 0.4);
            Fx.play(at, "entity.arrow.hit", 1.2f, 0.6f);
            Fx.play(at, "item.trident.hit", 1.2f, 1.2f);
            for (LivingEntity f : c.foes(at, 2.4)) c.hurt(f, f == tgt ? 0.9 : 0.5);
        }
    }

    // =====================================================================================  CRIMSON
    static final class Crimson extends Gem {
        private static final Set<UUID> PACT = new HashSet<>();
        private static final Set<UUID> MOON = new HashSet<>();

        Crimson() {
            super("crimson", "Crimson", 0xB51235, "♥", Role.VANGUARD, Material.REDSTONE,
                "Every wound is a transaction. Crimson always collects.",
                new Passive("Sanguine Edge", "Your melee hits heal you for 12% of the damage dealt, doubled while you are below 40% health."),
                new Ability("Blood Tether", "∿", Material.CRIMSON_ROOTS, Kind.CONTROL, 30,
                    "Bind an enemy within 18 blocks with a crimson tether for 4 seconds. Every second it drains 0.9 hearts from them and returns 70% of it to you, and it cripples their healing.", Crimson::tether),
                new Ability("Blood Pact", "☩", Material.NETHER_WART, Kind.SUPPORT, 65,
                    "Pay 1.5 hearts of your own life for 7 seconds of power: melee hits deal 2 extra hearts, cause stacking Bleed and heal you twice as much.", Crimson::pact),
                new Ability("Blood Moon", "☽", Material.RED_NETHER_BRICKS, Kind.TRANSFORM, 255,
                    "A blood moon rises over a 16 block radius for 10 seconds. Enemies bleed and take 20% more damage, the sky bleeds red, and you move faster and heal from every blow. Each bleeding enemy at the end heals you 1 heart.", Crimson::moon));
        }

        @Override public void onHit(Player p, LivingEntity victim, EntityDamageByEntityEvent e) {
            UUID id = p.getUniqueId();
            double dmg = e.getFinalDamage();
            double pct = p.getHealth() < Mods.max(p) * 0.4 ? 0.24 : 0.12;
            if (PACT.contains(id)) { pct *= 2; StatusEngine.apply(victim, Status.BLEED, 120, 1, 0, p); }
            if (MOON.contains(id)) { pct = Math.max(pct, 0.3); StatusEngine.apply(victim, Status.BLEED, 100, 1, 0, p); }
            Combat.heal(p, Math.max(0.3, dmg * pct));
            Fx.dust(p.getLocation().add(0, 1.2, 0), 0xB51235, 1.2f, 6, 0.3);
            Fx.dust(Kit.mid(victim), 0xB51235, 1.4f, 6, 0.3);
        }

        @Override public void onUnequip(Player p) {
            UUID id = p.getUniqueId();
            PACT.remove(id);
            MOON.remove(id);
            Mods.clear(p, Attribute.ATTACK_DAMAGE, "crimson_pact");
            Mods.clear(p, Attribute.MOVEMENT_SPEED, "crimson_moon");
            if (MOON_SHIFTED.remove(id)) p.resetPlayerTime();
        }

        static boolean tether(Ctx c) {
            LivingEntity t = c.aim(18);
            if (t == null) return c.fail("No target in sight");
            Player p = c.p;
            Fx.play(p.getLocation(), "entity.evoker.cast_spell", 1.2f, 0.7f);
            Fx.play(t.getLocation(), "entity.ravager.roar", 0.8f, 1.6f);
            Sched.loop(2, 40, i -> {
                if (!c.alive() || !t.isValid()) return false;
                Location a = p.getLocation().add(0, 1.2, 0), b = Kit.mid(t);
                if (a.getWorld() != b.getWorld() || a.distanceSquared(b) > 22 * 22 || !p.hasLineOfSight(t) && i > 6) return false;
                Fx.helix(a, b.toVector().subtract(a.toVector()), a.distance(b), 0.35, a.distance(b) * 0.7, i * 0.6, (int) (a.distance(b) * 4), q -> Fx.dust(q, 0xB51235, 1.2f));
                Fx.line(a, b, 0.5, q -> Fx.dust(q, 0xFF4A5E, 0.9f));
                Fx.spawn(Particle.CRIMSON_SPORE, b, 2, 0.3, 0.5, 0.3, 0);
                StatusEngine.apply(t, Status.ANTIHEAL, 12, 1, 0.5, p);
                if (i % 8 == 4) {
                    double before = t.getHealth();
                    c.hurt(t, 0.9);
                    double dealt = Math.max(0, before - t.getHealth());
                    Combat.heal(p, Math.max(1.0, dealt * 0.7));
                    Fx.line(b, a, 0.4, q -> Fx.dust(q, 0xFF2A3F, 1.5f));
                    Fx.play(t.getLocation(), "entity.generic.drink", 0.8f, 0.6f);
                    Fx.spawn(Particle.HEART, p.getLocation().add(0, 2, 0), 2, 0.3, 0.2, 0.3, 0);
                }
                return true;
            });
            return true;
        }

        static boolean pact(Ctx c) {
            Player p = c.p;
            UUID id = p.getUniqueId();
            if (p.getHealth() <= 5.0) return c.fail("Too weak to pay the blood price");
            p.setHealth(Math.max(2.0, p.getHealth() - 3.0));
            PACT.add(id);
            Mods.setFor(p, Attribute.ATTACK_DAMAGE, "crimson_pact", 4.0, Operation.ADD_NUMBER, AbilityScope.dur(140));
            Location at = p.getLocation();
            Fx.play(at, "entity.evoker.prepare_summon", 1.4f, 0.6f);
            Fx.play(at, "entity.wither.hurt", 0.8f, 0.5f);
            Fx.burst(at.clone().add(0, 1, 0), 0xB51235, 2.2, 40);
            Sched.loop(2, AbilityScope.dur(140) / 2, i -> {
                if (!c.alive() || !PACT.contains(id)) return false;
                Fx.ring(p.getLocation().add(0, 0.05, 0), 1.3, 18, i * 0.3, q -> Fx.dust(q, 0xB51235, 1.2f));
                Fx.ring(p.getLocation().add(0, 0.05, 0), 0.8, 12, -i * 0.4, q -> Fx.dust(q, 0xFF4A5E, 1.0f));
                Fx.dust(p.getLocation().add(Fx.rnd(-0.4, 0.4), 1.8, Fx.rnd(-0.4, 0.4)), 0xB51235, 1.0f);
                return true;
            }, () -> PACT.remove(id));
            return true;
        }

        static boolean moon(Ctx c) {
            Player p = c.p;
            UUID id = p.getUniqueId();
            double radius = 16;
            int dur = AbilityScope.dur(200);
            MOON.add(id);
            Mods.setFor(p, Attribute.MOVEMENT_SPEED, "crimson_moon", 0.22, Operation.MULTIPLY_SCALAR_1, dur);
            Kit.timer(p, Txt.b("☽  BLOOD MOON", 0xB51235), BossBar.Color.RED, dur, () -> MOON.contains(id));
            Fx.play(p.getLocation(), "entity.wither.spawn", 1.4f, 0.5f);
            Fx.play(p.getLocation(), "entity.ender_dragon.growl", 1.2f, 0.5f);
            Fx.play(p.getLocation(), "ambient.cave", 1.6f, 0.5f);
            Set<UUID> afflicted = new HashSet<>();
            Sched.loop(2, dur / 2, i -> {
                if (!c.alive() || !MOON.contains(id)) return false;
                Location center = p.getLocation();
                Location moonAt = center.clone().add(0, 15, 0);
                double rise = Math.min(1.0, i / 10.0);
                Fx.disc(moonAt, 4.0 * rise, 5, 30, q -> Fx.dust(q, 0xB51235, 2.0f));
                Fx.ring(moonAt, 4.5 * rise, 50, i * 0.05, q -> Fx.dust(q, 0xFF4A5E, 1.5f));
                if (i % 4 == 0) Fx.ring(Fx.ground(center), radius, 80, i * 0.05, q -> Fx.dust(Fx.ground(q), 0xB51235, 1.3f));
                for (int k = 0; k < 14; k++) {
                    double a = Fx.rnd() * Math.PI * 2, r = Math.sqrt(Fx.rnd()) * radius;
                    Location q = center.clone().add(Math.cos(a) * r, 2 + Fx.rnd() * 10, Math.sin(a) * r);
                    Fx.dust(q, 0x8A0F26, 1.2f);
                }
                if (i % 10 == 0) {
                    for (Player o : center.getWorld().getPlayers()) {
                        if (o.getLocation().distanceSquared(center) < 32 * 32) { o.setPlayerTime(13100L, false); MOON_SHIFTED.add(o.getUniqueId()); }
                        else if (MOON_SHIFTED.remove(o.getUniqueId())) o.resetPlayerTime();
                    }
                }
                for (LivingEntity f : c.foes(center, radius)) {
                    afflicted.add(f.getUniqueId());
                    StatusEngine.apply(f, Status.EXPOSED, 12, 1, 0.2, p);
                    if (i % 10 == 5) { StatusEngine.apply(f, Status.BLEED, 100, 1, 0, p); Fx.line(moonAt, Kit.mid(f), 0.8, q -> Fx.dust(q, 0xB51235, 0.9f)); }
                }
                return true;
            }, () -> {
                MOON.remove(id);
                for (UUID u : new ArrayList<>(MOON_SHIFTED)) { Player o = Bukkit.getPlayer(u); if (o != null) o.resetPlayerTime(); }
                MOON_SHIFTED.clear();
                if (!p.isOnline() || p.isDead()) return;
                int bleeding = 0;
                for (UUID u : afflicted) { Entity e = Bukkit.getEntity(u); if (e instanceof LivingEntity le && le.isValid() && StatusEngine.stacks(le, Status.BLEED) > 0) bleeding++; }
                Combat.heal(p, Math.min(10.0, bleeding * 2.0));
                Fx.burst(p.getLocation().add(0, 1, 0), 0xB51235, 3.0, 50);
                Fx.play(p.getLocation(), "entity.wither.death", 0.8f, 1.4f);
            });
            return true;
        }
    }

    // =====================================================================================  TOXIN
    static final class Toxin extends Gem {
        Toxin() {
            super("toxin", "Toxin", 0x8CFF2E, "☢", Role.ARTILLERY, Material.FERMENTED_SPIDER_EYE,
                "Not a poison. A philosophy.",
                new Passive("Toxic Blood", "You are immune to poison. Enemies who hit you in melee absorb a stack of Venom (up to 3), which burns them over time and slows their healing."),
                new Ability("Acid Glob", "●", Material.SLIME_BALL, Kind.ASSAULT, 24,
                    "Lob a glob of acid that splashes for 1.5 hearts, adds Venom and leaves victims Corroded (+18% damage taken) for 5 seconds. Armour takes a little wear.", Toxin::glob),
                new Ability("Miasma Cloud", "☁", Material.SPORE_BLOSSOM, Kind.ZONE, 70,
                    "Release a drifting toxic cloud for 7 seconds that follows your aim. Every enemy inside gains a Venom stack each second and heals poorly.", Toxin::miasma),
                new Ability("Pandemic", "☣", Material.FERMENTED_SPIDER_EYE, Kind.CATACLYSM, 255,
                    "Infect every enemy within 20 blocks. For 10 seconds the plague spreads to anyone standing near the infected, builds Venom constantly and ends in an Outbreak that detonates all remaining Venom.", Toxin::pandemic));
        }

        @Override public void tick(Player p, GemState s) {
            if (p.hasPotionEffect(PotionEffectType.POISON)) p.removePotionEffect(PotionEffectType.POISON);
            Fx.spawn(Particle.ITEM_SLIME, p.getLocation().add(0, 1.2, 0), 1, 0.3, 0.5, 0.3, 0);
        }

        @Override public void onDamaged(Player p, EntityDamageEvent e) {
            if (e instanceof EntityDamageByEntityEvent ee && ee.getDamager() instanceof LivingEntity att && Combat.valid(p, att)
                && StatusEngine.stacks(att, Status.VENOM) < 3) {
                StatusEngine.apply(att, Status.VENOM, 120, 1, 0, p);
                Fx.dust(Kit.mid(att), 0x8CFF2E, 1.4f, 8, 0.3);
            }
        }

        private static void corrode(LivingEntity f) {
            if (!(f instanceof Player vp)) return;
            for (ItemStack it : vp.getInventory().getArmorContents()) {
                if (it == null || it.getType().isAir() || !(it.getItemMeta() instanceof Damageable dm)) continue;
                int max = it.getType().getMaxDurability();
                if (max <= 0 || dm.getDamage() >= max - 2) continue;
                dm.setDamage(Math.min(max - 2, dm.getDamage() + 6));
                it.setItemMeta(dm);
            }
        }

        static boolean glob(Ctx c) {
            Fx.play(c.feet(), "entity.witch.throw", 1.2f, 0.8f);
            Bolt.of(c.p, c.eye().add(c.dir().multiply(0.7)), c.dir().add(new Vector(0, 0.08, 0)), 1.4, 32, 0.6).gravity(0.03)
                .trail(q -> { Fx.dust(q, 0x8CFF2E, 1.6f, 2, 0.08); Fx.spawn(Particle.ITEM_SLIME, q, 1, 0.1, 0.1, 0.1, 0); })
                .onEnd(at -> {
                    Location ground = Fx.ground(at);
                    Fx.burst(at, 0x8CFF2E, 2.6, 44);
                    Fx.spawn(Particle.ITEM_SLIME, at, 40, 1.2, 0.6, 1.2, 0.1);
                    Fx.play(at, "entity.slime.squish", 1.5f, 0.7f);
                    Fx.play(at, "block.lava.extinguish", 1.0f, 1.8f);
                    for (LivingEntity f : c.foes(at, 3.2)) {
                        c.hurt(f, 1.5);
                        StatusEngine.apply(f, Status.VENOM, 120, 1, 0, c.p);
                        StatusEngine.apply(f, Status.EXPOSED, 100, 1, 0.18, c.p);
                        corrode(f);
                    }
                    Sched.loop(4, 12, i -> { Fx.disc(ground.clone().add(0, 0.05, 0), 2.6, 3, 18, q -> Fx.dust(q, 0x8CFF2E, 1.3f)); Fx.spawn(Particle.WHITE_SMOKE, ground, 2, 1.0, 0.1, 1.0, 0.01); return true; });
                })
                .launch();
            return true;
        }

        static boolean miasma(Ctx c) {
            Player p = c.p;
            Location center = Fx.ground(c.aimPoint(20));
            Vector drift = c.flat().multiply(0.035);
            double r = 5.0;
            Fx.play(center, "entity.witch.drink", 1.4f, 0.5f);
            Fx.play(center, "block.fire.extinguish", 1.5f, 0.7f);
            Sched.loop(2, 70, i -> {
                if (!c.alive()) return false;
                center.add(drift.clone().multiply(2));
                for (int k = 0; k < 16; k++) {
                    double a = Fx.rnd() * Math.PI * 2, rr = Math.sqrt(Fx.rnd()) * r;
                    Location q = center.clone().add(Math.cos(a) * rr, 0.2 + Fx.rnd() * 2.8, Math.sin(a) * rr);
                    if (k % 3 == 0) Fx.spawn(Particle.SPORE_BLOSSOM_AIR, q, 1, 0.1, 0.1, 0.1, 0);
                    Fx.dust(q, k % 2 == 0 ? 0x8CFF2E : 0x4B8C1F, 1.8f);
                }
                if (i % 3 == 0) Fx.ring(center.clone().add(0, 0.1, 0), r, 40, i * 0.1, q -> Fx.dust(Fx.ground(q), 0x6BD11F, 1.2f));
                if (i % 10 == 4) {
                    for (LivingEntity f : c.foes(center.clone().add(0, 1, 0), r)) {
                        StatusEngine.apply(f, Status.VENOM, 120, 1, 0, p);
                        StatusEngine.apply(f, Status.ANTIHEAL, 30, 1, 0.4, p);
                        Fx.spawn(Particle.ITEM_SLIME, Kit.mid(f), 6, 0.3, 0.5, 0.3, 0.05);
                    }
                    Fx.play(center, "block.sculk.spread", 0.8f, 0.6f);
                }
                return true;
            });
            return true;
        }

        static boolean pandemic(Ctx c) {
            Player p = c.p;
            Map<UUID, Boolean> infected = new HashMap<>();
            Fx.play(p.getLocation(), "entity.wither.spawn", 1.4f, 1.6f);
            Fx.play(p.getLocation(), "entity.zombie_villager.converted", 1.6f, 0.6f);
            Fx.shock(p.getLocation(), 20, 10, 0x8CFF2E, Material.SLIME_BLOCK);
            for (LivingEntity f : c.foes(p.getLocation(), 20)) infect(c, infected, f, p.getLocation().add(0, 1, 0));
            Kit.timer(p, Txt.b("☣  PANDEMIC", 0x8CFF2E), BossBar.Color.GREEN, 200, c::alive);
            Sched.loop(5, 40, i -> {
                if (!c.alive()) return false;
                for (UUID id : new ArrayList<>(infected.keySet())) {
                    Entity ent = Bukkit.getEntity(id);
                    if (!(ent instanceof LivingEntity f) || !f.isValid()) { infected.remove(id); continue; }
                    Location head = f.getLocation().add(0, f.getHeight() + 0.5, 0);
                    Fx.ring(head, 0.35, 6, i * 0.7, q -> Fx.dust(q, 0x8CFF2E, 1.1f));
                    Fx.spawn(Particle.ITEM_SLIME, Kit.mid(f), 2, 0.3, 0.5, 0.3, 0);
                    if (i % 4 == 0) {
                        StatusEngine.apply(f, Status.VENOM, 120, 1, 0, p);
                        for (LivingEntity near : c.foes(Kit.mid(f), 5.0)) if (!infected.containsKey(near.getUniqueId())) infect(c, infected, near, Kit.mid(f));
                    }
                }
                return true;
            }, () -> {
                int n = 0;
                for (UUID id : infected.keySet()) {
                    Entity ent = Bukkit.getEntity(id);
                    if (!(ent instanceof LivingEntity f) || !f.isValid()) continue;
                    int st = StatusEngine.stacks(f, Status.VENOM);
                    Location m = Kit.mid(f);
                    c.hurt(f, 1.0 + st * 0.8);
                    StatusEngine.clear(f, Status.VENOM);
                    Fx.burst(m, 0x8CFF2E, 2.0, 36);
                    Fx.spawn(Particle.ITEM_SLIME, m, 40, 0.6, 0.8, 0.6, 0.15);
                    Fx.play(f.getLocation(), "entity.slime.death", 1.2f, 0.6f);
                    n++;
                }
                if (n > 0) Fx.play(p.getLocation(), "entity.zombie_villager.cure", 1.4f, 0.7f);
            });
            return true;
        }

        private static void infect(Ctx c, Map<UUID, Boolean> infected, LivingEntity f, Location from) {
            infected.put(f.getUniqueId(), true);
            StatusEngine.apply(f, Status.VENOM, 120, 2, 0, c.p);
            Fx.zap(from, Kit.mid(f), 6, 0.5, q -> Fx.dust(q, 0x8CFF2E, 1.2f));
            Fx.burst(Kit.mid(f), 0x8CFF2E, 1.2, 18);
            Fx.play(f.getLocation(), "entity.zombie_villager.converted", 0.7f, 1.6f);
        }
    }

    // =====================================================================================  ECHO
    static final class Echo extends Gem {
        Echo() {
            super("echo", "Echo", 0x4FA9C9, "♫", Role.ARTILLERY, Material.ECHO_SHARD,
                "Say it once. The world will say it again, louder.",
                new Passive("Reverb", "Every melee hit echoes 1.2 seconds later for a second strike worth 40% of the damage."),
                new Ability("Sonic Lance", "➳", Material.AMETHYST_SHARD, Kind.ASSAULT, 20,
                    "Fire a piercing sonic beam up to 26 blocks that ignores walls of enemies, dealing 2.5 hearts to each and rattling them with a brief stun.", Echo::lance),
                new Ability("Dissonance", "♬", Material.NOTE_BLOCK, Kind.CONTROL, 65,
                    "Lob a sound bomb. After a short hum it releases three rolling shockwaves that silence every enemy they pass through for 4 seconds, stacking. Jump to dodge a ring.", Echo::dissonance),
                new Ability("Resonance Cascade", "♪", Material.SCULK_SHRIEKER, Kind.CATACLYSM, 255,
                    "Release six shockwave rings in a row across 20 blocks. Each deals 0.5 hearts, and every third ring an enemy takes shatters them for 2.5 hearts and a stun. Rings can be jumped over.", Echo::cascade));
        }

        @Override public void onHit(Player p, LivingEntity victim, EntityDamageByEntityEvent e) {
            double dmg = e.getFinalDamage();
            if (dmg < 1.0) return;
            Fx.ring(Kit.mid(victim), 0.4, 8, q -> Fx.dust(q, 0x4FA9C9, 0.9f));
            Sched.later(24, () -> {
                if (!victim.isValid() || !p.isOnline()) return;
                Combat.hurt(p, victim, Math.max(0.2, dmg * 0.4 / 2.0));
                Location m = Kit.mid(victim);
                Sched.loop(1, 4, i -> { Fx.ring(m, new Vector(0, 1, 0), 0.6 + i * 0.35, 14, 0, q -> Fx.dust(q, 0x9EDCF0, 1.2f)); return true; });
                Fx.spawn(Particle.SONIC_BOOM, m, 1, 0, 0, 0, 0);
                Fx.play(m, "block.amethyst_block.chime", 1.0f, 0.6f);
                Fx.play(m, "block.sculk_sensor.clicking", 1.0f, 0.7f);
            });
        }

        static boolean lance(Ctx c) {
            Player p = c.p;
            Location o = c.eye().subtract(0, 0.25, 0);
            Vector d = c.dir();
            RayTraceResult br = p.getWorld().rayTraceBlocks(o, d, 26, FluidCollisionMode.NEVER, true);
            double len = br == null ? 26 : br.getHitPosition().distance(o.toVector());
            Fx.play(o, "entity.warden.sonic_boom", 1.4f, 1.3f);
            Fx.spawn(Particle.SONIC_BOOM, o.clone().add(d.clone().multiply(1.5)), 1, 0, 0, 0, 0);
            Sched.loop(1, (int) (len / 2.4) + 1, i -> {
                double s = 1.0 + i * 2.4;
                Location at = o.clone().add(d.clone().multiply(s));
                Fx.ring(at, d, 0.5 + Math.min(1.0, s * 0.04), 12, i * 0.5, q -> Fx.dust(q, 0x9EDCF0, 1.3f));
                Fx.ring(at, d, 0.3, 8, -i * 0.5, q -> Fx.dust(q, 0xFFFFFF, 1.0f));
                return s < len;
            });
            Fx.line(o, o.clone().add(d.clone().multiply(len)), 0.6, q -> Fx.dust(q, 0x4FA9C9, 1.1f));
            for (LivingEntity f : Combat.foesLine(p, o, d, len, 0.9)) {
                c.hurt(f, 2.5);
                c.apply(f, Status.STUN, 8);
                Fx.spawn(Particle.SONIC_BOOM, Kit.mid(f), 1, 0, 0, 0, 0);
                Fx.play(f.getLocation(), "entity.warden.sonic_boom", 0.8f, 1.6f);
            }
            return true;
        }

        static boolean dissonance(Ctx c) {
            Player p = c.p;
            Fx.play(c.feet(), "block.note_block.chime", 1.2f, 0.7f);
            Bolt.of(p, c.eye().add(c.dir().multiply(0.7)), c.dir().add(new Vector(0, 0.1, 0)), 1.3, 30, 0.6).gravity(0.04)
                .trail(q -> { Fx.spawn(Particle.NOTE, q, 1, 0.1, 0.1, 0.1, 1.0); Fx.dust(q, 0x4FA9C9, 1.2f); })
                .onEnd(at -> {
                    Location g = Fx.ground(at).add(0, 0.6, 0);
                    Sched.loop(2, 14, i -> {
                        Fx.ring(g, 0.8 + Math.sin(i * 0.8) * 0.3, 14, i * 0.5, q -> Fx.dust(q, 0x9EDCF0, 1.2f));
                        Fx.spawn(Particle.NOTE, g.clone().add(0, 0.5 + Math.sin(i * 0.5) * 0.3, 0), 1, 0.3, 0.2, 0.3, 1.0);
                        if (i % 3 == 0) Fx.play(g, "block.note_block.bell", 1.2f, 0.6f + i * 0.04f);
                        return true;
                    }, () -> {
                        for (int k = 0; k < 3; k++) {
                            final int kk = k;
                            Sched.later(k * 10L, () -> {
                                Fx.spawn(Particle.SONIC_BOOM, g, 1, 0, 0, 0, 0);
                                Fx.play(g, "entity.warden.sonic_boom", 1.2f, 1.0f + kk * 0.25f);
                                wave(c, g, 9, 8, 0x4FA9C9, f -> {
                                    c.hurt(f, 0.8);
                                    StatusEngine.apply(f, Status.SILENCE, 80, p);
                                    Combat.shove(f, new Vector(0, 0.5, 0));
                                    Fx.spawn(Particle.NOTE, Kit.mid(f).add(0, 1, 0), 4, 0.3, 0.3, 0.3, 1.0);
                                });
                            });
                        }
                    });
                })
                .launch();
            return true;
        }

        static boolean cascade(Ctx c) {
            Player p = c.p;
            Location center = p.getLocation().clone();
            Map<UUID, Integer> counts = new HashMap<>();
            Fx.play(center, "entity.warden.sonic_charge", 1.6f, 0.6f);
            Kit.timer(p, Txt.b("♪  RESONANCE CASCADE", 0x4FA9C9), BossBar.Color.BLUE, 76, c::alive);
            for (int k = 0; k < 6; k++) {
                final int kk = k;
                Sched.later(k * 12L + 4, () -> {
                    if (!c.alive()) return;
                    Fx.spawn(Particle.SONIC_BOOM, center.clone().add(0, 1, 0), 1, 0, 0, 0, 0);
                    Fx.play(center, "entity.warden.sonic_boom", 1.5f, 0.7f + kk * 0.12f);
                    Fx.play(center, "block.note_block.bell", 1.6f, 0.5f + kk * 0.2f);
                    wave(c, center, 20, 12, Fx.lerp(0x4FA9C9, 0xFFFFFF, kk / 5.0), f -> {
                        int n = counts.merge(f.getUniqueId(), 1, Integer::sum);
                        c.hurt(f, 0.5);
                        Fx.spawn(Particle.NOTE, Kit.mid(f).add(0, 1, 0), 3, 0.3, 0.3, 0.3, 1.0);
                        if (n % 3 == 0) {
                            c.hurt(f, 2.5);
                            c.apply(f, Status.STUN, 26);
                            Fx.burst(Kit.mid(f), 0x9EDCF0, 2.4, 40);
                            Fx.spawn(Particle.SONIC_BOOM, Kit.mid(f), 1, 0, 0, 0, 0);
                            Fx.play(f.getLocation(), "block.amethyst_block.break", 1.6f, 0.5f);
                            Fx.play(f.getLocation(), "block.glass.break", 1.2f, 1.6f);
                        }
                    });
                });
            }
            return true;
        }
    }
}
