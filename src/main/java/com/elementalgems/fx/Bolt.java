package com.elementalgems.fx;

import com.elementalgems.core.Combat;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** A scripted projectile: swept collision, gravity, homing, piercing and ricochet — all without spawning an entity. */
public final class Bolt {
    private final Player owner;
    private Location pos;
    private Vector vel;
    private final double speed, range, radius;
    private double gravity, turn;
    private int pierce, bounce;
    private boolean ghost;
    private Supplier<LivingEntity> homing;
    private Consumer<Location> trail = l -> { }, onBlock = l -> { }, onEnd = l -> { };
    private BiConsumer<Location, LivingEntity> onEntity = (l, e) -> { };
    private final Set<UUID> hit = new HashSet<>();
    private double traveled;
    private boolean done;

    private Bolt(Player owner, Location from, Vector dir, double speed, double range, double radius) {
        this.owner = owner; this.pos = from.clone(); this.speed = speed; this.range = range; this.radius = radius;
        this.vel = dir.clone().normalize().multiply(speed);
    }

    public static Bolt of(Player owner, Location from, Vector dir, double speedPerTick, double range, double radius) {
        return new Bolt(owner, from, dir, speedPerTick, range, radius);
    }

    public Bolt gravity(double g) { this.gravity = g; return this; }
    public Bolt homing(Supplier<LivingEntity> target, double turnRate) { this.homing = target; this.turn = turnRate; return this; }
    public Bolt pierce(int extra) { this.pierce = extra; return this; }
    public Bolt bounce(int times) { this.bounce = times; return this; }
    public Bolt ghost() { this.ghost = true; return this; }
    public Bolt trail(Consumer<Location> t) { this.trail = t; return this; }
    public Bolt onEntity(BiConsumer<Location, LivingEntity> h) { this.onEntity = h; return this; }
    public Bolt onBlock(Consumer<Location> h) { this.onBlock = h; return this; }
    public Bolt onEnd(Consumer<Location> h) { this.onEnd = h; return this; }

    public void launch() {
        int max = (int) Math.ceil(range / Math.max(0.05, speed)) + 80;
        Sched.loop(1, max, i -> !step(), () -> { if (!done) finish(); });
    }

    private void finish() {
        done = true;
        onEnd.accept(pos.clone());
    }

    /** Returns true once the bolt is finished. */
    private boolean step() {
        World w = pos.getWorld();
        if (w == null || done) return true;
        if (homing != null) {
            LivingEntity t = homing.get();
            if (t != null && t.isValid() && t.getWorld() == w) {
                Vector want = t.getLocation().add(0, t.getHeight() * 0.6, 0).toVector().subtract(pos.toVector());
                if (want.lengthSquared() > 0.01) vel = vel.clone().normalize().multiply(1 - turn).add(want.normalize().multiply(turn)).normalize().multiply(speed);
            }
        }
        if (gravity != 0) vel.setY(vel.getY() - gravity);
        double len = vel.length();
        if (len < 1e-4) { finish(); return true; }
        Vector dir = vel.clone().multiply(1.0 / len);
        RayTraceResult br = ghost ? null : w.rayTraceBlocks(pos, dir, len + 0.05, FluidCollisionMode.NEVER, true);
        double seg = br == null ? len : Math.max(0.0, br.getHitPosition().distance(pos.toVector()));
        Vector start = pos.toVector();
        Location end = pos.clone().add(dir.clone().multiply(seg));

        // entity sweep
        BoundingBox sweep = BoundingBox.of(start, end.toVector()).expand(radius + 0.8);
        List<double[]> order = new ArrayList<>();
        List<LivingEntity> cands = new ArrayList<>();
        for (Entity e : w.getNearbyEntities(sweep, x -> Combat.valid(owner, x))) {
            if (!(e instanceof LivingEntity le) || hit.contains(le.getUniqueId())) continue;
            RayTraceResult rr = le.getBoundingBox().clone().expand(radius).rayTrace(start, dir, seg);
            if (rr == null) continue;
            order.add(new double[]{cands.size(), rr.getHitPosition().distance(start)});
            cands.add(le);
        }
        order.sort((a, b) -> Double.compare(a[1], b[1]));
        boolean stopped = false;
        for (double[] o : order) {
            LivingEntity le = cands.get((int) o[0]);
            hit.add(le.getUniqueId());
            Location at = pos.clone().add(dir.clone().multiply(o[1]));
            onEntity.accept(at, le);
            if (pierce-- <= 0) { seg = o[1]; end = at; stopped = true; break; }
        }

        // trail along the swept segment
        for (double t = 0; t <= seg; t += 0.55) trail.accept(pos.clone().add(dir.clone().multiply(t)));
        pos = end;
        traveled += seg;

        if (stopped) { finish(); return true; }
        if (br != null) {
            if (bounce > 0) {
                Vector n = br.getHitBlockFace() == null ? dir.clone().multiply(-1) : br.getHitBlockFace().getDirection();
                vel = vel.clone().subtract(n.clone().multiply(2 * vel.dot(n)));
                pos = pos.clone().add(n.multiply(0.06));
                bounce--;
                onBlock.accept(pos.clone());
                return false;
            }
            onBlock.accept(pos.clone());
            finish();
            return true;
        }
        if (traveled >= range) { finish(); return true; }
        return false;
    }
}
