package com.elementalgems.core;

/** The persistent facts about one gem item. */
public record GemState(String id, int tier, int pristine, String token) {
    public boolean broken() { return pristine <= -3; }
    public GemState withTier(int t) { return new GemState(id, t, pristine, token); }
    public GemState withPristine(int p) { return new GemState(id, tier, p, token); }
}
