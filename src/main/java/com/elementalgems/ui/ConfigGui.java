package com.elementalgems.ui;

import com.elementalgems.ElementalGemsPlugin;
import com.elementalgems.core.Ability;
import com.elementalgems.core.Gem;
import com.elementalgems.core.GemConfig;
import com.elementalgems.core.GemItems;
import com.elementalgems.core.Gems;
import com.elementalgems.core.Role;
import com.elementalgems.fx.Fx;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The operator settings screen behind /gems config.
 * Laid out like Minecraft's own options menu: a home screen of category buttons, a gem browser, one page per gem
 * and a page per global category. Every click saves instantly and takes effect immediately.
 *
 * Controls on every value:  left-click +   right-click -   shift = bigger step   Q = reset to default.
 */
public final class ConfigGui implements Listener {

    // ------------------------------------------------------------------------------ holder & actions
    @FunctionalInterface
    private interface Action { void run(Player p, ClickType click); }

    public static final class Holder implements InventoryHolder {
        final String page, arg;
        Inventory inv;
        final Map<Integer, Action> actions = new HashMap<>();
        Holder(String page, String arg) { this.page = page; this.arg = arg; }
        @Override public Inventory getInventory() { return inv; }
    }

    public static boolean isGui(Inventory inv) { return inv != null && inv.getHolder() instanceof Holder; }

    private static ElementalGemsPlugin pl() { return ElementalGemsPlugin.get(); }
    private static FileConfiguration cfg() { return pl().getConfig(); }
    public static boolean allowed(Player p) { return p.hasPermission("elementgems.admin") || p.isOp(); }

    // ------------------------------------------------------------------------------ entry points
    public static void openHome(Player p) { open(p, "home", null, 1.2f); }
    public static void openGems(Player p) { open(p, "gems", null, 1.3f); }
    public static void openGem(Player p, Gem g) { open(p, "gem", g.id, 1.4f); }

    private static void open(Player p, String page, String arg, float pitch) {
        Holder h = new Holder(page, arg);
        Inventory inv = Bukkit.createInventory(h, 54, titleFor(page, arg));
        h.inv = inv;
        build(h);
        p.openInventory(inv);
        click(p, pitch);
    }

    private static void refresh(Holder h) { build(h); }

    private static void build(Holder h) {
        h.actions.clear();
        switch (h.page) {
            case "home" -> home(h);
            case "gems" -> gemList(h);
            case "gem" -> gemPage(h);
            default -> settingsPage(h);
        }
    }

    private static Component titleFor(String page, String arg) {
        if (page.equals("gem")) {
            Gem g = Gems.byId(arg);
            if (g != null) return Txt.join(Txt.b(g.symbol + " ", g.rgb), Txt.grad(Txt.caps(g.name + " settings"), true, g.rgb, Fx.lerp(g.rgb, 0xFFFFFF, 0.5)));
        }
        String sub = switch (page) {
            case "home" -> "";
            case "gems" -> " › gems";
            case "combat" -> " › combat";
            case "effects" -> " › effects";
            case "controls" -> " › controls";
            case "world" -> " › world";
            case "economy" -> " › economy";
            default -> "";
        };
        return Txt.grad(Txt.caps("gem settings" + sub), true, 0x9B8CFF, 0x5CE1E6);
    }

