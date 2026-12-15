package com.elementalgems.core;

import com.elementalgems.fx.Disp;
import com.elementalgems.fx.Fx;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier.Operation;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Applies, ticks and removes custom statuses. Runs once per server tick. */
public final class StatusEngine {
    private StatusEngine() { }

    private static final class Inst {
        long until, nextDot;
        int stacks = 1;
        double mag, stored;
        double dmg = 1.0;   // damage multiplier of the ability that applied it (affects damage-over-time ticks)
        UUID src;
        Display cube;
    }

    private static final Map<UUID, EnumMap<Status, Inst>> ACTIVE = new HashMap<>();
    private static long now;

    // ------------------------------------------------------------------ public API
    public static void apply(LivingEntity t, Status s, int ticks, Player src) { apply(t, s, ticks, 1, 0, src); }

    /** Applies a status; the duration follows the running ability's Duration setting. */
    public static void apply(LivingEntity t, Status s, int ticks, int addStacks, double mag, Player src) {
        applyExact(t, s, AbilityScope.dur(ticks), addStacks, mag, src);
    }

    /** Applies a status for exactly {@code ticks} (the caller already scaled the duration). */
    public static void applyExact(LivingEntity t, Status s, int ticks, int addStacks, double mag, Player src) {
        if (t == null || !t.isValid() || t.isDead()) return;
        EnumMap<Status, Inst> map = ACTIVE.computeIfAbsent(t.getUniqueId(), k -> new EnumMap<>(Status.class));
        Inst in = map.get(s);
        boolean fresh = in == null;
        if (fresh) { in = new Inst(); in.stacks = 0; map.put(s, in); }
        in.until = Math.max(in.until, now + ticks);
        in.stacks = Math.min(s.maxStacks, in.stacks + Math.max(1, addStacks));
        in.mag = fresh ? mag : Math.max(in.mag, mag);
        if (src != null) in.src = src.getUniqueId();
        in.dmg = AbilityScope.damage();
        if (fresh) in.nextDot = now + 20;
        engage(t, s, in, fresh);
    }

    public static boolean has(Entity e, Status s) {
        Map<Status, Inst> m = ACTIVE.get(e.getUniqueId());
        return m != null && m.containsKey(s);
    }

    public static int stacks(Entity e, Status s) {
        Map<Status, Inst> m = ACTIVE.get(e.getUniqueId());
        Inst in = m == null ? null : m.get(s);
        return in == null ? 0 : in.stacks;
    }

    public static void clear(Entity e, Status s) {
        EnumMap<Status, Inst> m = ACTIVE.get(e.getUniqueId());
        if (m == null) return;
        Inst in = m.remove(s);
        if (in != null && e instanceof LivingEntity le) disengage(le, s, in, false);
        if (m.isEmpty()) ACTIVE.remove(e.getUniqueId());
    }

    public static void clearAll(Entity e) {
        EnumMap<Status, Inst> m = ACTIVE.remove(e.getUniqueId());
        if (m == null || !(e instanceof LivingEntity le)) return;
        for (Map.Entry<Status, Inst> en : m.entrySet()) disengage(le, en.getKey(), en.getValue(), false);
        Mods.clearAll(le);
    }

    /** Removes every status from the entity but leaves unrelated attribute buffs (passives) alone. */
    public static void cleanse(Entity e) {
        EnumMap<Status, Inst> m = ACTIVE.remove(e.getUniqueId());
        if (m == null || !(e instanceof LivingEntity le)) return;
        for (Map.Entry<Status, Inst> en : m.entrySet()) disengage(le, en.getKey(), en.getValue(), false);
    }

    public static void wipe() {
        for (UUID id : new ArrayList<>(ACTIVE.keySet())) { Entity e = Bukkit.getEntity(id); if (e != null) clearAll(e); }
        ACTIVE.clear();
    }

    public static boolean moveLocked(Entity e) {
        Map<Status, Inst> m = ACTIVE.get(e.getUniqueId());
        if (m == null) return false;
        for (Status s : m.keySet()) if (s.lockMove) return true;
        return false;
    }

    public static boolean castLocked(Entity e) {
        Map<Status, Inst> m = ACTIVE.get(e.getUniqueId());
        if (m == null) return false;
        for (Status s : m.keySet()) if (s.lockCast) return true;
        return false;
    }

    public static boolean attackLocked(Entity e) {
        Map<Status, Inst> m = ACTIVE.get(e.getUniqueId());
        if (m == null) return false;
        for (Status s : m.keySet()) if (s.lockAttack) return true;
        return false;
    }

