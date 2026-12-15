package com.elementalgems.core;

import com.elementalgems.ElementalGemsPlugin;
import com.elementalgems.fx.Disp;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;

/** Target validation, area queries, calibrated damage and knockback helpers. */
public final class Combat {
    private Combat() { }

    private static ElementalGemsPlugin pl() { return ElementalGemsPlugin.get(); }

    // ---------------------------------------------------------------- relationships
    public static boolean isAlly(Player owner, Entity e) {
        if (e == owner) return true;
        if (e instanceof Player o) return pl().isTrusted(owner, o);
        return Summons.friendly(owner, e);
    }

    public static boolean valid(Player caster, Entity e) {
        if (!(e instanceof LivingEntity le) || e == caster || !le.isValid() || le.isDead()) return false;
        if (e instanceof ArmorStand || e instanceof Mannequin || e.hasMetadata("NPC") || e.getScoreboardTags().contains(Disp.TAG)) return false;
        if (le instanceof Player o) {
            GameMode gm = o.getGameMode();
            return gm != GameMode.CREATIVE && gm != GameMode.SPECTATOR && !pl().isTrusted(caster, o);
        }
        if (Summons.isSummon(le)) return !Summons.friendly(caster, le);
        return le instanceof Enemy || pl().getConfig().getBoolean("combat.affect-passive-mobs", false);
    }

    private static Location mid(LivingEntity e) { return e.getLocation().add(0, e.getHeight() * 0.5, 0); }

    // ---------------------------------------------------------------- area queries
    public static List<LivingEntity> foes(Player caster, Location c, double r) {
        World w = c.getWorld();
        List<LivingEntity> out = new ArrayList<>();
        if (w == null) return out;
        double lim = (r + 0.5) * (r + 0.5);
        for (LivingEntity le : w.getNearbyLivingEntities(c, r + 1.0))
            if (valid(caster, le) && mid(le).distanceSquared(c) <= lim) out.add(le);
        return out;
    }

    public static List<Player> allies(Player owner, Location c, double r) {
        List<Player> out = new ArrayList<>();
        World w = c.getWorld();
        if (w == null) return out;
        for (Player o : w.getPlayers())
            if (o != owner && !o.isDead() && pl().isTrusted(owner, o) && o.getLocation().distanceSquared(c) <= r * r) out.add(o);
        return out;
    }

    public static List<LivingEntity> foesLine(Player caster, Location from, Vector dir, double len, double width) {
        List<LivingEntity> out = new ArrayList<>();
        World w = from.getWorld();
        if (w == null) return out;
        Vector d = dir.clone().normalize(), o = from.toVector();
        for (LivingEntity le : w.getNearbyLivingEntities(from.clone().add(d.clone().multiply(len / 2)), len / 2 + width + 1.5)) {
            if (!valid(caster, le)) continue;
            Vector rel = mid(le).toVector().subtract(o);
            double t = rel.dot(d);
            if (t < -0.5 || t > len + 0.5) continue;
            if (rel.subtract(d.clone().multiply(t)).length() <= width + le.getWidth() * 0.5) out.add(le);
        }
        return out;
    }

    public static List<LivingEntity> foesCone(Player caster, Location from, Vector dir, double range, double halfAngleDeg) {
        List<LivingEntity> out = new ArrayList<>();
        double cos = Math.cos(Math.toRadians(halfAngleDeg));
        Vector d = dir.clone().normalize();
        for (LivingEntity le : foes(caster, from, range)) {
            Vector to = mid(le).toVector().subtract(from.toVector());
            double len = to.length();
            if (len < 0.8 || d.dot(to.multiply(1.0 / len)) >= cos) out.add(le);
        }
        return out;
    }

    /** Aim-assisted target pick: a fat ray first, then a narrow cone. */
    public static LivingEntity aim(Player p, double range, double tolerance) {
        Location eye = p.getEyeLocation();
        RayTraceResult r = p.getWorld().rayTrace(eye, eye.getDirection(), range, FluidCollisionMode.NEVER, true, tolerance, e -> valid(p, e));
        if (r != null && r.getHitEntity() instanceof LivingEntity le) return le;
        Vector d = eye.getDirection().normalize();
        LivingEntity best = null;
        double bestDot = 0.955;
        for (LivingEntity le : p.getWorld().getNearbyLivingEntities(eye, range)) {
            if (!valid(p, le)) continue;
            Vector to = le.getEyeLocation().toVector().subtract(eye.toVector());
            double dist = to.length();
            if (dist > range || dist < 0.5) continue;
            double dot = d.dot(to.multiply(1.0 / dist));
            if (dot > bestDot && p.hasLineOfSight(le)) { bestDot = dot; best = le; }
        }
        return best;
    }

