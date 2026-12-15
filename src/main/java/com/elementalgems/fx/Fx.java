package com.elementalgems.fx;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;

/** Particle, sound and geometry toolkit. Every shape hands its points to a consumer so effects compose freely. */
public final class Fx {
    private Fx() { }

    private static double density = 1.0;
    public static void setDensity(double d) { density = Math.max(0.15, Math.min(3.0, d)); }
    private static int n(int count) { return Math.max(1, (int) Math.round(count * density)); }
    private static boolean skip() { return density < 1.0 && ThreadLocalRandom.current().nextDouble() > density; }
    public static double rnd() { return ThreadLocalRandom.current().nextDouble(); }
    public static double rnd(double min, double max) { return min + rnd() * (max - min); }

    public static Location at(Location base, double dx, double dy, double dz) { return base.clone().add(dx, dy, dz); }

    // ------------------------------------------------------------------ particles
    public static void spawn(Particle p, Location at, int count, double dx, double dy, double dz, double speed) {
        World w = at.getWorld();
        if (w == null || (count <= 1 && skip())) return;
        try { w.spawnParticle(p, at, count <= 1 ? count : n(count), dx, dy, dz, speed); } catch (RuntimeException ignored) { }
    }

    public static void dust(Location at, int rgb, float size) { dust(at, rgb, size, 1, 0); }

    public static void dust(Location at, int rgb, float size, int count, double spread) {
        World w = at.getWorld();
        if (w == null || (count <= 1 && skip())) return;
        try {
            w.spawnParticle(Particle.DUST, at, count <= 1 ? 1 : n(count), spread, spread, spread, 0,
                new Particle.DustOptions(Color.fromRGB(rgb & 0xFFFFFF), size));
        } catch (RuntimeException ignored) { }
    }

    public static void fade(Location at, int from, int to, float size) {
        World w = at.getWorld();
        if (w == null || skip()) return;
        try {
            w.spawnParticle(Particle.DUST_COLOR_TRANSITION, at, 1, 0, 0, 0, 0,
                new Particle.DustTransition(Color.fromRGB(from & 0xFFFFFF), Color.fromRGB(to & 0xFFFFFF), size));
        } catch (RuntimeException ignored) { }
    }

    public static void blocks(Location at, Material m, int count, double spread) {
        World w = at.getWorld();
        if (w == null) return;
        try { w.spawnParticle(Particle.BLOCK, at, n(count), spread, spread, spread, 0, m.createBlockData()); } catch (RuntimeException ignored) { }
    }

    public static void items(Location at, Material m, int count, double spread, double speed) {
        World w = at.getWorld();
        if (w == null) return;
        try { w.spawnParticle(Particle.ITEM, at, n(count), spread, spread, spread, speed, new ItemStack(m)); } catch (RuntimeException ignored) { }
    }

    public static void play(Location at, String key, float volume, float pitch) {
        World w = at.getWorld();
        if (w == null) return;
        w.playSound(at, key.contains(":") ? key : "minecraft:" + key, SoundCategory.PLAYERS, volume, pitch);
    }

    // ------------------------------------------------------------------ colour helpers
    public static int lerp(int a, int b, double t) {
        t = Math.max(0, Math.min(1, t));
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return (r << 16) | (g << 8) | bl;
    }

    public static int rainbow(double t) { return java.awt.Color.HSBtoRGB((float) (t - Math.floor(t)), 0.85f, 1f) & 0xFFFFFF; }

    // ------------------------------------------------------------------ geometry
    public static void ring(Location c, double r, int points, Consumer<Location> f) { ring(c, r, points, 0, f); }

    public static void ring(Location c, double r, int points, double phase, Consumer<Location> f) {
        for (int i = 0; i < points; i++) {
            double a = phase + Math.PI * 2 * i / points;
            f.accept(at(c, Math.cos(a) * r, 0, Math.sin(a) * r));
        }
    }

    /** Ring around an arbitrary axis (normal must be a unit vector). */
    public static void ring(Location c, Vector normal, double r, int points, double phase, Consumer<Location> f) {
        Vector[] b = basis(normal);
        for (int i = 0; i < points; i++) {
            double a = phase + Math.PI * 2 * i / points;
            Vector o = b[0].clone().multiply(Math.cos(a) * r).add(b[1].clone().multiply(Math.sin(a) * r));
            f.accept(c.clone().add(o));
        }
    }

    public static void disc(Location c, double r, int rings, int perRing, Consumer<Location> f) {
        for (int k = 1; k <= rings; k++) ring(c, r * k / rings, Math.max(6, perRing * k / rings), rnd() * 6.28, f);
    }

    public static void sphere(Location c, double r, int points, Consumer<Location> f) {
        double golden = Math.PI * (3 - Math.sqrt(5));
        for (int i = 0; i < points; i++) {
            double y = 1 - (i + 0.5) * 2 / points, rad = Math.sqrt(Math.max(0, 1 - y * y)), th = golden * i;
            f.accept(at(c, Math.cos(th) * rad * r, y * r, Math.sin(th) * rad * r));
        }
    }