    /** Extra damage multiplier from Exposed / Frozen / Corrode style statuses. */
    public static double exposure(LivingEntity e) {
        Map<Status, Inst> m = ACTIVE.get(e.getUniqueId());
        if (m == null) return 0;
        double x = 0;
        Inst ex = m.get(Status.EXPOSED);
        if (ex != null) x += ex.mag;
        if (m.containsKey(Status.FROZEN)) x += 0.25;
        return x;
    }

    public static double healFactor(LivingEntity e) {
        Map<Status, Inst> m = ACTIVE.get(e.getUniqueId());
        if (m == null) return 1.0;
        double f = 1.0;
        Inst w = m.get(Status.ANTIHEAL);
        if (w != null) f *= Math.max(0, 1.0 - w.mag);
        if (m.containsKey(Status.VENOM)) f *= 0.6;
        if (m.containsKey(Status.ROT)) f *= 0.4;
        return f;
    }

    /** While stasis holds, incoming damage is banked here instead of applied. Returns true if banked. */
    public static boolean bank(Entity e, double finalDamage) {
        Map<Status, Inst> m = ACTIVE.get(e.getUniqueId());
        Inst in = m == null ? null : m.get(Status.STASIS);
        if (in == null) return false;
        in.stored += finalDamage;
        return true;
    }

    // ------------------------------------------------------------------ lifecycle
    private static void engage(LivingEntity t, Status s, Inst in, boolean fresh) {
        switch (s) {
            case ROOT, STUN, FROZEN, STASIS -> {
                Mods.set(t, Attribute.JUMP_STRENGTH, "st_lock", -1.0, Operation.MULTIPLY_SCALAR_1);
                if (t instanceof Mob m) m.setAware(false);
                if (s == Status.FROZEN && fresh && in.cube == null) {
                    Location c = t.getLocation().add(0, t.getHeight() / 2, 0);
                    float w = (float) t.getWidth() + 0.5f, h = (float) t.getHeight() + 0.45f;
                    in.cube = Disp.block(c, Material.LIGHT_BLUE_STAINED_GLASS, w, h, w, 0f, 0, false, true);
                }
            }
            case CHILL -> {
                Mods.set(t, Attribute.MOVEMENT_SPEED, "st_chill", -0.35, Operation.MULTIPLY_SCALAR_1);
                Mods.set(t, Attribute.ATTACK_SPEED, "st_chill", -0.4, Operation.MULTIPLY_SCALAR_1);
            }
            case BOG -> {
                Mods.set(t, Attribute.MOVEMENT_SPEED, "st_bog", -0.5, Operation.MULTIPLY_SCALAR_1);
                Mods.set(t, Attribute.JUMP_STRENGTH, "st_bog", -0.7, Operation.MULTIPLY_SCALAR_1);
            }
            case GROUNDED -> Mods.set(t, Attribute.JUMP_STRENGTH, "st_ground", -1.0, Operation.MULTIPLY_SCALAR_1);
            case WEIGHTLESS -> {
                Mods.set(t, Attribute.GRAVITY, "st_grav", in.mag - 0.08, Operation.ADD_NUMBER);
                Mods.set(t, Attribute.FALL_DAMAGE_MULTIPLIER, "st_grav", -1.0, Operation.MULTIPLY_SCALAR_1);
            }
            case CRUSHED -> {
                Mods.set(t, Attribute.GRAVITY, "st_crush", 0.22, Operation.ADD_NUMBER);
                Mods.set(t, Attribute.JUMP_STRENGTH, "st_crush", -1.0, Operation.MULTIPLY_SCALAR_1);
                Mods.set(t, Attribute.MOVEMENT_SPEED, "st_crush", -0.4, Operation.MULTIPLY_SCALAR_1);
                Mods.set(t, Attribute.FALL_DAMAGE_MULTIPLIER, "st_crush", -1.0, Operation.MULTIPLY_SCALAR_1);
            }
            case ATROPHY -> Mods.set(t, Attribute.MAX_HEALTH, "st_atrophy", -(in.mag <= 0 ? 1.0 : in.mag) * in.stacks, Operation.ADD_NUMBER);
            default -> { }
        }
    }

