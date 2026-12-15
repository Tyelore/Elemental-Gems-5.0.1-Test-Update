package com.elementalgems.listeners;

import com.elementalgems.ElementalGemsPlugin;
import com.elementalgems.core.Combat;
import com.elementalgems.core.Conceal;
import com.elementalgems.core.Gem;
import com.elementalgems.core.Status;
import com.elementalgems.core.StatusEngine;
import com.elementalgems.core.Summons;
import com.elementalgems.fx.Fx;
import com.elementalgems.gems.UmbralGems;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;

/** Routes combat events into statuses, passives and summons. */
public final class CombatListener implements Listener {
    private static ElementalGemsPlugin pl() { return ElementalGemsPlugin.get(); }

    private static Entity source(Entity damager) {
        if (damager instanceof Projectile pr && pr.getShooter() instanceof Entity s) return s;
        return damager;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        Entity ent = e.getEntity();
        if (UmbralGems.isDecoy(ent)) {
            e.setCancelled(true);
            UmbralGems.popDecoy(ent, e instanceof EntityDamageByEntityEvent ee ? source(ee.getDamager()) : null);
            return;
        }
        if (!(ent instanceof LivingEntity le)) return;
        if (StatusEngine.has(le, Status.STASIS)) {
            StatusEngine.bank(le, e.getFinalDamage());
            e.setCancelled(true);
            Fx.spawn(Particle.END_ROD, le.getLocation().add(0, 1, 0), 3, 0.3, 0.5, 0.3, 0.02);
            return;
        }
        if (e.getCause() != EntityDamageEvent.DamageCause.MAGIC) {
            double x = StatusEngine.exposure(le);
            if (x > 0) e.setDamage(e.getDamage() * (1.0 + x));
        }
        if (ent instanceof Player p) {
            Gem g = pl().gemOf(p);
            if (g != null) g.onDamaged(p, e);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        Entity dmg = e.getDamager();
        if (dmg instanceof LivingEntity dl && StatusEngine.attackLocked(dl)) { e.setCancelled(true); return; }
        if (Summons.isSummon(dmg) && e.getEntity() instanceof LivingEntity victim) {
            e.setCancelled(true);
            Player owner = Summons.owner(dmg);
            if (owner != null && Combat.valid(owner, victim)) Combat.hurt(owner, victim, Summons.hearts(dmg));
            return;
        }
        EntityDamageEvent.DamageCause c = e.getCause();
        if (c != EntityDamageEvent.DamageCause.ENTITY_ATTACK && c != EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK && c != EntityDamageEvent.DamageCause.PROJECTILE) return;
        Entity src = source(dmg);
        if (!(src instanceof Player attacker) || !(e.getEntity() instanceof LivingEntity victim)) return;
        Gem g = pl().gemOf(attacker);
        if (g != null && Combat.valid(attacker, victim)) g.onHit(attacker, victim, e);
        if (Conceal.isHidden(attacker) && Conceal.breaksOnAttack(attacker)) Conceal.reveal(attacker);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onProjectileHit(ProjectileHitEvent e) {
        if (e.getHitEntity() instanceof Player p) {
            Gem g = pl().gemOf(p);
            if (g != null) g.onProjectileHit(p, e);
        }
    }

    @EventHandler
    public void onShoot(EntityShootBowEvent e) {
        if (e.getEntity() instanceof Player p) {
            Gem g = pl().gemOf(p);
            if (g != null) g.onShoot(p, e);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onRegain(EntityRegainHealthEvent e) {
        if (e.getEntity() instanceof LivingEntity le) {
            double f = StatusEngine.healFactor(le);
            if (f < 1.0) e.setAmount(e.getAmount() * f);
        }
    }

    @EventHandler
    public void onDeath(EntityDeathEvent e) {
        LivingEntity dead = e.getEntity();
        if (Summons.isSummon(dead)) { e.getDrops().clear(); e.setDroppedExp(0); return; }
        StatusEngine.clearAll(dead);
        Location at = dead.getLocation();
        for (Player p : at.getWorld().getPlayers()) {
            if (p == dead || p.isDead() || p.getLocation().distanceSquared(at) > 256) continue;
            Gem g = pl().gemOf(p);
            if (g != null) g.onDeathNearby(p, dead);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onTarget(EntityTargetLivingEntityEvent e) {
        if (!Summons.isSummon(e.getEntity())) return;
        Player owner = Summons.owner(e.getEntity());
        LivingEntity t = e.getTarget();
        if (owner == null || t == null || !Combat.valid(owner, t)) e.setCancelled(true);
    }

    // ------------------------------------------------------------------ crowd control enforcement
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent e) {
        Player p = e.getPlayer();
        if (!StatusEngine.moveLocked(p)) return;
        Location from = e.getFrom(), to = e.getTo();
        if (to == null || (from.getX() == to.getX() && from.getZ() == to.getZ())) return;
        Location fixed = from.clone();
        fixed.setY(to.getY());
        fixed.setYaw(to.getYaw());
        fixed.setPitch(to.getPitch());
        e.setTo(fixed);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent e) { if (StatusEngine.attackLocked(e.getPlayer())) e.setCancelled(true); }

    @EventHandler(ignoreCancelled = true)
    public void onLaunch(ProjectileLaunchEvent e) { if (e.getEntity().getShooter() instanceof LivingEntity s && StatusEngine.attackLocked(s)) e.setCancelled(true); }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) { if (StatusEngine.attackLocked(e.getPlayer())) e.setCancelled(true); }

    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) { if (StatusEngine.attackLocked(e.getPlayer())) e.setCancelled(true); }
}
