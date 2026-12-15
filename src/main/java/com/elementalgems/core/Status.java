package com.elementalgems.core;

/** Custom status effects. None of these are potion effects: no icons, no bubbles, and each behaves differently. */
public enum Status {
    ROOT("Rooted", true, false, false, 1),
    STUN("Stunned", true, true, true, 1),
    SILENCE("Silenced", false, true, false, 1),
    FROZEN("Frozen", true, true, true, 1),
    STASIS("Time-Locked", true, true, true, 1),
    CHILL("Chilled", false, false, false, 1),
    BOG("Bogged", false, false, false, 1),
    GROUNDED("Grounded", false, false, false, 1),
    WEIGHTLESS("Weightless", false, false, false, 1),
    CRUSHED("Crushed", false, false, false, 1),
    TERROR("Terrified", false, true, false, 1),
    VERTIGO("Vertigo", false, false, false, 1),
    EXPOSED("Exposed", false, false, false, 1),
    VENOM("Venom", false, false, false, 5),
    BLEED("Bleeding", false, false, false, 5),
    ROT("Rot", false, false, false, 6),
    ANTIHEAL("Wounded", false, false, false, 1),
    ATROPHY("Atrophy", false, false, false, 6),
    MARK("Ember", false, false, false, 5),
    SCORCH("Scorched", false, false, false, 1);

    public final String label;
    public final boolean lockMove, lockCast, lockAttack;
    public final int maxStacks;

    Status(String label, boolean lockMove, boolean lockCast, boolean lockAttack, int maxStacks) {
        this.label = label; this.lockMove = lockMove; this.lockCast = lockCast; this.lockAttack = lockAttack; this.maxStacks = maxStacks;
    }
}