    private static void disengage(LivingEntity t, Status s, Inst in, boolean natural) {
        switch (s) {
            case ROOT, STUN, FROZEN, STASIS -> {
                if (!stillLocked(t, s)) {
                    Mods.clear(t, Attribute.JUMP_STRENGTH, "st_lock");
                    if (t instanceof Mob m) m.setAware(true);
                }
                if (in.cube != null) { Disp.kill(in.cube); in.cube = null; }
                if (s == Status.FROZEN && natural) {
                    Location c = t.getLocation().add(0, t.getHeight() / 2, 0);
                    Fx.blocks(c, Material.ICE, 40, 0.5);
                    Fx.play(c, "block.glass.break", 1.1f, 1.2f);
                }
                if (s == Status.STASIS && in.stored > 0 && natural) {
                    Player src = in.src == null ? null : Bukkit.getPlayer(in.src);
                    Location c = t.getLocation().add(0, t.getHeight() / 2, 0);
                    Fx.burst(c, 0xFFD36B, 2.2, 40);
                    Fx.play(c, "block.amethyst_block.resonate", 1.2f, 0.7f);
                    Combat.dot(src, t, Math.min(8.0, in.stored / 2.0) * in.dmg);
                }
            }
            case CHILL -> { Mods.clear(t, Attribute.MOVEMENT_SPEED, "st_chill"); Mods.clear(t, Attribute.ATTACK_SPEED, "st_chill"); }
            case BOG -> { Mods.clear(t, Attribute.MOVEMENT_SPEED, "st_bog"); Mods.clear(t, Attribute.JUMP_STRENGTH, "st_bog"); }
            case GROUNDED -> Mods.clear(t, Attribute.JUMP_STRENGTH, "st_ground");
            case WEIGHTLESS -> { Mods.clear(t, Attribute.GRAVITY, "st_grav"); Mods.clear(t, Attribute.FALL_DAMAGE_MULTIPLIER, "st_grav"); }
            case CRUSHED -> {
                Mods.clear(t, Attribute.GRAVITY, "st_crush"); Mods.clear(t, Attribute.JUMP_STRENGTH, "st_crush");
                Mods.clear(t, Attribute.MOVEMENT_SPEED, "st_crush"); Mods.clear(t, Attribute.FALL_DAMAGE_MULTIPLIER, "st_crush");
            }
            case ATROPHY -> Mods.clear(t, Attribute.MAX_HEALTH, "st_atrophy");
            default -> { }
        }
    }

    private static boolean stillLocked(LivingEntity t, Status except) {
        Map<Status, Inst> m = ACTIVE.get(t.getUniqueId());
        if (m == null) return false;
        for (Map.Entry<Status, Inst> en : m.entrySet())
            if (en.getKey() != except && en.getKey().lockMove && en.getKey() != Status.SILENCE && en.getKey() != Status.TERROR) return true;
        return false;
    }

    // ------------------------------------------------------------------ per-tick processing
    public static void tick() {
        now++;
        if (ACTIVE.isEmpty()) return;
        for (UUID id : new ArrayList<>(ACTIVE.keySet())) {
            EnumMap<Status, Inst> map = ACTIVE.get(id);
            if (map == null) continue;
            Entity ent = Bukkit.getEntity(id);
            if (!(ent instanceof LivingEntity le) || !le.isValid() || le.isDead()) {
                if (ent instanceof LivingEntity dead) for (Map.Entry<Status, Inst> en : map.entrySet()) disengage(dead, en.getKey(), en.getValue(), false);
                ACTIVE.remove(id);
                continue;
            }
            for (Map.Entry<Status, Inst> en : new ArrayList<>(map.entrySet())) {
                Status s = en.getKey();
                Inst in = en.getValue();
                if (now >= in.until) {
                    map.remove(s);
                    disengage(le, s, in, true);
                    continue;
                }
                process(le, s, in);
            }
            if (map.isEmpty()) ACTIVE.remove(id);
        }
    }