    public static void line(Location a, Location b, double step, Consumer<Location> f) {
        if (a.getWorld() != b.getWorld()) return;
        Vector d = b.toVector().subtract(a.toVector());
        double len = d.length();
        if (len < 1e-4) { f.accept(a.clone()); return; }
        d.multiply(1.0 / len);
        for (double t = 0; t <= len; t += step) f.accept(a.clone().add(d.clone().multiply(t)));
    }

    public static void helix(Location base, Vector dir, double len, double radius, double turns, double phase, int points, Consumer<Location> f) {
        Vector d = dir.clone().normalize();
        Vector[] b = basis(d);
        for (int i = 0; i < points; i++) {
            double t = points <= 1 ? 0 : (double) i / (points - 1), a = phase + Math.PI * 2 * turns * t;
            Vector o = b[0].clone().multiply(Math.cos(a) * radius).add(b[1].clone().multiply(Math.sin(a) * radius));
            f.accept(base.clone().add(d.clone().multiply(len * t)).add(o));
        }
    }

    /** Horizontal fan arc centred on {@code fwd}, spanning fromDeg..toDeg relative to it. */
    public static void arc(Location c, Vector fwd, double r, double fromDeg, double toDeg, int points, Consumer<Location> f) {
        Vector flat = fwd.clone().setY(0);
        if (flat.lengthSquared() < 1e-6) flat = new Vector(0, 0, 1);
        flat.normalize();
        for (int i = 0; i < points; i++) {
            double t = points <= 1 ? 0 : (double) i / (points - 1);
            double deg = fromDeg + (toDeg - fromDeg) * t;
            f.accept(c.clone().add(flat.clone().rotateAroundY(Math.toRadians(deg)).multiply(r)));
        }
    }

    /** Jagged lightning polyline between two points. */
    public static void zap(Location a, Location b, int segments, double jag, Consumer<Location> f) {
        if (a.getWorld() != b.getWorld()) return;
        Location prev = a.clone();
        for (int i = 1; i <= segments; i++) {
            Location next = a.clone().add(b.toVector().subtract(a.toVector()).multiply((double) i / segments));
            if (i < segments) next.add(rnd(-jag, jag), rnd(-jag, jag), rnd(-jag, jag));
            line(prev, next, 0.3, f);
            prev = next;
        }
    }

    public static void column(Location base, double height, double step, Consumer<Location> f) {
        for (double y = 0; y <= height; y += step) f.accept(at(base, 0, y, 0));
    }

    /** Two unit vectors perpendicular to {@code n} and to each other. */
    public static Vector[] basis(Vector n) {
        Vector d = n.clone().normalize();
        Vector ref = Math.abs(d.getY()) > 0.95 ? new Vector(1, 0, 0) : new Vector(0, 1, 0);
        Vector u = d.clone().crossProduct(ref).normalize();
        Vector v = d.clone().crossProduct(u).normalize();
        return new Vector[]{u, v};
    }

    /** Snaps a location to the surface beneath it (scans a few blocks down, then up). */
    public static Location ground(Location l) {
        World w = l.getWorld();
        if (w == null) return l.clone();
        int x = l.getBlockX(), z = l.getBlockZ();
        int top = Math.min(w.getMaxHeight() - 2, l.getBlockY() + 3), bottom = Math.max(w.getMinHeight(), l.getBlockY() - 8);
        for (int y = top; y >= bottom; y--) {
            Block b = w.getBlockAt(x, y, z);
            if (!b.isPassable() && w.getBlockAt(x, y + 1, z).isPassable()) return new Location(w, l.getX(), y + 1.06, l.getZ());
        }
        return l.clone();
    }

    // ------------------------------------------------------------------ composite effects
    /** Terrain-hugging expanding ring with debris. */
    public static void shock(Location center, double maxRadius, int ticks, int rgb, Material debris) {
        Location c = ground(center);
        Sched.loop(1, ticks, i -> {
            double r = maxRadius * (i + 1) / ticks;
            ring(c, r, Math.max(14, (int) (r * 7)), q -> {
                Location g = ground(q);
                dust(g, rgb, 1.25f);
                if (rnd() < 0.18) blocks(g, debris, 2, 0.12);
            });
            return true;
        });
    }

    public static void burst(Location at, int rgb, double radius, int points) {
        sphere(at, radius, points, q -> {
            Vector v = q.toVector().subtract(at.toVector());
            if (at.getWorld() != null) try { at.getWorld().spawnParticle(Particle.DUST, at, 0, v.getX(), v.getY(), v.getZ(), 0.35, new Particle.DustOptions(Color.fromRGB(rgb & 0xFFFFFF), 1.3f)); } catch (RuntimeException ignored) { }
        });
    }

    public static void beam(Location a, Location b, int rgb, float size) { line(a, b, 0.35, q -> dust(q, rgb, size)); }
}
