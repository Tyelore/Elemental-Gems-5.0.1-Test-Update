package com.elementalgems.core;

import com.elementalgems.ElementalGemsPlugin;
import com.elementalgems.fx.Sched;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/** Real-mob summons owned by a player. They never drop loot, never attack friends and always despawn. */
public final class Summons {
    private Summons() { }

    private static final Set<UUID> LIVE = new HashSet<>();
    private static NamespacedKey ownerKey() { return new NamespacedKey(ElementalGemsPlugin.get(), "summon_owner"); }
    private static NamespacedKey heartsKey() { return new NamespacedKey(ElementalGemsPlugin.get(), "summon_hearts"); }

    public static <T extends Mob> T spawn(Player owner, Location at, Class<T> type, int lifeTicks, double hearts, Consumer<T> init) {
        T mob = at.getWorld().spawn(at, type, m -> {
            m.getPersistentDataContainer().set(ownerKey(), PersistentDataType.STRING, owner.getUniqueId().toString());
            m.getPersistentDataContainer().set(heartsKey(), PersistentDataType.DOUBLE, hearts * AbilityScope.damage());
            m.setPersistent(false);
            m.setRemoveWhenFarAway(true);
            m.setCanPickupItems(false);
            if (init != null) init.accept(m);
        });
        LIVE.add(mob.getUniqueId());
        Sched.later(AbilityScope.dur(lifeTicks), () -> remove(mob));
        return mob;
    }

    public static boolean isSummon(Entity e) { return e.getPersistentDataContainer().has(ownerKey(), PersistentDataType.STRING); }

    public static UUID ownerId(Entity e) {
        String s = e.getPersistentDataContainer().get(ownerKey(), PersistentDataType.STRING);
        if (s == null) return null;
        try { return UUID.fromString(s); } catch (IllegalArgumentException ex) { return null; }
    }

    public static Player owner(Entity e) { UUID id = ownerId(e); return id == null ? null : Bukkit.getPlayer(id); }

    public static double hearts(Entity e) { return e.getPersistentDataContainer().getOrDefault(heartsKey(), PersistentDataType.DOUBLE, 1.5); }

    public static boolean friendly(Player viewer, Entity e) {
        UUID o = ownerId(e);
        if (o == null) return false;
        if (o.equals(viewer.getUniqueId())) return true;
        Player op = Bukkit.getPlayer(o);
        return op != null && (ElementalGemsPlugin.get().isTrusted(viewer, op) || ElementalGemsPlugin.get().isTrusted(op, viewer));
    }

    public static void remove(Entity e) {
        LIVE.remove(e.getUniqueId());
        if (e.isValid()) {
            com.elementalgems.fx.Fx.spawn(org.bukkit.Particle.POOF, e.getLocation().add(0, 0.5, 0), 8, 0.3, 0.3, 0.3, 0.03);
            e.remove();
        }
    }

    public static void killOwned(UUID owner) {
        for (UUID id : new ArrayList<>(LIVE)) {
            Entity e = Bukkit.getEntity(id);
            if (e == null) { LIVE.remove(id); continue; }
            if (owner.equals(ownerId(e))) remove(e);
        }
    }

    public static void clearAll() {
        for (UUID id : new ArrayList<>(LIVE)) { Entity e = Bukkit.getEntity(id); if (e != null) e.remove(); }
        LIVE.clear();
    }

    /** Keeps hunters pointed at something worth hunting. Called every 10 ticks. */
    public static void tick() {
        for (UUID id : new ArrayList<>(LIVE)) {
            Entity e = Bukkit.getEntity(id);
            if (!(e instanceof Mob m) || !m.isValid()) { LIVE.remove(id); continue; }
            Player owner = owner(m);
            if (owner == null || owner.isDead()) { remove(m); continue; }
            LivingEntity t = m.getTarget();
            if (t != null && Combat.valid(owner, t) && t.getWorld() == m.getWorld() && t.getLocation().distanceSquared(m.getLocation()) < 900) continue;
            LivingEntity best = null;
            double bd = 26 * 26;
            for (LivingEntity c : Combat.foes(owner, owner.getLocation(), 26)) {
                double d = c.getLocation().distanceSquared(m.getLocation());
                if (d < bd) { bd = d; best = c; }
            }
            m.setTarget(best);
        }
    }
}