    public static Location aimPoint(Player p, double range) {
        Location eye = p.getEyeLocation();
        RayTraceResult r = p.getWorld().rayTraceBlocks(eye, eye.getDirection(), range, FluidCollisionMode.NEVER, true);
        if (r == null) return eye.clone().add(eye.getDirection().multiply(range));
        Vector hit = r.getHitPosition();
        return new Location(p.getWorld(), hit.getX(), hit.getY(), hit.getZ()).subtract(eye.getDirection().multiply(0.15));
    }

    // ---------------------------------------------------------------- damage
    /** Fraction of incoming magic damage that actually lands after Protection and Resistance. */
    private static double landing(LivingEntity v) {
        double epf = 0;
        EntityEquipment eq = v.getEquipment();
        if (eq != null) for (ItemStack it : eq.getArmorContents()) if (it != null && !it.getType().isAir()) epf += it.getEnchantmentLevel(Enchantment.PROTECTION);
        double f = 1.0 - Math.min(20.0, epf) * 0.04;
        PotionEffect res = v.getPotionEffect(PotionEffectType.RESISTANCE);
        if (res != null) f *= Math.max(0.0, 1.0 - 0.2 * (res.getAmplifier() + 1));
        return Math.max(0.04, f);
    }

    /** Ability damage expressed in hearts of FINAL damage; Protection IV netherite no longer erases it. */
    public static void hurt(Player caster, LivingEntity v, double hearts) { strike(caster, v, hearts, true); }

    /** Damage-over-time tick: same maths, but never resets invulnerability frames visually. */
    public static void dot(Player caster, LivingEntity v, double hearts) { strike(caster, v, hearts, false); }

    private static void strike(Player caster, LivingEntity v, double hearts, boolean resetFrames) {
        if (v == null || !v.isValid() || v.isDead() || (caster != null && !valid(caster, v))) return;
        double hp = hearts * 2.0 * pl().getConfig().getDouble("combat.damage-multiplier", 1.0) * AbilityScope.damage();
        if (hp <= 0.0) return;
        hp *= 1.0 + StatusEngine.exposure(v);
        double raw = hp / landing(v);
        AbilityScope.Scope prev = AbilityScope.enter(null);   // passives that react to this hit are never scaled
        try {
            if (resetFrames) { v.setNoDamageTicks(0); v.setLastDamage(0); }
            DamageSource.Builder b = DamageSource.builder(DamageType.INDIRECT_MAGIC);
            if (caster != null) b.withCausingEntity(caster).withDirectEntity(caster);
            v.damage(raw, b.build());
        } catch (RuntimeException ex) {
            v.damage(raw, caster);
        } finally {
            AbilityScope.restore(prev);
        }
    }

    public static void heal(LivingEntity e, double hp) {
        if (e == null || !e.isValid() || e.isDead() || hp <= 0) return;
        hp *= StatusEngine.healFactor(e);
        e.setHealth(Math.min(Mods.max(e), e.getHealth() + hp));
    }

    // ---------------------------------------------------------------- movement
    public static void shove(LivingEntity e, Vector v) {
        if (e == null || !e.isValid()) return;
        Vector c = v.clone();
        if (!Double.isFinite(c.getX() + c.getY() + c.getZ())) return;
        if (c.length() > 2.6) c.normalize().multiply(2.6);
        e.setVelocity(c);
    }

    public static void away(Location from, LivingEntity e, double horizontal, double up) {
        Vector v = mid(e).toVector().subtract(from.toVector()).setY(0);
        if (v.lengthSquared() < 1e-4) v = new Vector(java.util.concurrent.ThreadLocalRandom.current().nextDouble() - 0.5, 0, java.util.concurrent.ThreadLocalRandom.current().nextDouble() - 0.5);
        shove(e, v.normalize().multiply(horizontal).setY(up));
    }

    public static void toward(Location to, LivingEntity e, double horizontal, double up) {
        Vector v = to.toVector().subtract(e.getLocation().toVector()).setY(0);
        if (v.lengthSquared() < 1e-4) { shove(e, new Vector(0, up, 0)); return; }
        shove(e, v.normalize().multiply(Math.min(horizontal, Math.sqrt(v.lengthSquared()) * 0.35 + 0.05)).setY(up));
    }

}
