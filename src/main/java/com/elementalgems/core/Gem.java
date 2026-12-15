package com.elementalgems.core;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileHitEvent;

/** Base class for every gem. Subclasses define metadata, three abilities and optional passive hooks. */
public abstract class Gem {
    public final String id, name, symbol, flavor;
    public final int rgb;
    public final Role role;
    public final Material icon;
    public final Passive passive;
    public final Ability[] abilities;

    protected Gem(String id, String name, int rgb, String symbol, Role role, Material icon, String flavor,
                  Passive passive, Ability one, Ability two, Ability ultimate) {
        this.id = id; this.name = name; this.rgb = rgb; this.symbol = symbol; this.role = role; this.icon = icon;
        this.flavor = flavor; this.passive = passive; this.abilities = new Ability[]{one, two, ultimate};
    }

    public final Ability ability(int slot) { return abilities[slot - 1]; }

    // ---- passive hooks (all optional) --------------------------------------------------------
    /** Gem moved into the offhand. */
    public void onEquip(Player p) { }
    /** Gem left the offhand, or the owner quit/died. Undo anything long-lived here. */
    public void onUnequip(Player p) { }
    /** Runs every 10 ticks while the gem is active. */
    public void tick(Player p, GemState s) { }
    /** The owner dealt melee/projectile damage. */
    public void onHit(Player p, LivingEntity victim, EntityDamageByEntityEvent e) { }
    /** Runs every 2 ticks while the gem is active — for passives that need fine timing. */
    public void tickFast(Player p, GemState s) { }
    /** A projectile is about to hit the owner. Cancel the event to let it pass through. */
    public void onProjectileHit(Player p, ProjectileHitEvent e) { }
    /** The owner is about to take damage; the event may be modified. */
    public void onDamaged(Player p, EntityDamageEvent e) { }
    /** A mob or player died within 16 blocks of the owner. */
    public void onDeathNearby(Player p, LivingEntity dead) { }
    /** The owner shot a bow or crossbow. */
    public void onShoot(Player p, EntityShootBowEvent e) { }
    /** The owner pressed jump in mid-air with flight allowed. Return true to cancel the toggle (you handled it). */
    public boolean onFlightToggle(Player p) { return false; }
    /** Extra HUD text for passive meters (stacks, charges). */
    public Component meter(Player p) { return null; }
}
