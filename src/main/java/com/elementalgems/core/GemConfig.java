package com.elementalgems.core;

import com.elementalgems.ElementalGemsPlugin;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.logging.Level;

/**
 * Per-gem and per-ability operator settings, stored in plugins/ElementGems/gems.yml.
 * Only values that differ from the built-in defaults are written. Every change is saved immediately
 * and is read live by the casting code, so no restart or reload is ever needed.
 */
public final class GemConfig {
    private GemConfig() { }

    public static final int COOLDOWN_MIN = 1, COOLDOWN_MAX = 3600;
    public static final int DAMAGE_MIN = 0, DAMAGE_MAX = 500, DAMAGE_DEFAULT = 100;
    public static final int DURATION_MIN = 10, DURATION_MAX = 500, DURATION_DEFAULT = 100;

    private static YamlConfiguration yaml = new YamlConfiguration();
    private static File file;

    // ------------------------------------------------------------------------------ storage
    public static void load() {
        ElementalGemsPlugin pl = ElementalGemsPlugin.get();
        pl.getDataFolder().mkdirs();
        file = new File(pl.getDataFolder(), "gems.yml");
        yaml = file.exists() ? YamlConfiguration.loadConfiguration(file) : new YamlConfiguration();
    }

    public static void save() {
        if (file == null) return;
        try { yaml.save(file); }
        catch (IOException ex) { ElementalGemsPlugin.get().getLogger().log(Level.WARNING, "Could not save gems.yml", ex); }
    }

    private static String gemPath(String id) { return "gems." + id; }
    private static String abPath(String id, int slot) { return "gems." + id + ".ability-" + slot; }

    /** Sets a value (or removes it when it equals the default) and tidies empty sections. */
    private static void put(String path, Object value, Object def) {
        yaml.set(path, value == null || value.equals(def) ? null : value);
        prune(path);
        save();
    }

    private static void prune(String path) {
        int dot = path.lastIndexOf('.');
        while (dot > 0) {
            String parent = path.substring(0, dot);
            ConfigurationSection sec = yaml.getConfigurationSection(parent);
            if (sec != null && sec.getKeys(false).isEmpty()) yaml.set(parent, null); else break;
            dot = parent.lastIndexOf('.');
        }
    }

    // ------------------------------------------------------------------------------ gem level
    public static boolean gemEnabled(String id) { return yaml.getBoolean(gemPath(id) + ".enabled", true); }
    public static void setGemEnabled(String id, boolean on) { put(gemPath(id) + ".enabled", on, true); }

    // ------------------------------------------------------------------------------ ability level
    public static boolean abilityEnabled(String id, int slot) { return yaml.getBoolean(abPath(id, slot) + ".enabled", true); }
    public static void setAbilityEnabled(String id, int slot, boolean on) { put(abPath(id, slot) + ".enabled", on, true); }

    /** Cooldown in seconds: the operator override, or the built-in value. */
    public static int cooldown(String id, int slot, int base) { return clamp(yaml.getInt(abPath(id, slot) + ".cooldown", base), COOLDOWN_MIN, COOLDOWN_MAX); }
    public static void setCooldown(String id, int slot, int seconds, int base) {
        int v = clamp(seconds, COOLDOWN_MIN, COOLDOWN_MAX);
        put(abPath(id, slot) + ".cooldown", v, base);
    }

    public static int damagePct(String id, int slot) { return clamp(yaml.getInt(abPath(id, slot) + ".damage", DAMAGE_DEFAULT), DAMAGE_MIN, DAMAGE_MAX); }
    public static void setDamagePct(String id, int slot, int pct) { put(abPath(id, slot) + ".damage", clamp(pct, DAMAGE_MIN, DAMAGE_MAX), DAMAGE_DEFAULT); }
    public static double damage(String id, int slot) { return damagePct(id, slot) / 100.0; }

    public static int durationPct(String id, int slot) { return clamp(yaml.getInt(abPath(id, slot) + ".duration", DURATION_DEFAULT), DURATION_MIN, DURATION_MAX); }
    public static void setDurationPct(String id, int slot, int pct) { put(abPath(id, slot) + ".duration", clamp(pct, DURATION_MIN, DURATION_MAX), DURATION_DEFAULT); }
    public static double duration(String id, int slot) { return durationPct(id, slot) / 100.0; }

    // ------------------------------------------------------------------------------ resets & queries
    public static boolean customised(String id) { return yaml.getConfigurationSection(gemPath(id)) != null; }
    public static boolean customised(String id, int slot) { return yaml.getConfigurationSection(abPath(id, slot)) != null; }

    /** How many individual settings of this gem differ from the defaults. */
    public static int changes(String id) {
        ConfigurationSection sec = yaml.getConfigurationSection(gemPath(id));
        return sec == null ? 0 : sec.getKeys(true).stream().filter(k -> !(sec.get(k) instanceof ConfigurationSection)).mapToInt(k -> 1).sum();
    }

    public static int totalChanges() {
        int n = 0;
        for (Gem g : Gems.all()) n += changes(g.id);
        return n;
    }

    public static void resetAbility(String id, int slot) { yaml.set(abPath(id, slot), null); prune(abPath(id, slot)); save(); }
    public static void resetGem(String id) { yaml.set(gemPath(id), null); prune(gemPath(id)); save(); }
    public static void resetAll() { yaml.set("gems", null); save(); }

    private static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }
}
