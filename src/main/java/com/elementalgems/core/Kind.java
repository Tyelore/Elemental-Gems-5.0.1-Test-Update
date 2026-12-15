package com.elementalgems.core;

public enum Kind {
    MOBILITY("Mobility"), ASSAULT("Assault"), CONTROL("Control"), DEFENSE("Defense"), SUPPORT("Support"),
    ZONE("Zone"), TRANSFORM("Transformation"), SUMMON("Summon"), CATACLYSM("Cataclysm");

    public final String label;
    Kind(String label) { this.label = label; }
}
