package com.elementalgems.gems;

import com.elementalgems.ElementalGemsPlugin;
import com.elementalgems.core.*;
import com.elementalgems.fx.*;
import com.elementalgems.ui.Txt;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier.Operation;
import org.bukkit.entity.*;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.*;

/** Shadow, soul and illusion: Wraith, Eclipse, Phantom, Haze. */
public final class UmbralGems {
    private UmbralGems() { }

    public static List<Gem> all() { return List.of(new Wraith(), new Eclipse(), new Phantom(), new Haze()); }

    private static final Map<UUID, UUID> DECOYS = new HashMap<>();
    private static final Set<UUID> TIME_SHIFTED = new HashSet<>();

    /** Called by the damage listener. Returns true if the entity was a decoy (the hit is consumed). */
    public static boolean popDecoy(Entity decoy, Entity attacker) {
        UUID owner = DECOYS.remove(decoy.getUniqueId());
        if (owner == null) return false;
        Location at = decoy.getLocation().add(0, 1, 0);
        Disp.untrack(decoy);
        smokePuff(at, 1.6);
        Fx.play(at, "entity.enderman.teleport", 1f, 1.5f);
        if (attacker instanceof Player ap) ap.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 30, 0, false, false, false));
        return true;
    }

    public static boolean isDecoy(Entity e) { return DECOYS.containsKey(e.getUniqueId()); }

    /** Shutdown / reload safety net. */
    public static void cleanupAll() {
        for (UUID id : new ArrayList<>(TIME_SHIFTED)) { Player p = Bukkit.getPlayer(id); if (p != null) p.resetPlayerTime(); }
        TIME_SHIFTED.clear();
        for (UUID id : new ArrayList<>(DECOYS.keySet())) { Entity e = Bukkit.getEntity(id); if (e != null) e.remove(); }
        DECOYS.clear();
    }

    private static void smokePuff(Location at, double r) {
        Fx.spawn(Particle.CAMPFIRE_COSY_SMOKE, at, 14, r * 0.4, r * 0.4, r * 0.4, 0.02);
        Fx.spawn(Particle.POOF, at, 10, r * 0.4, r * 0.4, r * 0.4, 0.05);
        Fx.dust(at, 0x8F92B0, 1.8f, 16, r * 0.5);
    }

    private static boolean standable(Location feet) {
        World w = feet.getWorld();
        if (w == null || !w.isChunkLoaded(feet.getBlockX() >> 4, feet.getBlockZ() >> 4)) return false;
        return feet.getBlock().isPassable() && feet.clone().add(0, 1, 0).getBlock().isPassable();
    }

    private static Mannequin decoy(Player owner, Location at, int life) {
        Mannequin m = at.getWorld().spawn(at, Mannequin.class, e -> {
            e.setProfile(ResolvableProfile.resolvableProfile(owner.getPlayerProfile()));
            e.setDescription(null);
            e.setImmovable(true);
            e.setInvulnerable(false);
            e.setPersistent(false);
            e.customName(Component.text(owner.getName()));
            e.setCustomNameVisible(true);
            e.addScoreboardTag(Disp.TAG);
            e.getEquipment().setArmorContents(owner.getInventory().getArmorContents());
            e.getEquipment().setItemInMainHand(owner.getInventory().getItemInMainHand());
        });
        Disp.track(m);
        DECOYS.put(m.getUniqueId(), owner.getUniqueId());
        Sched.later(life, () -> { if (DECOYS.remove(m.getUniqueId()) != null && m.isValid()) { smokePuff(m.getLocation().add(0, 1, 0), 1.2); Disp.untrack(m); } });
        return m;
    }

    // =====================================================================================  WRAITH
    static final class Wraith extends Gem {
        private static final Map<UUID, Integer> WISPS = new HashMap<>();

        Wraith() {
            super("wraith", "Wraith", 0x6FE3C1, "☠", Role.SKIRMISHER, Material.SOUL_LANTERN,
                "The dead are not gone. They are simply on your side.",
                new Passive("Soul Collector", "When anything dies within 16 blocks, its soul streaks to you, healing 1.5 hearts and shaving 6% off your remaining cooldowns."),
                new Ability("Spirit Wisps", "✧", Material.SOUL_TORCH, Kind.DEFENSE, 34,
                    "Three guardian wisps orbit you for 8 seconds. Each one swallows a hit (up to 3 hearts) then streaks back at the attacker for 1.2 hearts.", Wraith::wisps),
                new Ability("Soul Rip", "☉", Material.SOUL_SAND, Kind.CONTROL, 70,
                    "Tear the soul out of an enemy. They are stunned for 1.2 seconds as it drifts free, then it rushes into you: 2.5 hearts of damage to them, 3 hearts of healing for you.", Wraith::rip),
                new Ability("Phantom Legion", "☠", Material.ECHO_SHARD, Kind.SUMMON, 250,
                    "Call four vengeful spirits that phase through walls and hunt the nearest enemies for 10 seconds, each strike dealing 1.5 hearts.", Wraith::legion));
        }

        @Override public void onDeathNearby(Player p, LivingEntity dead) {
            Location from = Kit.mid(dead);
            Location[] pos = {from.clone()};
            Fx.play(from, "particle.soul_escape", 1f, 1.2f);
            Sched.loop(1, 14, i -> {
                if (!p.isOnline()) return false;
                Location to = p.getLocation().add(0, 1.1, 0);
                double t = (i + 1) / 14.0;
                pos[0] = from.clone().add(to.toVector().subtract(from.toVector()).multiply(t)).add(Math.sin(t * Math.PI * 3) * 0.4, Math.sin(t * Math.PI) * 1.6, Math.cos(t * Math.PI * 3) * 0.4);
                Fx.spawn(Particle.SOUL, pos[0], 3, 0.05, 0.05, 0.05, 0.01);
                Fx.dust(pos[0], 0x6FE3C1, 1.4f, 2, 0.05);
                return true;
            }, () -> {
                if (!p.isOnline() || p.isDead()) return;
                Combat.heal(p, 3.0);
                GemState st = ElementalGemsPlugin.get().active(p);
                if (st != null) for (int s = 1; s <= 3; s++) Cooldowns.shave(p.getUniqueId(), st.token(), s, 0.06);
                Fx.burst(p.getLocation().add(0, 1.2, 0), 0x6FE3C1, 1.0, 16);
                Fx.play(p.getLocation(), "block.amethyst_block.chime", 0.8f, 1.8f);
            });
        }

        @Override public void onDamaged(Player p, EntityDamageEvent e) {
            int n = WISPS.getOrDefault(p.getUniqueId(), 0);
            if (n <= 0) return;
            WISPS.put(p.getUniqueId(), n - 1);
            e.setDamage(Math.max(0.0, e.getDamage() - 6.0));
            if (e.getDamage() <= 0.0) e.setCancelled(true);
            Location at = p.getLocation().add(0, 1.2, 0);
            Fx.burst(at, 0x6FE3C1, 1.3, 22);
            Fx.play(at, "entity.vex.charge", 1f, 1.4f);
            Entity src = e instanceof EntityDamageByEntityEvent ee ? ee.getDamager() : null;
            if (src instanceof Projectile pr && pr.getShooter() instanceof Entity sh) src = sh;
            if (src instanceof LivingEntity foe && Combat.valid(p, foe)) {
                final LivingEntity target = foe;
                Sched.loop(1, 8, i -> {
                    if (!target.isValid()) return false;
                    Location b = at.clone().add(Kit.mid(target).toVector().subtract(at.toVector()).multiply((i + 1) / 8.0));
                    Fx.spawn(Particle.SOUL, b, 3, 0.05, 0.05, 0.05, 0.01);
                    Fx.dust(b, 0x6FE3C1, 1.5f, 2, 0.05);
                    return true;
                }, () -> { if (target.isValid()) { Combat.hurt(p, target, 1.2); Fx.burst(Kit.mid(target), 0x6FE3C1, 1.0, 16); Fx.play(target.getLocation(), "entity.vex.hurt", 1f, 1.2f); } });
            }
        }

        @Override public void onUnequip(Player p) { WISPS.remove(p.getUniqueId()); Summons.killOwned(p.getUniqueId()); }

        static boolean wisps(Ctx c) {
            Player p = c.p;
            UUID id = p.getUniqueId();
            WISPS.put(id, 3);
            Fx.play(p.getLocation(), "entity.vex.ambient", 1.4f, 1.3f);
            Fx.play(p.getLocation(), "particle.soul_escape", 1.4f, 0.8f);
            Sched.loop(1, 160, i -> {
                if (!c.alive()) return false;
                int n = WISPS.getOrDefault(id, 0);
                if (n <= 0) return false;
                for (int k = 0; k < n; k++) {
                    double a = i * 0.14 + k * Math.PI * 2 / n;
                    Location w = p.getLocation().add(Math.cos(a) * 1.3, 1.1 + Math.sin(i * 0.1 + k) * 0.25, Math.sin(a) * 1.3);
                    Fx.sphere(w, 0.18, 6, q -> Fx.dust(q, 0xCFFFF3, 1.0f));
                    Fx.spawn(Particle.SOUL_FIRE_FLAME, w, 1, 0.03, 0.03, 0.03, 0.0);
                    Fx.spawn(Particle.SOUL, w.clone().subtract(Math.cos(a + 0.4) * 0.3, 0, Math.sin(a + 0.4) * 0.3), 1, 0.02, 0.02, 0.02, 0);
                }
                return true;
            }, () -> WISPS.remove(id));
            return true;
        }

        static boolean rip(Ctx c) {
            LivingEntity t = c.aim(20);
            if (t == null) return c.fail("No target in sight");
            Player p = c.p;
            c.apply(t, Status.STUN, 26);
            Fx.play(t.getLocation(), "entity.vex.charge", 1.4f, 0.6f);
            Fx.play(t.getLocation(), "particle.soul_escape", 1.6f, 0.6f);
            Location[] orb = {Kit.mid(t)};
            Sched.loop(1, 26, i -> {
                if (!t.isValid() || !c.alive()) return false;
                Location from = Kit.mid(t).add(0, 0.6, 0), to = p.getLocation().add(0, 1.1, 0);
                double u = Math.max(0.0, (i - 6) / 20.0);
                Vector lerp = from.toVector().add(to.toVector().subtract(from.toVector()).multiply(u));
                double arc = Math.sin(u * Math.PI) * 1.8, sway = Math.sin(i * 0.9) * 0.3 * (1 - u);
                orb[0] = new Location(t.getWorld(), lerp.getX() + sway, lerp.getY() + arc + (i < 6 ? i * 0.15 : 0), lerp.getZ() - sway);
                Fx.sphere(orb[0], 0.38, 12, q -> Fx.dust(q, 0xCFFFF3, 1.2f));
                Fx.sphere(orb[0], 0.6, 8, q -> Fx.dust(q, 0x6FE3C1, 1.0f));
                Fx.spawn(Particle.SOUL, orb[0], 3, 0.1, 0.1, 0.1, 0.02);
                Fx.spawn(Particle.SCULK_SOUL, Kit.mid(t), 1, 0.3, 0.5, 0.3, 0.02);
                return true;
            }, () -> {
                if (!p.isOnline() || p.isDead()) return;
                if (t.isValid()) { c.hurt(t, 2.5); Fx.burst(Kit.mid(t), 0x6FE3C1, 1.6, 28); }
                Combat.heal(p, 6.0);
                Fx.burst(p.getLocation().add(0, 1.2, 0), 0x6FE3C1, 1.8, 30);
                Fx.spawn(Particle.HEART, p.getLocation().add(0, 2.1, 0), 4, 0.3, 0.2, 0.3, 0);
                Fx.play(p.getLocation(), "entity.vex.death", 1f, 1.4f);
                Fx.play(p.getLocation(), "block.amethyst_block.chime", 1f, 1.5f);
            });
            return true;
        }

        static boolean legion(Ctx c) {
            Player p = c.p;
            Location at = p.getLocation();
            Fx.play(at, "entity.evoker.prepare_summon", 1.5f, 0.7f);
            Fx.play(at, "entity.vex.ambient", 1.6f, 0.6f);
            Fx.shock(at, 6, 8, 0x6FE3C1, Material.SOUL_SAND);
            for (int k = 0; k < 4; k++) {
                double a = k * Math.PI / 2;
                Location sp = at.clone().add(Math.cos(a) * 2.5, 1.2, Math.sin(a) * 2.5);
                Fx.ring(Fx.ground(sp), 0.9, 12, q -> Fx.dust(q, 0x6FE3C1, 1.3f));
                Fx.column(Fx.ground(sp), 2.4, 0.3, q -> { Fx.spawn(Particle.SOUL, q, 1, 0.1, 0.0, 0.1, 0.01); Fx.dust(q, 0xCFFFF3, 1.0f); });
                Vex v = Summons.spawn(p, sp, Vex.class, 200, 1.5, m -> {
                    m.setLimitedLifetime(true);
                    m.setLimitedLifetimeTicks(200);
                    m.setBound(at);
                    m.getEquipment().setItemInMainHand(new ItemStack(Material.IRON_SWORD));
                    m.getEquipment().setItemInMainHandDropChance(0f);
                    m.setCustomNameVisible(false);
                    m.setSilent(false);
                    if (m.getAttribute(Attribute.MAX_HEALTH) != null) m.getAttribute(Attribute.MAX_HEALTH).setBaseValue(8.0);
                    m.setHealth(8.0);
                });
                Fx.spawn(Particle.SOUL, v.getLocation(), 20, 0.3, 0.5, 0.3, 0.05);
            }
            return true;
        }
    }

    // =====================================================================================  ECLIPSE
    static final class Eclipse extends Gem {
        private final Map<UUID, Long> ambushCd = new HashMap<>();
        private static final Set<UUID> VEILED = new HashSet<>();

        Eclipse() {
            super("eclipse", "Eclipse", 0xE8A317, "◐", Role.SKIRMISHER, Material.BLACK_DYE,
                "For one terrible minute, the sun simply stops.",
                new Passive("Nightstalker", "In darkness (low light) you move 18% faster, and your first melee hit every 6 seconds is an ambush that deals 1 bonus heart."),
                new Ability("Umbral Veil", "◐", Material.BLACK_CANDLE, Kind.DEFENSE, 34,
                    "Dissolve into shadow for 3.5 seconds: invisible to everyone except your trusted allies, and 30% faster. Your next strike breaks the veil and deals 2 bonus hearts.", Eclipse::veil),
                new Ability("Shadow Step", "➤", Material.NETHERITE_SCRAP, Kind.MOBILITY, 60,
                    "Melt into the shadow of an enemy within 18 blocks and reappear behind them with a strike for 2.5 hearts (3.5 if they are not facing you).", Eclipse::step),
                new Ability("Black Sun", "●", Material.COAL_BLOCK, Kind.CATACLYSM, 255,
                    "Extinguish the sky. For 8 seconds a black sun hangs over your target area: everyone nearby sees night, enemies within 25 blocks are Silenced and take 15% more damage, and shadow lashes strike them every second.", Eclipse::blackSun));
        }

        @Override public void tick(Player p, GemState s) {
            if (p.getLocation().getBlock().getLightLevel() <= 6) {
                Mods.setFor(p, Attribute.MOVEMENT_SPEED, "eclipse_night", 0.18, Operation.MULTIPLY_SCALAR_1, 22);
                Fx.spawn(Particle.SQUID_INK, p.getLocation().add(0, 0.2, 0), 1, 0.3, 0.05, 0.3, 0.0);
            }
        }

        @Override public void onHit(Player p, LivingEntity victim, EntityDamageByEntityEvent e) {
            UUID id = p.getUniqueId();
            if (VEILED.remove(id)) {
                Conceal.reveal(p);
                Combat.hurt(p, victim, 2.0);
                Fx.burst(Kit.mid(victim), 0x1A1A24, 2.0, 30);
                Fx.play(victim.getLocation(), "entity.player.attack.crit", 1.2f, 0.6f);
                return;
            }
            if (p.getLocation().getBlock().getLightLevel() <= 6 && ambushCd.getOrDefault(id, 0L) < System.currentTimeMillis()) {
                ambushCd.put(id, System.currentTimeMillis() + 6000L);
                Combat.hurt(p, victim, 1.0);
                Fx.burst(Kit.mid(victim), 0x1A1A24, 1.4, 20);
                Fx.play(victim.getLocation(), "entity.player.attack.knockback", 1f, 0.6f);
            }
        }

        @Override public void onUnequip(Player p) {
            VEILED.remove(p.getUniqueId());
            Conceal.reveal(p);
            Mods.clear(p, Attribute.MOVEMENT_SPEED, "eclipse_night");
            Mods.clear(p, Attribute.MOVEMENT_SPEED, "eclipse_veil");
        }

        static boolean veil(Ctx c) {
            Player p = c.p;
            UUID id = p.getUniqueId();
            VEILED.add(id);
            Conceal.hide(p, AbilityScope.dur(70), true);
            Mods.setFor(p, Attribute.MOVEMENT_SPEED, "eclipse_veil", 0.3, Operation.MULTIPLY_SCALAR_1, AbilityScope.dur(70));
            Location at = p.getLocation().add(0, 1, 0);
            Fx.burst(at, 0x1A1A24, 2.0, 40);
            Fx.spawn(Particle.SQUID_INK, at, 40, 0.5, 0.8, 0.5, 0.05);
            Fx.play(at, "entity.enderman.teleport", 1f, 0.6f);
            Fx.play(at, "block.sculk_sensor.clicking_stop", 1.4f, 0.6f);
            Sched.loop(2, AbilityScope.dur(70) / 2, i -> {
                if (!c.alive() || !VEILED.contains(id)) return false;
                Fx.spawn(Particle.SQUID_INK, p.getLocation().add(0, 0.3, 0), 1, 0.25, 0.05, 0.25, 0);
                return true;
            }, () -> {
                if (VEILED.remove(id)) { Conceal.reveal(p); Fx.burst(p.getLocation().add(0, 1, 0), 0x1A1A24, 1.4, 20); }
            });
            return true;
        }

        static boolean step(Ctx c) {
            LivingEntity t = c.aim(18);
            if (t == null) return c.fail("No target in sight");
            Player p = c.p;
            Location tl = t.getLocation();
            Vector facing = tl.getDirection().setY(0);
            facing = facing.lengthSquared() < 1e-4 ? new Vector(1, 0, 0) : facing.normalize();
            Location dest = tl.clone().subtract(facing.clone().multiply(1.4));
            if (!standable(dest)) dest = tl.clone().add(facing.clone().multiply(1.4));
            if (!standable(dest)) return c.fail("No room to strike");
            Location from = p.getLocation();
            Fx.line(from.clone().add(0, 1, 0), dest.clone().add(0, 1, 0), 0.3, q -> { Fx.dust(q, 0x1A1A24, 1.7f); if (Fx.rnd() < 0.3) Fx.spawn(Particle.SOUL_FIRE_FLAME, q, 1, 0.05, 0.05, 0.05, 0); });
            Fx.burst(from.clone().add(0, 1, 0), 0x1A1A24, 1.6, 30);
            dest.setDirection(Kit.mid(t).toVector().subtract(dest.clone().add(0, 1.5, 0).toVector()));
            p.teleport(dest);
            p.setFallDistance(0f);
            boolean behind = Kit.horizontal(from.toVector().subtract(tl.toVector())).dot(facing) < 0.2;
            c.hurt(t, behind ? 3.5 : 2.5);
            Location m = Kit.mid(t);
            Fx.arc(m, Kit.horizontal(m.toVector().subtract(dest.toVector())), 1.4, -60, 60, 16, q -> Fx.dust(q, 0xE8A317, 1.4f));
            Fx.spawn(Particle.SWEEP_ATTACK, m, 2, 0.3, 0.3, 0.3, 0);
            Fx.play(m, "entity.player.attack.crit", 1.2f, 0.7f);
            Fx.play(dest, "entity.enderman.teleport", 1f, 0.7f);
            return true;
        }

        static boolean blackSun(Ctx c) {
            Player p = c.p;
            Location target = c.aimPoint(24);
            Location sun = target.clone().add(0, 9, 0);
            double reach = 25;
            int dur = AbilityScope.dur(160);
            Fx.play(sun, "entity.wither.spawn", 1.6f, 0.5f);
            Fx.play(sun, "block.end_portal.spawn", 1.4f, 0.4f);
            Fx.play(sun, "entity.ender_dragon.growl", 1.2f, 0.5f);
            Kit.timer(p, Txt.b("●  BLACK SUN", 0xE8A317), BossBar.Color.PURPLE, dur, c::alive);
            Sched.loop(2, dur / 2, i -> {
                if (!c.alive()) return false;
                double grow = Math.min(1.0, i / 8.0);
                Fx.sphere(sun, 2.4 * grow, 60, q -> Fx.dust(q, 0x050505, 2.4f));
                for (int ring = 0; ring < 2; ring++) {
                    final int col = ring == 0 ? 0xFFE9A8 : 0xE8A317;
                    Fx.ring(sun, new Vector(0, 0, 1).add(new Vector(0.3 * ring, 0, 0)).normalize(), (3.0 + ring * 0.55) * grow, 56, i * 0.15 * (ring == 0 ? 1 : -1), q -> Fx.dust(q, col, 1.5f));
                }
                for (int k = 0; k < 14; k++) {
                    double a = i * 0.08 + k * Math.PI * 2 / 14;
                    Vector d = new Vector(Math.cos(a), Math.sin(a), 0);
                    Fx.line(sun.clone().add(d.clone().multiply(3.3 * grow)), sun.clone().add(d.clone().multiply((3.9 + (k % 3) * 0.7 + Math.sin(i * 0.4 + k) * 0.4) * grow)), 0.35, q -> Fx.dust(q, 0xFFF3C4, 1.2f));
                }
                Fx.spawn(Particle.END_ROD, sun, 3, 3.0, 3.0, 0.3, 0.03);
                if (i % 12 == 0) Fx.play(sun, "block.beacon.ambient", 1.6f, 0.4f);
                if (i % 5 == 0) {
                    for (Player o : sun.getWorld().getPlayers()) {
                        if (o.getLocation().distanceSquared(sun) < 40 * 40) { o.setPlayerTime(18000L, false); TIME_SHIFTED.add(o.getUniqueId()); }
                        else if (TIME_SHIFTED.remove(o.getUniqueId())) o.resetPlayerTime();
                    }
                }
                if (p.getLocation().distanceSquared(sun) < reach * reach) Mods.setFor(p, Attribute.MOVEMENT_SPEED, "eclipse_sun", 0.25, Operation.MULTIPLY_SCALAR_1, 8);
                for (LivingEntity f : c.foes(sun, reach)) {
                    StatusEngine.apply(f, Status.SILENCE, 12, p);
                    StatusEngine.apply(f, Status.EXPOSED, 12, 1, 0.15, p);
                    if (i % 10 == 5) {
                        c.hurt(f, 1.0);
                        Fx.zap(sun, Kit.mid(f), 7, 0.6, q -> Fx.dust(q, 0x120818, 1.4f));
                        Fx.spawn(Particle.SQUID_INK, Kit.mid(f), 10, 0.3, 0.5, 0.3, 0.05);
                        Fx.play(f.getLocation(), "entity.wither.hurt", 0.6f, 0.5f);
                    }
                }
                return true;
            }, () -> {
                for (UUID id : new ArrayList<>(TIME_SHIFTED)) { Player o = Bukkit.getPlayer(id); if (o != null) o.resetPlayerTime(); }
                TIME_SHIFTED.clear();
                Fx.burst(sun, 0xFFE9A8, 5.0, 80);
                Fx.play(sun, "block.beacon.deactivate", 1.8f, 0.6f);
            });
            return true;
        }
    }

    // =====================================================================================  PHANTOM
    static final class Phantom extends Gem {
        private final Map<UUID, Long> broke = new HashMap<>();

        Phantom() {
            super("phantom", "Phantom", 0xC03A7D, "☾", Role.CONTROLLER, Material.PHANTOM_MEMBRANE,
                "Fear is only the first move. The second is whatever you were too afraid to do.",
                new Passive("Focus Break", "Your melee hits rattle a victim's concentration, adding 1 second to every gem cooldown they currently have running (at most once per 3 seconds per victim)."),
                new Ability("Wail of Terror", "☠", Material.SKELETON_SKULL, Kind.CONTROL, 36,
                    "Unleash a bone-chilling wail in a 40 degree cone. Enemies are hurt for 1 heart and gripped by Terror, forced to run away from you for 1.8 seconds.", Phantom::wail),
                new Ability("Mind Warp", "❂", Material.ENDER_EYE, Kind.CONTROL, 70,
                    "Pierce an enemy's mind for 1.5 hearts. Their vision lurches violently for 3 seconds as the world spins around them.", Phantom::warp),
                new Ability("Night Terror", "☾", Material.PHANTOM_MEMBRANE, Kind.CATACLYSM, 260,
                    "A colossal spectral Phantom circles the target area, its screeches stirring Terror and Vertigo in every enemy beneath it, then it dives for 4 hearts and a stunning impact.", Phantom::terror));
        }

        @Override public void onHit(Player p, LivingEntity victim, EntityDamageByEntityEvent e) {
            if (!(victim instanceof Player vp)) return;
            long now = System.currentTimeMillis();
            if (broke.getOrDefault(vp.getUniqueId(), 0L) > now) return;
            broke.put(vp.getUniqueId(), now + 3000L);
            GemState st = ElementalGemsPlugin.get().active(vp);
            if (st == null) return;
            Cooldowns.extend(vp.getUniqueId(), st.token(), 1000L);
            Fx.spawn(Particle.ELECTRIC_SPARK, Kit.mid(vp).add(0, 0.7, 0), 8, 0.2, 0.2, 0.2, 0.1);
            Fx.dust(Kit.mid(vp).add(0, 0.7, 0), 0xC03A7D, 1.2f, 6, 0.25);
        }

        static boolean wail(Ctx c) {
            Player p = c.p;
            Location o = c.eye().subtract(0, 0.3, 0);
            Vector d = c.dir();
            Fx.play(o, "entity.phantom.death", 1.6f, 0.6f);
            Fx.play(o, "entity.ghast.scream", 1.2f, 0.7f);
            Sched.loop(1, 7, i -> {
                double dist = 1.5 + i * 1.4, rad = dist * Math.tan(Math.toRadians(40));
                Fx.ring(o.clone().add(d.clone().multiply(dist)), d, rad, (int) (10 + rad * 6), i * 0.5, q -> {
                    Fx.dust(q, i % 2 == 0 ? 0xC03A7D : 0x3A0F2B, 1.5f);
                    if (Fx.rnd() < 0.25) Fx.spawn(Particle.SOUL, q, 1, 0.05, 0.05, 0.05, 0.02);
                });
                return true;
            });
            for (LivingEntity f : Combat.foesCone(p, o, d, 11, 40)) {
                c.hurt(f, 1.0);
                StatusEngine.apply(f, Status.TERROR, 36, p);
                Fx.spawn(Particle.SOUL, Kit.mid(f).add(0, 0.8, 0), 12, 0.3, 0.3, 0.3, 0.04);
            }
            return true;
        }

        static boolean warp(Ctx c) {
            LivingEntity t = c.aim(22);
            if (t == null) return c.fail("No target in sight");
            Player p = c.p;
            Fx.play(t.getLocation(), "entity.warden.sonic_charge", 1.2f, 1.7f);
            Fx.play(t.getLocation(), "block.sculk_shrieker.shriek", 1.0f, 1.8f);
            c.hurt(t, 1.5);
            StatusEngine.apply(t, Status.VERTIGO, 60, p);
            Sched.loop(2, 30, i -> {
                if (!t.isValid()) return false;
                Location head = t.getEyeLocation();
                Fx.line(p.getEyeLocation().subtract(0, 0.3, 0), head, 0.4, q -> Fx.dust(q, Fx.rainbow(Fx.rnd()), 1.0f));
                for (int ring = 0; ring < 3; ring++)
                    Fx.ring(head.clone().add(0, 0.3 + ring * 0.25, 0), 0.5 + ring * 0.15, 12, i * 0.5 * (ring % 2 == 0 ? 1 : -1), q -> Fx.dust(q, Fx.rainbow(Fx.rnd() * 0.3 + i * 0.03), 1.1f));
                return true;
            });
            return true;
        }

        static boolean terror(Ctx c) {
            Player p = c.p;
            Location target = Fx.ground(c.aimPoint(24));
            World w = target.getWorld();
            Location spawn = target.clone().add(14, 17, 0);
            Fx.play(target, "entity.phantom.ambient", 2f, 0.4f);
            Fx.play(target, "entity.ender_dragon.growl", 1.4f, 0.4f);
            org.bukkit.entity.Phantom ph = w.spawn(spawn, org.bukkit.entity.Phantom.class, m -> {
                m.setAI(false);
                m.setGravity(false);
                m.setInvulnerable(true);
                m.setSilent(true);
                m.setPersistent(false);
                m.setCollidable(false);
                m.setSize(18);
                m.setShouldBurnInDay(false);
                m.setRemoveWhenFarAway(false);
            });
            Disp.track(ph);
            final int circle = 90, dive = 24;
            Location[] last = {spawn.clone()};
            Sched.loop(1, circle + dive + 14, i -> {
                if (!ph.isValid() || !c.alive()) return false;
                Location pos;
                if (i < circle) {
                    double a = i * 0.075;
                    pos = target.clone().add(Math.cos(a) * 15, 16 + Math.sin(i * 0.12) * 1.5, Math.sin(a) * 15);
                } else if (i < circle + dive) {
                    double t = (i - circle) / (double) dive;
                    double a = circle * 0.075;
                    Location from = target.clone().add(Math.cos(a) * 15, 16, Math.sin(a) * 15);
                    double e = t * t;
                    pos = from.clone().add(target.toVector().add(new Vector(0, 1.5, 0)).subtract(from.toVector()).multiply(e));
                } else {
                    double t = (i - circle - dive) / 14.0;
                    pos = target.clone().add(0, 1.5 + t * 14, 0).add(Math.cos(circle * 0.075) * t * 10, 0, Math.sin(circle * 0.075) * t * 10);
                }
                Vector mv = pos.toVector().subtract(last[0].toVector());
                if (mv.lengthSquared() > 1e-4) pos.setDirection(mv);
                last[0] = pos.clone();
                ph.teleport(pos);
                Fx.spawn(Particle.SQUID_INK, pos, 4, 1.2, 0.4, 1.2, 0.02);
                Fx.spawn(Particle.SCULK_SOUL, pos, 2, 1.0, 0.3, 1.0, 0.02);
                Fx.dust(pos, 0x3A0F2B, 2.2f, 6, 1.4);
                if (i < circle) {
                    if (i % 6 == 0) Fx.ring(target.clone().add(0, 0.1, 0), 16, 80, i * 0.05, q -> Fx.dust(Fx.ground(q), 0xC03A7D, 1.3f));
                    if (i % 30 == 15) {
                        Fx.play(target, "entity.phantom.death", 2f, 0.5f);
                        for (LivingEntity f : c.foes(target, 18)) {
                            StatusEngine.apply(f, Status.TERROR, 16, p);
                            StatusEngine.apply(f, Status.VERTIGO, 16, p);
                            Fx.spawn(Particle.SOUL, Kit.mid(f), 12, 0.3, 0.5, 0.3, 0.04);
                        }
                    }
                } else if (i == circle) {
                    Fx.play(pos, "entity.phantom.swoop", 2f, 0.5f);
                } else if (i == circle + dive) {
                    Location hit = target.clone();
                    Fx.shock(hit, 9, 8, 0xC03A7D, Material.OBSIDIAN);
                    Fx.burst(hit.clone().add(0, 1, 0), 0xC03A7D, 4.0, 70);
                    Fx.spawn(Particle.EXPLOSION_EMITTER, hit, 2, 1, 1, 1, 0);
                    Fx.play(hit, "entity.generic.explode", 1.6f, 0.5f);
                    Fx.play(hit, "entity.phantom.death", 2f, 0.4f);
                    for (LivingEntity f : c.foes(hit, 9)) { c.hurt(f, 4.0); c.apply(f, Status.STUN, 20); Combat.away(hit, f, 1.4, 0.8); }
                }
                return true;
            }, () -> {
                Fx.burst(last[0], 0x3A0F2B, 3.0, 40);
                Disp.untrack(ph);
            });
            return true;
        }
    }

    // =====================================================================================  HAZE
    static final class Haze extends Gem {
        private final Map<UUID, Long> dodgeCd = new HashMap<>();

        Haze() {
            super("haze", "Haze", 0xB5B8D6, "☁", Role.CONTROLLER, Material.GRAY_DYE,
                "Which one was the real one? Now you will never know.",
                new Passive("Mirage Dodge", "Every 14 seconds the next melee hit against you strikes an afterimage instead: no damage, and a short burst of speed."),
                new Ability("Smoke Bomb", "☁", Material.GUNPOWDER, Kind.ZONE, 30,
                    "Lob a smoke bomb that fills a 4.5 block cloud for 6 seconds. Enemies inside are blinded by darkness and you move faster and become invisible to outsiders while you stand in it.", Haze::smoke),
                new Ability("Mirror Images", "⧉", Material.GLASS, Kind.DEFENSE, 75,
                    "Spawn three perfect copies of yourself, wearing your skin and gear, and vanish for 2 seconds at 35% extra speed. Strike a copy and it bursts into blinding smoke.", Haze::images),
                new Ability("Phantasm Parade", "☻", Material.ARMOR_STAND, Kind.SUMMON, 250,
                    "Six copies of you sprint at the nearest enemies and detonate in smoke: 2 hearts and a blinding cloud each. You turn invisible for 5 seconds while the chaos unfolds.", Haze::parade));
        }

        @Override public void onDamaged(Player p, EntityDamageEvent e) {
            if (e.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK && e.getCause() != EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK) return;
            long now = System.currentTimeMillis();
            if (dodgeCd.getOrDefault(p.getUniqueId(), 0L) > now) return;
            dodgeCd.put(p.getUniqueId(), now + 14000L);
            e.setCancelled(true);
            Location at = p.getLocation().add(0, 1, 0);
            smokePuff(at, 1.4);
            Fx.play(at, "entity.enderman.teleport", 0.8f, 1.8f);
            Mods.setFor(p, Attribute.MOVEMENT_SPEED, "haze_dodge", 0.2, Operation.MULTIPLY_SCALAR_1, 25);
            p.sendActionBar(Txt.t("☁  Mirage Dodge", 0xB5B8D6));
        }

        @Override public Component meter(Player p) {
            long rem = dodgeCd.getOrDefault(p.getUniqueId(), 0L) - System.currentTimeMillis();
            return rem <= 0 ? Txt.t("✦ dodge", 0xB5B8D6) : Txt.t("✦ " + (rem / 1000 + 1) + "s", Txt.DIM);
        }

        @Override public void onUnequip(Player p) { Conceal.reveal(p); Mods.clear(p, Attribute.MOVEMENT_SPEED, "haze_dodge"); }

        static boolean smoke(Ctx c) {
            Player p = c.p;
            Fx.play(c.feet(), "entity.snowball.throw", 1f, 0.6f);
            Bolt.of(p, c.eye().add(c.dir().multiply(0.7)), c.dir().add(new Vector(0, 0.1, 0)), 1.2, 28, 0.6).gravity(0.04)
                .trail(q -> { Fx.dust(q, 0x8F92B0, 1.6f); Fx.spawn(Particle.CAMPFIRE_COSY_SMOKE, q, 1, 0.05, 0.05, 0.05, 0.01); })
                .onEnd(at -> cloud(c, Fx.ground(at)))
                .launch();
            return true;
        }

        private static void cloud(Ctx c, Location center) {
            Player p = c.p;
            double r = 4.5;
            Fx.play(center, "entity.generic.extinguish_fire", 1.5f, 0.5f);
            Fx.play(center, "block.fire.extinguish", 1.5f, 0.6f);
            Sched.loop(4, 30, i -> {
                for (int k = 0; k < 10; k++) {
                    double a = Fx.rnd() * Math.PI * 2, rr = Math.sqrt(Fx.rnd()) * r;
                    Location q = center.clone().add(Math.cos(a) * rr, Fx.rnd() * 3.0, Math.sin(a) * rr);
                    Fx.spawn(Particle.CAMPFIRE_COSY_SMOKE, q, 1, 0.1, 0.1, 0.1, 0.005);
                    if (k % 2 == 0) Fx.dust(q, 0x8F92B0, 2.2f);
                }
                for (LivingEntity f : c.foes(center.clone().add(0, 1, 0), r + 0.5)) {
                    if (f instanceof Player fp) fp.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 50, 0, false, false, false));
                    StatusEngine.apply(f, Status.VERTIGO, 6, p);
                }
                if (p.isOnline() && p.getLocation().distanceSquared(center) < (r + 0.5) * (r + 0.5)) {
                    Conceal.hide(p, 12, false);
                    Mods.setFor(p, Attribute.MOVEMENT_SPEED, "haze_cloud", 0.25, Operation.MULTIPLY_SCALAR_1, 10);
                }
                return true;
            });
        }

        static boolean images(Ctx c) {
            Player p = c.p;
            Location base = p.getLocation();
            Fx.play(base, "entity.illusioner.cast_spell", 1.5f, 1.2f);
            Fx.play(base, "entity.illusioner.mirror_move", 1.5f, 1.0f);
            smokePuff(base.clone().add(0, 1, 0), 1.8);
            for (int k = 0; k < 3; k++) {
                double a = Math.toRadians(p.getLocation().getYaw()) + (k - 1) * 1.15 + Math.PI;
                Location at = base.clone().add(Math.cos(a) * 2.6, 0, Math.sin(a) * 2.6);
                if (!standable(at)) at = base.clone();
                at.setYaw(base.getYaw() + (float) (Fx.rnd(-50, 50)));
                decoy(p, at, 160);
                Fx.burst(at.clone().add(0, 1, 0), 0xB5B8D6, 1.0, 16);
            }
            Conceal.hide(p, AbilityScope.dur(40), false);
            Mods.setFor(p, Attribute.MOVEMENT_SPEED, "haze_images", 0.35, Operation.MULTIPLY_SCALAR_1, AbilityScope.dur(40));
            return true;
        }

        static boolean parade(Ctx c) {
            Player p = c.p;
            List<LivingEntity> foes = new ArrayList<>(c.foes(p.getLocation(), 26));
            foes.sort(Comparator.comparingDouble(f -> f.getLocation().distanceSquared(p.getLocation())));
            Location base = p.getLocation();
            Fx.play(base, "entity.illusioner.prepare_mirror", 1.6f, 0.8f);
            Fx.play(base, "entity.evoker.cast_spell", 1.4f, 1.4f);
            smokePuff(base.clone().add(0, 1, 0), 2.4);
            Conceal.hide(p, AbilityScope.dur(100), false);
            Mods.setFor(p, Attribute.MOVEMENT_SPEED, "haze_images", 0.3, Operation.MULTIPLY_SCALAR_1, AbilityScope.dur(100));
            for (int k = 0; k < 6; k++) {
                final int kk = k;
                double a = k * Math.PI / 3;
                Location at = base.clone().add(Math.cos(a) * 2.0, 0, Math.sin(a) * 2.0);
                if (!standable(at)) at = base.clone();
                final LivingEntity tgt = foes.isEmpty() ? null : foes.get(k % foes.size());
                final Vector fallback = new Vector(Math.cos(a), 0, Math.sin(a));
                Mannequin d = decoy(p, at, AbilityScope.dur(110));
                Sched.loop(1, AbilityScope.dur(100), i -> {
                    if (!d.isValid() || !DECOYS.containsKey(d.getUniqueId())) return false;
                    Location cur = d.getLocation();
                    Vector dir = tgt != null && tgt.isValid() ? tgt.getLocation().toVector().subtract(cur.toVector()) : fallback;
                    dir.setY(0);
                    if (dir.lengthSquared() < 0.01) return true;
                    double dist = dir.length();
                    dir.normalize();
                    if (tgt != null && tgt.isValid() && dist < 1.6) { explode(c, d); return false; }
                    Location next = cur.clone().add(dir.clone().multiply(0.62));
                    next = Fx.ground(next);
                    next.setDirection(dir);
                    d.teleport(next);
                    if (i % 3 == kk % 3) Fx.spawn(Particle.CAMPFIRE_COSY_SMOKE, next.clone().add(0, 0.3, 0), 1, 0.2, 0.1, 0.2, 0.01);
                    return true;
                }, () -> { if (d.isValid() && DECOYS.containsKey(d.getUniqueId())) explode(c, d); });
            }
            return true;
        }

        private static void explode(Ctx c, Mannequin d) {
            if (DECOYS.remove(d.getUniqueId()) == null) return;
            Location at = d.getLocation().add(0, 1, 0);
            Disp.untrack(d);
            smokePuff(at, 2.4);
            Fx.burst(at, 0xB5B8D6, 2.2, 34);
            Fx.play(at, "entity.generic.explode", 0.9f, 1.5f);
            for (LivingEntity f : c.foes(at, 3.2)) {
                c.hurt(f, 2.0);
                Combat.away(at, f, 0.7, 0.3);
                if (f instanceof Player fp) fp.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 60, 0, false, false, false));
            }
        }
    }
}