    // ------------------------------------------------------------------------------ item helpers
    private static ItemStack item(Material m, Component name, List<Component> lore, boolean glow) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        meta.displayName(name);
        if (lore != null) meta.lore(lore);
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ADDITIONAL_TOOLTIP, ItemFlag.HIDE_ENCHANTS);
        if (glow) meta.setEnchantmentGlintOverride(true);
        it.setItemMeta(meta);
        return it;
    }

    private static ItemStack item(Material m, Component name, List<Component> lore) { return item(m, name, lore, false); }

    private static ItemStack pane(Material m) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        meta.displayName(Component.text(" "));
        meta.setHideTooltip(true);
        it.setItemMeta(meta);
        return it;
    }

    private static void frame(Inventory inv) {
        ItemStack dark = pane(Material.BLACK_STAINED_GLASS_PANE), mid = pane(Material.GRAY_STAINED_GLASS_PANE);
        int rows = inv.getSize() / 9;
        for (int i = 0; i < inv.getSize(); i++) {
            int row = i / 9, col = i % 9;
            inv.setItem(i, row == 0 || row == rows - 1 || col == 0 || col == 8 ? dark : mid);
        }
    }

    private static void put(Holder h, int slot, ItemStack it, Action a) {
        h.inv.setItem(slot, it);
        if (a != null) h.actions.put(slot, a); else h.actions.remove(slot);
    }

    /** A Minecraft-style wide button: three slots that all react to the click. */
    private static void wide(Holder h, int row, int col, Material icon, Component name, List<Component> lore, Material edge, boolean glow, Action a) {
        int base = row * 9 + col;
        put(h, base, pane(edge), a);
        put(h, base + 1, item(icon, name, lore, glow), a);
        put(h, base + 2, pane(edge), a);
    }

    private static void click(Player p, float pitch) { Fx.play(p.getLocation(), "ui.button.click", 0.7f, pitch); }

    private static void saved(Player p) {
        p.sendActionBar(Txt.join(Txt.b("✔ ", Txt.GOOD), Txt.t("Saved", Txt.GOOD), Txt.t("  ·  applied instantly", Txt.DIM)));
        click(p, 1.5f);
    }

    private static Material roleGlass(Role r) {
        return switch (r) { case SKIRMISHER -> Material.CYAN_STAINED_GLASS_PANE; case CONTROLLER -> Material.PURPLE_STAINED_GLASS_PANE; case ARTILLERY -> Material.ORANGE_STAINED_GLASS_PANE; case VANGUARD -> Material.LIME_STAINED_GLASS_PANE; };
    }

    private static Component hint(String key, String what) { return Txt.join(Txt.b(key, Txt.ACCENT), Txt.t("  " + what, Txt.DIM)); }

    private static void footer(Holder h, String backPage) {
        put(h, 45, item(Material.ARROW, Txt.b("◀  Back", Txt.ACCENT), null), (p, t) -> {
            if (backPage.equals("gems")) openGems(p); else openHome(p);
        });
        put(h, 49, item(Material.LIME_CONCRETE, Txt.b("Done", Txt.GOOD), List.of(Txt.t("Close the settings.", Txt.MUTED), Txt.t("Everything is already saved.", Txt.DIM))), (p, t) -> p.closeInventory());
    }

    private static boolean isReset(ClickType t) { return t == ClickType.DROP || t == ClickType.CONTROL_DROP || t == ClickType.MIDDLE; }

    private static int stepValue(ClickType t, int cur, int def, int min, int max, int step, int big) {
        if (isReset(t)) return def;
        int dir = t.isLeftClick() ? 1 : t.isRightClick() ? -1 : 0;
        if (dir == 0) return cur;
        return Math.max(min, Math.min(max, cur + dir * (t.isShiftClick() ? big : step)));
    }

    // ------------------------------------------------------------------------------ HOME
    private record Cat(String page, String label, Material icon, int rgb, String blurb, Material edge) { }

    private static final List<Cat> CATS = List.of(
        new Cat("gems", "Gems…", Material.AMETHYST_SHARD, 0xC77DFF, "Enable, cooldown, damage and duration for every gem and ability.", Material.PURPLE_STAINED_GLASS_PANE),
        new Cat("combat", "Combat…", Material.IRON_SWORD, 0xFF6B6B, "Global damage and cooldown scaling, cast spam protection.", Material.RED_STAINED_GLASS_PANE),
        new Cat("effects", "Effects…", Material.BLAZE_POWDER, 0xFF9A3D, "Particle density and the awakened halo.", Material.ORANGE_STAINED_GLASS_PANE),
        new Cat("controls", "Controls…", Material.LEVER, 0x5CE1E6, "Hotkeys and how long Shift primes the ultimate.", Material.CYAN_STAINED_GLASS_PANE),
        new Cat("world", "World…", Material.GRASS_BLOCK, 0x7CFC9A, "Temporary terrain and protection-plugin behaviour.", Material.LIME_STAINED_GLASS_PANE),
        new Cat("economy", "Economy & Limits…", Material.EMERALD, 0xFFD166, "Gem limit per player and Elemental Trader prices.", Material.YELLOW_STAINED_GLASS_PANE));

    private static void home(Holder h) {
        frame(h.inv);
        int changes = GemConfig.totalChanges();
        List<Component> head = new ArrayList<>();
        head.add(Txt.t("Operator configuration", Txt.MUTED));
        head.add(Txt.t("Every change saves instantly. No restart.", Txt.DIM));
        head.add(Component.empty());
        head.add(changes == 0 ? Txt.t("All gems use their default values.", Txt.DIM) : Txt.join(Txt.b(changes + "", Txt.GOLD), Txt.t(changes == 1 ? " gem value customised" : " gem values customised", Txt.MUTED)));
        put(h, 4, item(Material.NETHER_STAR, Txt.grad("✦ " + Txt.caps("gem settings"), true, 0x9B8CFF, 0x5CE1E6), head, changes > 0), null);
        for (int i = 0; i < CATS.size(); i++) {
            Cat c = CATS.get(i);
            int row = 1 + i / 2, col = i % 2 == 0 ? 1 : 5;
            List<Component> lore = new ArrayList<>(Txt.lore(c.blurb(), 30, Txt.MUTED));
            lore.add(Component.empty());
            lore.add(Txt.t("▸ Click to open", Txt.DIM));
            wide(h, row, col, c.icon(), Txt.b(c.label(), c.rgb()), lore, c.edge(), false, (p, t) -> open(p, c.page(), null, 1.3f));
        }
        put(h, 31, item(Material.WRITABLE_BOOK, Txt.b("How to edit", Txt.ACCENT), List.of(
            hint("Left-click", "increase / toggle"), hint("Right-click", "decrease"), hint("Shift-click", "bigger steps"), hint("Q", "reset to default"))), null);
        put(h, 45, item(Material.TNT, Txt.b("Reset all gem settings", Txt.BAD), List.of(
            Txt.t("Restores every gem and ability to its", Txt.MUTED), Txt.t("built-in cooldown, damage and duration.", Txt.MUTED), Component.empty(), Txt.t("Shift-click to confirm", Txt.DIM))), (p, t) -> {
            if (!t.isShiftClick()) { p.sendActionBar(Txt.t("Shift-click to reset every gem", Txt.WARN)); return; }
            GemConfig.resetAll();
            saved(p);
            refresh(h);
        });
        wide(h, 5, 3, Material.LIME_CONCRETE, Txt.b("Done", Txt.GOOD), List.of(Txt.t("Close the settings.", Txt.MUTED), Txt.t("Everything is already saved.", Txt.DIM)), Material.LIME_STAINED_GLASS_PANE, false, (p, t) -> p.closeInventory());
    }

    // ------------------------------------------------------------------------------ GEM BROWSER
    private static void gemList(Holder h) {
        frame(h.inv);
        put(h, 4, item(Material.AMETHYST_SHARD, Txt.grad("✦ " + Txt.caps("choose a gem"), true, 0x9B8CFF, 0x5CE1E6), List.of(Txt.t("Pick a gem to configure its abilities.", Txt.MUTED), Txt.t("Highlighted gems have custom values.", Txt.DIM))), null);
        int[] rows = {9, 18, 27, 36};
        Role[] roles = Role.values();
        for (int r = 0; r < roles.length; r++) {
            Role role = roles[r];
            put(h, rows[r], item(role.icon, Txt.b(role.label.toUpperCase(Locale.ROOT), role.rgb), Txt.lore(role.blurb, 30, Txt.MUTED)), null);
            put(h, rows[r] + 1, pane(roleGlass(role)), null);
            List<Gem> gems = Gems.byRole(role);
            for (int i = 0; i < gems.size() && i < 6; i++) {
                Gem g = gems.get(i);
                int n = GemConfig.changes(g.id);
                boolean on = GemConfig.gemEnabled(g.id);
                List<Component> lore = new ArrayList<>();
                lore.add(on ? Txt.b("● Enabled", Txt.GOOD) : Txt.b("○ Disabled", Txt.BAD));
                lore.add(n == 0 ? Txt.t("Default values", Txt.DIM) : Txt.join(Txt.b(n + "", Txt.GOLD), Txt.t(n == 1 ? " custom value" : " custom values", Txt.MUTED)));
                lore.add(Component.empty());
                lore.add(Txt.t("▸ Click to configure", Txt.DIM));
                ItemStack icon = GemItems.icon(g, 3, 3, Txt.join(Txt.b(g.symbol + " ", g.rgb), Txt.b(g.name, on ? g.rgb : Txt.DIM)), lore);
                put(h, rows[r] + 2 + i, icon, (p, t) -> openGem(p, g));
            }
        }
        footer(h, "home");
    }

    // ------------------------------------------------------------------------------ GEM PAGE
    private static ItemStack valueItem(Material m, String label, int rgb, String value, boolean modified, String defText, double frac, String step, String big, String note) {
        List<Component> lore = new ArrayList<>();
        lore.add(Txt.join(Txt.t(Txt.bar(frac, 14) + "  ", rgb), Txt.b(value, modified ? Txt.GOLD : Txt.WHITE)));
        if (note != null) for (String l : Txt.wrap(note, 34)) lore.add(Txt.t(l, Txt.MUTED));
        lore.add(Component.empty());
        lore.add(modified ? Txt.join(Txt.b("★ Modified", Txt.GOLD), Txt.t("   default " + defText, Txt.DIM)) : Txt.t("Default value", Txt.DIM));
        lore.add(Component.empty());
        lore.add(hint("Left-click", "+" + step));
        lore.add(hint("Right-click", "−" + step));
        lore.add(hint("Shift-click", "±" + big));
        lore.add(hint("Q", "reset"));
        return item(m, Txt.b(label, rgb), lore, modified);
    }

    private static ItemStack toggleItem(boolean on, String label, String note) {
        List<Component> lore = new ArrayList<>();
        for (String l : Txt.wrap(note, 34)) lore.add(Txt.t(l, Txt.MUTED));
        lore.add(Component.empty());
        lore.add(Txt.t("▸ Click to toggle", Txt.DIM));
        return item(on ? Material.LIME_CONCRETE : Material.RED_CONCRETE, Txt.b(label + ": " + (on ? "ON" : "OFF"), on ? Txt.GOOD : Txt.BAD), lore);
    }

    private static void gemPage(Holder h) {
        Gem g = Gems.byId(h.arg);
        if (g == null) { frame(h.inv); footer(h, "gems"); return; }
        frame(h.inv);
        boolean gemOn = GemConfig.gemEnabled(g.id);
        List<Component> head = new ArrayList<>();
        head.add(Txt.join(Txt.t(g.role.label, g.role.rgb), Txt.t("  ·  " + GemConfig.changes(g.id) + " custom value(s)", Txt.DIM)));
        head.add(Component.empty());
        for (String l : Txt.wrap(g.flavor, 34)) head.add(Txt.t(l, Txt.MUTED));
        put(h, 4, GemItems.icon(g, 3, 3, Txt.join(Txt.b(g.symbol + "  ", g.rgb), Txt.grad(g.name.toUpperCase(Locale.ROOT) + " GEM", true, g.rgb, Fx.lerp(g.rgb, 0xFFFFFF, 0.5))), head), null);

        put(h, 11, toggleItem(gemOn, "Gem enabled", "A disabled gem cannot be channelled: no passive and no abilities."), (p, t) -> {
            GemConfig.setGemEnabled(g.id, !GemConfig.gemEnabled(g.id));
            saved(p);
            refresh(h);
        });
        List<Component> pl = new ArrayList<>();
        pl.add(Txt.t("Passive · always on", Txt.DIM));
        pl.add(Component.empty());
        for (String l : Txt.wrap(g.passive.desc(), 34)) pl.add(Txt.t(l, Txt.MUTED));
        pl.add(Component.empty());
        pl.add(Txt.t("Follows the Gem enabled switch.", Txt.DIM));
        put(h, 13, item(g.icon, Txt.join(Txt.t("✦ ", g.rgb), Txt.b(g.passive.name(), g.rgb)), pl), null);
        put(h, 15, item(Material.TNT, Txt.b("Reset this gem", Txt.BAD), List.of(Txt.t("Restores all of this gem's abilities", Txt.MUTED), Txt.t("to their default values.", Txt.MUTED), Component.empty(), Txt.t("Shift-click to confirm", Txt.DIM))), (p, t) -> {
            if (!t.isShiftClick()) { p.sendActionBar(Txt.t("Shift-click to reset " + g.name, Txt.WARN)); return; }
            GemConfig.resetGem(g.id);
            saved(p);
            refresh(h);
        });

        int[] rowBase = {18, 27, 36};
        for (int s = 1; s <= 3; s++) {
            final int slot = s;
            final int base = rowBase[s - 1];
            Ability a = g.ability(s);
            boolean on = GemConfig.abilityEnabled(g.id, s);

            List<Component> info = new ArrayList<>();
            info.add(Txt.join(Txt.t(a.kind().label, Txt.ACCENT), Txt.t(on ? "" : "  ·  disabled", Txt.BAD)));
            info.add(Component.empty());
            for (String l : Txt.wrap(a.desc(), 34)) info.add(Txt.t(l, Txt.MUTED));
            put(h, base + 1, item(on ? a.icon() : Material.GRAY_DYE, Txt.join(Txt.b(Txt.roman(s) + "  ", on ? g.rgb : Txt.DIM), Txt.b(a.name(), on ? 0xFFFFFF : Txt.DIM)), info), null);

            put(h, base + 2, toggleItem(on, "Ability " + Txt.roman(s), s == 1 ? "Ability Ⅰ  (F)" : s == 2 ? "Ability Ⅱ  (Shift + F)" : "Ultimate  (hold Shift, then F)"), (p, t) -> {
                GemConfig.setAbilityEnabled(g.id, slot, !GemConfig.abilityEnabled(g.id, slot));
                saved(p);
                refresh(h);
            });
            put(h, base + 3, pane(roleGlass(g.role)), null);

            int baseCd = a.cooldown();
            int cd = GemConfig.cooldown(g.id, s, baseCd);
            put(h, base + 4, valueItem(Material.CLOCK, "Cooldown", Txt.WARN, cd + "s", cd != baseCd, baseCd + "s", Math.min(1.0, cd / (double) Math.max(60, baseCd * 3)), "1s", "10s",
                "Base cooldown. Pristine grade and the global multiplier still apply."), (p, t) -> {
                GemConfig.setCooldown(g.id, slot, stepValue(t, GemConfig.cooldown(g.id, slot, baseCd), baseCd, GemConfig.COOLDOWN_MIN, GemConfig.COOLDOWN_MAX, 1, 10), baseCd);
                saved(p);
                refresh(h);
            });

            int dmg = GemConfig.damagePct(g.id, s);
            put(h, base + 5, valueItem(Material.IRON_SWORD, "Damage", Txt.BAD, dmg + "%", dmg != GemConfig.DAMAGE_DEFAULT, GemConfig.DAMAGE_DEFAULT + "%", dmg / (double) GemConfig.DAMAGE_MAX, "5%", "25%",
                "Scales all damage this ability deals, including damage over time and summon strikes. 0% = harmless."), (p, t) -> {
                GemConfig.setDamagePct(g.id, slot, stepValue(t, GemConfig.damagePct(g.id, slot), GemConfig.DAMAGE_DEFAULT, GemConfig.DAMAGE_MIN, GemConfig.DAMAGE_MAX, 5, 25));
                saved(p);
                refresh(h);
            });

            int dur = GemConfig.durationPct(g.id, s);
            put(h, base + 6, valueItem(Material.REPEATER, "Duration", Txt.ACCENT, dur + "%", dur != GemConfig.DURATION_DEFAULT, GemConfig.DURATION_DEFAULT + "%", dur / (double) GemConfig.DURATION_MAX, "5%", "25%",
                "Scales status effects, buffs, summons and the main timer of this ability."), (p, t) -> {
                GemConfig.setDurationPct(g.id, slot, stepValue(t, GemConfig.durationPct(g.id, slot), GemConfig.DURATION_DEFAULT, GemConfig.DURATION_MIN, GemConfig.DURATION_MAX, 5, 25));
                saved(p);
                refresh(h);
            });

            boolean custom = GemConfig.customised(g.id, s);
            put(h, base + 7, custom
                ? item(Material.REDSTONE, Txt.b("Reset", Txt.BAD), List.of(Txt.t("Back to default values for", Txt.MUTED), Txt.t(a.name() + ".", Txt.MUTED)))
                : item(Material.GRAY_DYE, Txt.t("Default", Txt.DIM), List.of(Txt.t("Nothing to reset.", Txt.DIM))),
                custom ? (p, t) -> { GemConfig.resetAbility(g.id, slot); saved(p); refresh(h); } : null);
        }

        List<Gem> all = Gems.all();
        int idx = all.indexOf(g);
        footer(h, "gems");
        put(h, 47, item(Material.SPECTRAL_ARROW, Txt.t("◀  Previous gem", Txt.MUTED), null), (p, t) -> openGem(p, all.get((idx + all.size() - 1) % all.size())));
        put(h, 51, item(Material.SPECTRAL_ARROW, Txt.t("Next gem  ▶", Txt.MUTED), null), (p, t) -> openGem(p, all.get((idx + 1) % all.size())));
    }

    // ------------------------------------------------------------------------------ GLOBAL SETTINGS PAGES
    private static final class Setting {
        final String path, label, desc, unit;
        final Material icon;
        final int kind;          // 0 number, 1 toggle, 2 cycle
        double min, max, step, big, defNum;
        boolean integer, defBool;
        String defStr;
        String[] options;
        Runnable after;

        Setting(String path, String label, Material icon, String desc, String unit, int kind) {
            this.path = path; this.label = label; this.icon = icon; this.desc = desc; this.unit = unit; this.kind = kind;
        }

        static Setting num(String path, String label, Material icon, double min, double max, double step, double big, double def, boolean integer, String unit, String desc) {
            Setting s = new Setting(path, label, icon, desc, unit, 0);
            s.min = min; s.max = max; s.step = step; s.big = big; s.defNum = def; s.integer = integer;
            return s;
        }

        static Setting bool(String path, String label, String desc, boolean def) {
            Setting s = new Setting(path, label, Material.LEVER, desc, "", 1);
            s.defBool = def;
            return s;
        }

        static Setting cycle(String path, String label, Material icon, String desc, String def, String... options) {
            Setting s = new Setting(path, label, icon, desc, "", 2);
            s.defStr = def; s.options = options;
            return s;
        }

        Setting then(Runnable r) { this.after = r; return this; }

        double number() { return integer ? cfg().getInt(path, (int) defNum) : cfg().getDouble(path, defNum); }
        boolean flag() { return cfg().getBoolean(path, defBool); }
        String choice() { return cfg().getString(path, defStr).toUpperCase(Locale.ROOT); }

        boolean modified() {
            return switch (kind) {
                case 0 -> Math.abs(number() - defNum) > 1e-9;
                case 1 -> flag() != defBool;
                default -> !choice().equals(defStr);
            };
        }

        String show(double v) {
            String n = integer ? String.valueOf(Math.round(v)) : trim(String.format(Locale.ROOT, "%.2f", v));
            return n + unit;
        }

        void store(double v) {
            if (integer) cfg().set(path, (int) Math.round(v)); else cfg().set(path, Math.round(v * 100.0) / 100.0);
        }

        void reset() {
            switch (kind) {
                case 0 -> store(defNum);
                case 1 -> cfg().set(path, defBool);
                default -> cfg().set(path, defStr);
            }
        }
    }

    private static String trim(String x) {
        if (!x.contains(".")) return x;
        x = x.replaceAll("0+$", "");
        return x.endsWith(".") ? x + "0" : x;
    }

    private static List<Setting> settingsFor(String page) {
        return switch (page) {
            case "combat" -> List.of(
                Setting.num("combat.damage-multiplier", "Damage multiplier", Material.IRON_SWORD, 0.1, 5.0, 0.05, 0.25, 1.0, false, "×", "Scales every point of ability damage on the whole server."),
                Setting.num("combat.cooldown-multiplier", "Cooldown multiplier", Material.CLOCK, 0.1, 5.0, 0.05, 0.25, 1.0, false, "×", "Scales every ability cooldown. 0.5 = twice as fast, 2.0 = twice as slow."),
                Setting.num("combat.global-cooldown-milliseconds", "Cast delay", Material.REPEATER, 0, 5000, 50, 250, 900, true, " ms", "Minimum gap between any two casts by the same player."),
                Setting.bool("combat.affect-passive-mobs", "Hurt passive mobs", "When on, abilities can also hurt animals and villagers. Hostile mobs and players are always valid.", false));
            case "effects" -> List.of(
                Setting.num("fx.density", "Particle density", Material.BLAZE_POWDER, 0.1, 2.0, 0.05, 0.25, 1.0, false, "×", "Lower this if a busy server lags during ultimates.").then(() -> Fx.setDensity(cfg().getDouble("fx.density", 1.0))),
                Setting.cycle("fx.awakened-halo", "Awakened halo", Material.END_ROD, "What crowns the head of a Tier Ⅲ gem.", "BOTH", "BOTH", "DISPLAY", "PARTICLES", "OFF"));
            case "controls" -> List.of(
                Setting.bool("controls.hotkeys", "Hotkeys", "Server-wide switch for F / Shift+F casting. Players can still turn them off for themselves.", true),
                Setting.num("controls.ultimate-prime-ticks", "Ultimate prime time", Material.CLOCK, 5, 100, 1, 5, 25, true, " ticks", "How long Shift must be held before F fires the ultimate. 20 ticks = 1 second."));
            case "world" -> List.of(
                Setting.bool("terrain-effects.enabled", "Terrain effects", "The few abilities that place temporary blocks. Everything restores itself. Off makes them purely visual.", true),
                Setting.bool("terrain-effects.fail-closed-on-unknown-protection-plugin", "Fail-closed protection", "Refuse to edit terrain when a claim plugin that ElementGems cannot query is installed.", true));
            case "economy" -> List.of(
                Setting.num("default-gem-limit", "Gems per player", Material.AMETHYST_SHARD, 1, 9, 1, 1, 1, true, "", "How many gems a player may carry at once."),
                Setting.num("trader.energy-price", "Energy Bottle price", Material.EXPERIENCE_BOTTLE, 1, 640, 1, 8, 12, true, " emeralds", "Price at the Elemental Trader."),
                Setting.num("trader.repair-price", "Repair Kit price", Material.IRON_INGOT, 1, 640, 1, 8, 24, true, " emeralds", "Price at the Elemental Trader."),
                Setting.num("trader.restoration-price", "Restoration Core price", Material.NETHER_STAR, 1, 640, 1, 8, 48, true, " emeralds", "Price at the Elemental Trader."));
            default -> List.of();
        };
    }

    private static final int[][] POS = {{}, {22}, {21, 23}, {20, 22, 24}, {19, 21, 23, 25}};

    private static void settingsPage(Holder h) {
        frame(h.inv);
        List<Setting> list = settingsFor(h.page);
        int n = Math.min(4, list.size());
        for (int i = 0; i < n; i++) {
            Setting s = list.get(i);
            int slot = POS[n][i];
            Action act = (p, t) -> { applySetting(s, t); saved(p); refresh(h); };
            put(h, slot, settingItem(s), act);
            put(h, slot + 9, pane(s.modified() ? Material.YELLOW_STAINED_GLASS_PANE : Material.LIGHT_GRAY_STAINED_GLASS_PANE), act);
        }
        put(h, 53, item(Material.TNT, Txt.b("Reset this page", Txt.BAD), List.of(Txt.t("Restores these settings to defaults.", Txt.MUTED), Component.empty(), Txt.t("Shift-click to confirm", Txt.DIM))), (p, t) -> {
            if (!t.isShiftClick()) { p.sendActionBar(Txt.t("Shift-click to reset this page", Txt.WARN)); return; }
            for (Setting s : list) { s.reset(); if (s.after != null) s.after.run(); }
            pl().saveConfig();
            saved(p);
            refresh(h);
        });
        footer(h, "home");
    }

    private static ItemStack settingItem(Setting s) {
        boolean mod = s.modified();
        if (s.kind == 1) {
            boolean on = s.flag();
            List<Component> lore = new ArrayList<>();
            for (String l : Txt.wrap(s.desc, 34)) lore.add(Txt.t(l, Txt.MUTED));
            lore.add(Component.empty());
            if (mod) lore.add(Txt.join(Txt.b("★ Modified", Txt.GOLD), Txt.t("   default " + (s.defBool ? "ON" : "OFF"), Txt.DIM)));
            lore.add(Txt.t("▸ Click to toggle", Txt.DIM));
            lore.add(hint("Q", "reset"));
            return item(on ? Material.LIME_CONCRETE : Material.RED_CONCRETE, Txt.b(s.label + ": " + (on ? "ON" : "OFF"), on ? Txt.GOOD : Txt.BAD), lore, mod);
        }
        if (s.kind == 2) {
            String cur = s.choice();
            List<Component> lore = new ArrayList<>();
            for (String l : Txt.wrap(s.desc, 34)) lore.add(Txt.t(l, Txt.MUTED));
            lore.add(Component.empty());
            for (String o : s.options) lore.add(o.equals(cur) ? Txt.b("▸ " + o, Txt.GOOD) : Txt.t("  " + o, Txt.DIM));
            lore.add(Component.empty());
            if (mod) lore.add(Txt.join(Txt.b("★ Modified", Txt.GOLD), Txt.t("   default " + s.defStr, Txt.DIM)));
            lore.add(hint("Left-click", "next"));
            lore.add(hint("Right-click", "previous"));
            lore.add(hint("Q", "reset"));
            return item(s.icon, Txt.b(s.label + ": " + cur, Txt.ACCENT), lore, mod);
        }
        double v = s.number();
        return valueItem(s.icon, s.label, Txt.ACCENT, s.show(v), mod, s.show(s.defNum), (v - s.min) / Math.max(1e-9, s.max - s.min), s.show(s.step), s.show(s.big), s.desc);
    }

    private static void applySetting(Setting s, ClickType t) {
        switch (s.kind) {
            case 1 -> {
                if (isReset(t)) s.reset(); else cfg().set(s.path, !s.flag());
            }
            case 2 -> {
                if (isReset(t)) { s.reset(); break; }
                int i = 0;
                String cur = s.choice();
                for (int k = 0; k < s.options.length; k++) if (s.options[k].equals(cur)) i = k;
                int dir = t.isRightClick() ? -1 : 1;
                cfg().set(s.path, s.options[(i + dir + s.options.length) % s.options.length]);
            }
            default -> {
                if (isReset(t)) { s.reset(); break; }
                int dir = t.isLeftClick() ? 1 : t.isRightClick() ? -1 : 0;
                if (dir == 0) return;
                double next = s.number() + dir * (t.isShiftClick() ? s.big : s.step);
                s.store(Math.max(s.min, Math.min(s.max, next)));
            }
        }
        pl().saveConfig();
        if (s.after != null) s.after.run();
    }

    // ------------------------------------------------------------------------------ events
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Holder h)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p) || e.getClickedInventory() != e.getView().getTopInventory()) return;
        if (!allowed(p)) {
            p.closeInventory();
            Msg.err(p, "You do not have permission to change gem settings.");
            return;
        }
        Action a = h.actions.get(e.getSlot());
        if (a == null) return;
        try {
            a.run(p, e.getClick());
        } catch (RuntimeException ex) {
            pl().getLogger().warning("Config GUI error: " + ex);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Holder) e.setCancelled(true);
    }
}
