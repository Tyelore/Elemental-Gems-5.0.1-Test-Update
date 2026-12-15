package com.elementalgems.core;

import com.elementalgems.gems.ArcaneGems;
import com.elementalgems.gems.FoundryGems;
import com.elementalgems.gems.InfernoGems;
import com.elementalgems.gems.TempestGems;
import com.elementalgems.gems.TerraneGems;
import com.elementalgems.gems.UmbralGems;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The gem registry. Order here is the order gems appear in menus. */
public final class Gems {
    private Gems() { }

    private static final Map<String, Gem> BY_ID = new LinkedHashMap<>();

    public static void init() {
        BY_ID.clear();
        List<Gem> all = new ArrayList<>();
        all.addAll(TempestGems.all());
        all.addAll(TerraneGems.all());
        all.addAll(InfernoGems.all());
        all.addAll(ArcaneGems.all());
        all.addAll(UmbralGems.all());
        all.addAll(FoundryGems.all());
        // menu order: grouped by role, keeping the declaration order inside each role
        for (Role r : Role.values()) for (Gem g : all) if (g.role == r) BY_ID.put(g.id, g);
    }

    public static List<Gem> all() { return new ArrayList<>(BY_ID.values()); }
    public static Gem byId(String id) { return id == null ? null : BY_ID.get(id.toLowerCase(java.util.Locale.ROOT)); }

    public static List<Gem> byRole(Role r) {
        List<Gem> out = new ArrayList<>();
        for (Gem g : BY_ID.values()) if (g.role == r) out.add(g);
        return out;
    }
}
