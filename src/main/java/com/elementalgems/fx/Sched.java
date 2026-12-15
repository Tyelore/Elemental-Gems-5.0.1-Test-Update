package com.elementalgems.fx;

import com.elementalgems.ElementalGemsPlugin;
import com.elementalgems.core.AbilityScope;
import org.bukkit.Bukkit;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.function.IntPredicate;
import java.util.logging.Level;

/** Tiny scheduling helpers so ability scripts read like timelines. */
public final class Sched {
    private Sched() { }

    public static BukkitTask later(long delayTicks, Runnable task) {
        final AbilityScope.Scope scope = AbilityScope.current();
        return Bukkit.getScheduler().runTaskLater(ElementalGemsPlugin.get(), () -> AbilityScope.run(scope, () -> safe(task)), Math.max(1L, delayTicks));
    }

    /** Runs body(i) for i = 0..times-1, one call every {@code period} ticks. Return false to stop early. */
    public static BukkitTask loop(long period, int times, IntPredicate body) {
        return loop(period, times, body, null);
    }

    public static BukkitTask loop(long period, int times, IntPredicate body, Runnable onEnd) {
        final AbilityScope.Scope scope = AbilityScope.current();
        return new BukkitRunnable() {
            int i = 0;
            @Override public void run() {
                AbilityScope.Scope prev = AbilityScope.enter(scope);
                try {
                    boolean keep;
                    try { keep = i < times && body.test(i++); }
                    catch (Throwable t) { keep = false; log(t); }
                    if (!keep) {
                        cancel();
                        if (onEnd != null) safe(onEnd);
                    }
                } finally {
                    AbilityScope.restore(prev);
                }
            }
        }.runTaskTimer(ElementalGemsPlugin.get(), 0L, Math.max(1L, period));
    }

    public static void safe(Runnable r) {
        try { r.run(); } catch (Throwable t) { log(t); }
    }

    private static void log(Throwable t) {
        ElementalGemsPlugin.get().getLogger().log(Level.WARNING, "Ability script error: " + t, t);
    }
}
