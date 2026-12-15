package com.elementalgems.core;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Per-gem-token cooldown ledger (wall-clock milliseconds). Cooldowns follow the gem, not the player. */
public final class Cooldowns {
    private Cooldowns() { }

    private static final Map<String, Long> UNTIL = new HashMap<>();
    private static String key(UUID id, String token, int slot) { return id + ":" + token + ":" + slot; }

    public static long remaining(UUID id, String token, int slot) {
        return Math.max(0L, UNTIL.getOrDefault(key(id, token, slot), 0L) - System.currentTimeMillis());
    }

    public static void start(UUID id, String token, int slot, long millis) { UNTIL.put(key(id, token, slot), System.currentTimeMillis() + millis); }
    public static void clear(UUID id, String token, int slot) { UNTIL.remove(key(id, token, slot)); }

    /** Shaves a fraction of the cooldown that is still remaining. */
    public static void shave(UUID id, String token, int slot, double fraction) {
        String k = key(id, token, slot);
        Long u = UNTIL.get(k);
        if (u == null) return;
        long left = Math.max(0, u - System.currentTimeMillis());
        UNTIL.put(k, System.currentTimeMillis() + (long) (left * (1.0 - fraction)));
    }

    /** Adds time to every slot of this gem that is already cooling down. */
    public static void extend(UUID id, String token, long millis) {
        long now = System.currentTimeMillis();
        for (int s = 1; s <= 3; s++) {
            String k = key(id, token, s);
            Long u = UNTIL.get(k);
            if (u != null && u > now) UNTIL.put(k, u + millis);
        }
    }

    /** Drops entries that already expired. */
    public static void purge() {
        long now = System.currentTimeMillis();
        UNTIL.values().removeIf(v -> v < now);
    }

    public static void forget(UUID id) { UNTIL.keySet().removeIf(k -> k.startsWith(id.toString())); }
    public static void reset(UUID id, String token) { for (int s = 1; s <= 3; s++) clear(id, token, s); }
    public static void wipe() { UNTIL.clear(); }
}
