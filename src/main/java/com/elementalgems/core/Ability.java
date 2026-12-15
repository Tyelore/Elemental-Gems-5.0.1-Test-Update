package com.elementalgems.core;

import org.bukkit.Material;

public record Ability(String name, String symbol, Material icon, Kind kind, int cooldown, String desc, Cast cast) { }
