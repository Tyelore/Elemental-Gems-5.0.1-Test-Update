package com.elementalgems.fx;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Short-lived display entities for signature visuals. Everything is non-persistent and tracked for cleanup. */
public final class Disp {
    private Disp() { }

    private static final Set<Display> LIVE = ConcurrentHashMap.newKeySet();
    public static final String TAG = "eg_fx";

    private static Quaternionf yaw(float deg) { return new Quaternionf().rotateY((float) Math.toRadians(-deg)); }

    private static Transformation centred(float sx, float sy, float sz, Quaternionf q, boolean bottom) {
        Vector3f t = new Vector3f(sx / 2f, bottom ? 0f : sy / 2f, sz / 2f);
        if (bottom) t.set(sx / 2f, 0f, sz / 2f);
        t.rotate(q).negate();
        return new Transformation(t, q, new Vector3f(sx, sy, sz), new Quaternionf());
    }

    /** Block display whose centre (or bottom centre) sits on {@code at}. */
    public static BlockDisplay block(Location at, Material m, float sx, float sy, float sz, float yawDeg, int life, boolean bottomAnchored, boolean glow) {
        World w = at.getWorld();
        if (w == null) return null;
        BlockDisplay d = w.spawn(at, BlockDisplay.class, e -> {
            e.setBlock(m.createBlockData());
            e.setTransformation(centred(sx, sy, sz, yaw(yawDeg), bottomAnchored));
            e.setPersistent(false);
            e.addScoreboardTag(TAG);
            e.setViewRange(1.2f);
            if (glow) e.setBrightness(new Display.Brightness(15, 15));
        });
        track(d, life);
        return d;
    }

    public static BlockDisplay block(Location at, Material m, float s, int life) { return block(at, m, s, s, s, 0f, life, false, false); }

    public static ItemDisplay item(Location at, ItemStack stack, float scale, float yawDeg, int life, boolean glow) {
        World w = at.getWorld();
        if (w == null) return null;
        ItemDisplay d = w.spawn(at, ItemDisplay.class, e -> {
            e.setItemStack(stack);
            e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            e.setTransformation(new Transformation(new Vector3f(), yaw(yawDeg), new Vector3f(scale, scale, scale), new Quaternionf()));
            e.setPersistent(false);
            e.addScoreboardTag(TAG);
            e.setViewRange(1.2f);
            if (glow) e.setBrightness(new Display.Brightness(15, 15));
        });
        track(d, life);
        return d;
    }

    /** Points a sword-style item icon (blade toward +X+Y in its sprite plane) along {@code dir}. */
    public static void aimItem(ItemDisplay d, Vector dir, float scale) {
        if (d == null || !d.isValid() || dir.lengthSquared() < 1e-6) return;
        Vector3f ref = new Vector3f(1f, 1f, 0f).normalize();
        Vector3f to = new Vector3f((float) dir.getX(), (float) dir.getY(), (float) dir.getZ()).normalize();
        Quaternionf q = new Quaternionf().rotationTo(ref, to);
        d.setInterpolationDelay(0);
        d.setInterpolationDuration(1);
        d.setTransformation(new Transformation(new Vector3f(), q, new Vector3f(scale, scale, scale), new Quaternionf()));
    }

    public static ItemDisplay item(Location at, Material m, float scale, int life) { return item(at, new ItemStack(m), scale, 0f, life, true); }

    private static void track(Display d, int life) {
        LIVE.add(d);
        if (life > 0) Sched.later(life, () -> kill(d));
    }

    public static void kill(Entity d) {
        if (d == null) return;
        if (d instanceof Display disp) LIVE.remove(disp);
        if (d.isValid()) d.remove();
    }

    /** Smoothly slides a display to a new position over {@code ticks}. */
    public static void glide(Display d, Location to, int ticks) {
        if (d == null || !d.isValid()) return;
        d.setTeleportDuration(Math.max(1, Math.min(59, ticks)));
        d.teleport(to);
    }

    /** Interpolates a block display to a new size and yaw (keeps its anchor mode). */
    public static void reshape(BlockDisplay d, float sx, float sy, float sz, float yawDeg, int ticks, boolean bottomAnchored) {
        if (d == null || !d.isValid()) return;
        d.setInterpolationDelay(0);
        d.setInterpolationDuration(Math.max(1, ticks));
        d.setTransformation(centred(sx, sy, sz, yaw(yawDeg), bottomAnchored));
    }

    public static void spin(Display d, float yawDeg, int ticks) {
        if (d == null || !d.isValid()) return;
        Transformation t = d.getTransformation();
        d.setInterpolationDelay(0);
        d.setInterpolationDuration(Math.max(1, ticks));
        d.setTransformation(new Transformation(t.getTranslation(), yaw(yawDeg), t.getScale(), t.getRightRotation()));
    }

    private static final Set<Entity> EXTRA = ConcurrentHashMap.newKeySet();

    /** Registers a non-display visual entity (e.g. a giant controlled Phantom) for guaranteed cleanup. */
    public static <T extends Entity> T track(T e) {
        e.addScoreboardTag(TAG);
        EXTRA.add(e);
        return e;
    }

    public static void untrack(Entity e) { EXTRA.remove(e); if (e != null && e.isValid()) e.remove(); }

    public static void killAll() {
        for (Display d : new ArrayList<>(LIVE)) if (d.isValid()) d.remove();
        LIVE.clear();
        for (Entity e : new ArrayList<>(EXTRA)) if (e.isValid()) e.remove();
        EXTRA.clear();
    }

    /** Removes orphans left behind by a crash (they are non-persistent, but be safe on reload). */
    public static void sweep() {
        for (World w : org.bukkit.Bukkit.getWorlds())
            for (Entity e : w.getEntities()) if (e.getScoreboardTags().contains(TAG)) e.remove();
    }
}
