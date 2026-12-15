package com.elementalgems.core;

import org.bukkit.Material;

public enum Role {
    SKIRMISHER("Skirmisher", 0x4FE3FF, Material.FEATHER, "Fast, evasive fighters who strike and vanish."),
    CONTROLLER("Controller", 0xB48CFF, Material.ENDER_EYE, "Bend the fight: lock, drag, silence and outplay."),
    ARTILLERY("Artillery", 0xFF9A3D, Material.FIRE_CHARGE, "Ranged destruction and area pressure."),
    VANGUARD("Vanguard", 0x7CFC9A, Material.SHIELD, "Frontline bruisers, tanks and sustain.");

    public final String label; public final int rgb; public final Material icon; public final String blurb;
    Role(String label, int rgb, Material icon, String blurb) { this.label = label; this.rgb = rgb; this.icon = icon; this.blurb = blurb; }
}