    private static void process(LivingEntity le, Status s, Inst in) {
        Player src = in.src == null ? null : Bukkit.getPlayer(in.src);
        switch (s) {
            case ROOT, STUN, FROZEN, STASIS -> {
                if (!(le instanceof Player)) { Vector v = le.getVelocity(); le.setVelocity(new Vector(0, Math.min(0, v.getY()), 0)); }
            }
            case TERROR -> {
                if (src != null && src.getWorld() == le.getWorld()) {
                    Vector away = le.getLocation().toVector().subtract(src.getLocation().toVector()).setY(0);
                    if (away.lengthSquared() > 0.01) le.setVelocity(away.normalize().multiply(0.34).setY(le.getVelocity().getY()));
                }
            }
            case VERTIGO -> {
                if (le instanceof Player p && now % 4 == 0) {
                    float yaw = p.getLocation().getYaw() + (float) Fx.rnd(-26, 26);
                    float pitch = (float) Math.max(-80, Math.min(80, p.getLocation().getPitch() + Fx.rnd(-9, 9)));
                    p.setRotation(yaw, pitch);
                }
            }
            case VENOM -> {
                if (now >= in.nextDot) { in.nextDot = now + 20; Combat.dot(src, le, 0.26 * in.stacks * in.dmg); Fx.dust(head(le), 0x8CFF2E, 1.1f, 4, 0.25); }
            }
            case BLEED -> {
                if (now >= in.nextDot) { in.nextDot = now + 20; Combat.dot(src, le, 0.3 * in.stacks * in.dmg); Fx.dust(le.getLocation().add(0, 1.0, 0), 0xC1122B, 1.2f, 5, 0.25); }
            }
            case ROT -> {
                if (now >= in.nextDot) { in.nextDot = now + 20; Combat.dot(src, le, 0.24 * in.stacks * in.dmg); Fx.dust(le.getLocation().add(0, 1.0, 0), 0x6B4E71, 1.2f, 5, 0.3); }
            }
            case SCORCH -> {
                if (now >= in.nextDot) { in.nextDot = now + 10; Combat.dot(src, le, 0.18 * in.dmg); Fx.spawn(Particle.FLAME, le.getLocation().add(0, 1, 0), 4, 0.25, 0.4, 0.25, 0.01); }
            }
            default -> { }
        }
        if (now % 8 == 0) indicator(le, s, in);
    }

    private static Location head(LivingEntity e) { return e.getLocation().add(0, e.getHeight() + 0.35, 0); }

    private static void indicator(LivingEntity le, Status s, Inst in) {
        Location h = head(le), feet = le.getLocation().add(0, 0.1, 0);
        switch (s) {
            case STUN -> Fx.ring(h, 0.35, 3, now * 0.4, q -> Fx.dust(q, 0xFFE066, 1.0f));
            case SILENCE -> Fx.ring(h, 0.3, 5, now * 0.2, q -> Fx.dust(q, 0xB39DDB, 0.9f));
            case ROOT -> Fx.ring(feet, 0.6, 8, q -> Fx.dust(q, 0x5BBF59, 1.0f));
            case FROZEN -> Fx.spawn(Particle.SNOWFLAKE, le.getLocation().add(0, 1, 0), 3, 0.3, 0.5, 0.3, 0.0);
            case STASIS -> Fx.ring(h, 0.4, 8, now * 0.3, q -> Fx.dust(q, 0xFFD36B, 0.9f));
            case CHILL -> Fx.spawn(Particle.SNOWFLAKE, le.getLocation().add(0, 1, 0), 2, 0.3, 0.5, 0.3, 0.0);
            case BOG -> Fx.dust(feet, 0x5A3F28, 1.3f, 4, 0.3);
            case GROUNDED -> Fx.ring(feet, 0.5, 6, q -> Fx.dust(q, 0x8D8D8D, 1.0f));
            case WEIGHTLESS -> Fx.spawn(Particle.END_ROD, le.getLocation().add(0, 0.4, 0), 2, 0.25, 0.1, 0.25, 0.02);
            case CRUSHED -> Fx.ring(h, 0.45, 6, now * 0.5, q -> Fx.dust(q, 0x6B2FB8, 1.0f));
            case TERROR -> Fx.spawn(Particle.SOUL, h, 2, 0.2, 0.1, 0.2, 0.02);
            case VERTIGO -> Fx.ring(h, 0.3, 6, now * 0.6, q -> Fx.dust(q, 0xC9A8FF, 0.9f));
            case EXPOSED -> Fx.spawn(Particle.ENCHANTED_HIT, h, 3, 0.2, 0.1, 0.2, 0.1);
            case MARK -> { for (int i = 0; i < in.stacks; i++) Fx.dust(h.clone().add(Math.cos(i * 1.3) * 0.3, 0.1 * i, Math.sin(i * 1.3) * 0.3), 0xFF7A1A, 1.0f); }
            case ATROPHY -> Fx.dust(le.getLocation().add(0, 1.2, 0), 0x4B3B4F, 1.0f, 3, 0.3);
            default -> { }
        }
    }
}
