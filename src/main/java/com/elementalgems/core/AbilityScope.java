package com.elementalgems.core;

/**
 * Tracks which ability is currently "running" so that damage and duration settings from the config GUI
 * apply to everything that ability does, including delayed and repeating effects.
 * {@link com.elementalgems.fx.Sched} carries the scope into every task scheduled while it is active.
 */
public final class AbilityScope {
    private AbilityScope() { }

    public record Scope(String gem, int slot) { }

    private static final ThreadLocal<Scope> CURRENT = new ThreadLocal<>();

    public static Scope current() { return CURRENT.get(); }

    /** Makes {@code s} the active scope and returns the previous one so it can be restored. */
    public static Scope enter(Scope s) {
        Scope prev = CURRENT.get();
        if (s == null) CURRENT.remove(); else CURRENT.set(s);
        return prev;
    }

    public static void restore(Scope prev) {
        if (prev == null) CURRENT.remove(); else CURRENT.set(prev);
    }

    public static void run(Scope s, Runnable r) {
        Scope prev = enter(s);
        try { r.run(); } finally { restore(prev); }
    }

    /** Runs {@code r} with no ability scope (used so passives that fire during a hit are never scaled). */
    public static void unscoped(Runnable r) { run(null, r); }

    /** Damage multiplier of the running ability (1.0 outside abilities). */
    public static double damage() {
        Scope s = CURRENT.get();
        return s == null ? 1.0 : GemConfig.damage(s.gem(), s.slot());
    }

    /** Duration multiplier of the running ability (1.0 outside abilities). */
    public static double durationFactor() {
        Scope s = CURRENT.get();
        return s == null ? 1.0 : GemConfig.duration(s.gem(), s.slot());
    }

    /** Scales a tick count by the running ability's duration setting. */
    public static int dur(int ticks) {
        double f = durationFactor();
        if (f == 1.0 || ticks <= 0) return ticks;
        return Math.max(1, (int) Math.round(ticks * f));
    }
}
