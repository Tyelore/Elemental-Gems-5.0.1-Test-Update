package com.elementalgems.ui;

import com.elementalgems.ElementalGemsPlugin;
import com.elementalgems.core.Ability;
import com.elementalgems.core.Caster;
import com.elementalgems.core.Controls;
import com.elementalgems.core.Cooldowns;
import com.elementalgems.core.Gem;
import com.elementalgems.core.GemConfig;
import com.elementalgems.core.GemItems;
import com.elementalgems.core.GemState;
import com.elementalgems.core.Gems;
import com.elementalgems.core.Recipes;
import com.elementalgems.core.Role;
import com.elementalgems.fx.Fx;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** The Element Codex: a clean, role-sorted gem browser plus controls, dashboard and recipe pages. */
public final class Menus implements Listener {

    public static final class MenuHolder implements InventoryHolder {
        public final String page;
        public final Gem gem;
        private Inventory inv;
        MenuHolder(String page, Gem gem) { this.page = page; this.gem = gem; }
        @Override public Inventory getInventory() { return inv; }
    }

    public static boolean isMenu(Inventory inv) { return inv != null && inv.getHolder() instanceof MenuHolder; }

    // ------------------------------------------------------------------------------ item helpers
    private static ItemStack item(Material m, Component name, List<Component> lore) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        meta.displayName(name);
        if (lore != null) meta.lore(lore);
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ADDITIONAL_TOOLTIP, ItemFlag.HIDE_ENCHANTS);
        it.setItemMeta(meta);
        return it;
    }

    private static ItemStack pane(Material m) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        meta.displayName(Component.text(" "));
        meta.setHideTooltip(true);
        it.setItemMeta(meta);
        return it;
    }

    private static Inventory create(String page, Gem gem, int size, Component title) {
        MenuHolder h = new MenuHolder(page, gem);
        Inventory inv = Bukkit.createInventory(h, size, title);
        h.inv = inv;
        return inv;
    }

    private static void frame(Inventory inv) {
        ItemStack dark = pane(Material.BLACK_STAINED_GLASS_PANE), mid = pane(Material.GRAY_STAINED_GLASS_PANE);
        for (int i = 0; i < inv.getSize(); i++) {
            int row = i / 9, col = i % 9;
            inv.setItem(i, row == 0 || row == inv.getSize() / 9 - 1 || col == 0 || col == 8 ? dark : mid);
        }
    }

    private static Component title(String text) { return Txt.grad(Txt.caps(text), true, 0x9B8CFF, 0x5CE1E6); }

    private static Material roleGlass(Role r) {
        return switch (r) { case SKIRMISHER -> Material.CYAN_STAINED_GLASS_PANE; case CONTROLLER -> Material.PURPLE_STAINED_GLASS_PANE; case ARTILLERY -> Material.ORANGE_STAINED_GLASS_PANE; case VANGUARD -> Material.LIME_STAINED_GLASS_PANE; };
    }

    private static void click(Player p, float pitch) { Fx.play(p.getLocation(), "ui.button.click", 0.7f, pitch); }

    // ------------------------------------------------------------------------------ CODEX
    public static void openCodex(Player p) {
        Inventory inv = create("codex", null, 54, title("element codex"));
        frame(inv);
        GemState mine = ElementalGemsPlugin.get().active(p);
        inv.setItem(1, item(Material.BOOK, Txt.b("Controls", Txt.ACCENT), List.of(Txt.t("How to cast, hotkeys and commands.", Txt.MUTED), Component.empty(), Txt.t("▸ Click to open", Txt.DIM))));
        inv.setItem(3, item(Material.ENDER_EYE, Txt.b("Your Gem", 0xC77DFF), List.of(Txt.t(mine == null ? "No gem in your offhand." : "Live status of the gem you hold.", Txt.MUTED), Component.empty(), Txt.t("▸ Click to open", Txt.DIM))));
        List<Component> star = new ArrayList<>();
        star.add(Txt.t(Gems.all().size() + " gems  ·  4 roles", Txt.MUTED));
        star.add(Txt.t((Gems.all().size() * 3) + " abilities  ·  " + Gems.all().size() + " passives", Txt.MUTED));
        star.add(Component.empty());
        star.add(Txt.t("Pick a gem to see exactly what it does.", Txt.DIM));
        inv.setItem(4, item(Material.NETHER_STAR, Txt.grad("✦ " + Txt.caps("choose your element"), true, 0x9B8CFF, 0x5CE1E6), star));
        inv.setItem(5, item(Material.CRAFTING_TABLE, Txt.b("Recipes", Txt.GOOD), List.of(Txt.t("Upgraders, bottles, kits and cores.", Txt.MUTED), Component.empty(), Txt.t("▸ Click to open", Txt.DIM))));
        inv.setItem(7, item(Material.SHIELD, Txt.b("Trust List", Txt.WARN), List.of(Txt.t("Players your abilities never harm.", Txt.MUTED), Component.empty(), Txt.t("▸ Click to print in chat", Txt.DIM))));
        int[] rows = {9, 18, 27, 36};
        Role[] roles = Role.values();
        for (int r = 0; r < roles.length; r++) {
            Role role = roles[r];
            List<Component> rl = new ArrayList<>(Txt.lore(role.blurb, 30, Txt.MUTED));
            inv.setItem(rows[r], item(role.icon, Txt.b(role.label.toUpperCase(java.util.Locale.ROOT), role.rgb), rl));
            inv.setItem(rows[r] + 1, pane(roleGlass(role)));
            List<Gem> gems = Gems.byRole(role);
            for (int i = 0; i < gems.size() && i < 6; i++) inv.setItem(rows[r] + 2 + i, gemIcon(gems.get(i), mine));
        }
        inv.setItem(49, item(Material.PAPER, Txt.t("ElementGems", Txt.DIM), List.of(Txt.t("/gems help  ·  /gems info <gem>", Txt.DIM))));
        p.openInventory(inv);
        click(p, 1.2f);
    }

    private static ItemStack gemIcon(Gem g, GemState mine) {
        List<Component> lore = new ArrayList<>();
        lore.add(Txt.t(g.role.label, g.role.rgb));
        for (String l : Txt.wrap(g.flavor, 32)) lore.add(Txt.t(l, Txt.MUTED));
        lore.add(Component.empty());
        lore.add(Txt.join(Txt.t("✦ ", g.rgb), Txt.t(g.passive.name(), Txt.WHITE)));
        for (int s = 1; s <= 3; s++) lore.add(Txt.join(Txt.t(Txt.roman(s) + " ", g.rgb), Txt.t(g.ability(s).name(), Txt.WHITE)));
        lore.add(Component.empty());
        if (mine != null && mine.id().equals(g.id)) lore.add(Txt.b("● You are holding this gem", Txt.GOOD));
        lore.add(Txt.t("▸ Click for full details", Txt.DIM));
        return GemItems.icon(g, 3, 3, Txt.join(Txt.b(g.symbol + " ", g.rgb), Txt.b(g.name, g.rgb)), lore);
    }

    // ------------------------------------------------------------------------------ DETAIL
    public static void openDetail(Player p, Gem g) {
        Inventory inv = create("detail", g, 54, Txt.join(Txt.b(g.symbol + " ", g.rgb), Txt.grad(Txt.caps(g.name + " gem"), true, g.rgb, Fx.lerp(g.rgb, 0xFFFFFF, 0.5))));
        frame(inv);
        GemState mine = ElementalGemsPlugin.get().active(p);
        int have = mine != null && mine.id().equals(g.id) ? mine.tier() : 0;
        List<Component> head = new ArrayList<>();
        head.add(Txt.join(Txt.t(g.role.label, g.role.rgb), Txt.t("  ·  " + g.role.blurb, Txt.DIM)));
        head.add(Component.empty());
        for (String l : Txt.wrap(g.flavor, 34)) head.add(Txt.t(l, Txt.MUTED));
        inv.setItem(4, GemItems.icon(g, 3, 3, Txt.join(Txt.b(g.symbol + "  ", g.rgb), Txt.grad(g.name.toUpperCase(java.util.Locale.ROOT) + " GEM", true, g.rgb, Fx.lerp(g.rgb, 0xFFFFFF, 0.5))), head));
        inv.setItem(13, item(Material.KNOWLEDGE_BOOK, Txt.b("How to cast", Txt.ACCENT), List.of(
            Txt.join(Txt.b("F", g.rgb), Txt.t("  Ability Ⅰ", Txt.MUTED)),
            Txt.join(Txt.b("⇧ + F", g.rgb), Txt.t("  Ability Ⅱ", Txt.MUTED)),
            Txt.join(Txt.b("hold ⇧, then F", g.rgb), Txt.t("  Ultimate", Txt.MUTED)))));
        String[] tag = {"ALWAYS ACTIVE", "TIER Ⅰ", "TIER Ⅱ", "TIER Ⅲ"};
        int[] cols = {19, 21, 23, 25};
        for (int k = 0; k < 4; k++) {
            boolean open = k == 0 || have >= k;
            Material glass = k == 0 ? Material.LIME_STAINED_GLASS_PANE : open ? Material.LIGHT_BLUE_STAINED_GLASS_PANE : Material.RED_STAINED_GLASS_PANE;
            inv.setItem(cols[k], item(glass, Txt.b(tag[k], k == 0 ? Txt.GOOD : open ? Txt.ACCENT : Txt.BAD),
                List.of(Txt.t(k == 0 ? "Works at every tier." : have == 0 ? "Unlocks with an Upgrader." : open ? "Unlocked on your gem." : "Still locked on your gem.", Txt.MUTED))));
        }
        List<Component> pl = new ArrayList<>();
        pl.add(Txt.t("Passive", Txt.DIM));
        pl.add(Component.empty());
        for (String l : Txt.wrap(g.passive.desc(), 34)) pl.add(Txt.t(l, Txt.MUTED));
        inv.setItem(28, item(g.icon, Txt.join(Txt.t("✦ ", g.rgb), Txt.b(g.passive.name(), g.rgb)), pl));
        int[] ab = {30, 32, 34};
        for (int s = 1; s <= 3; s++) {
            Ability a = g.ability(s);
            List<Component> lore = new ArrayList<>();
            lore.add(Txt.join(Txt.t(a.kind().label, Txt.ACCENT), Txt.t("  ·  " + Caster.baseCooldown(g, s) + "s cooldown", Txt.DIM)));
            lore.add(Component.empty());
            for (String l : Txt.wrap(a.desc(), 34)) lore.add(Txt.t(l, Txt.MUTED));
            inv.setItem(ab[s - 1], item(a.icon(), Txt.join(Txt.b(Txt.roman(s) + "  ", g.rgb), Txt.b(a.name(), 0xFFFFFF)), lore));
            inv.setItem(ab[s - 1] + 9, item(Material.CLOCK, Txt.t("Cooldown", Txt.DIM), List.of(Txt.b(Caster.baseCooldown(g, s) + " seconds", Txt.WARN))));
        }
        inv.setItem(37, item(Material.CLOCK, Txt.t("Cooldown", Txt.DIM), List.of(Txt.b("none", Txt.GOOD))));
        inv.setItem(45, item(Material.ARROW, Txt.b("◀  Back to Codex", Txt.ACCENT), null));
        inv.setItem(47, item(Material.SPECTRAL_ARROW, Txt.t("◀  Previous gem", Txt.MUTED), null));
        inv.setItem(49, item(g.role.icon, Txt.b(g.role.label.toUpperCase(java.util.Locale.ROOT), g.role.rgb), Txt.lore(g.role.blurb, 30, Txt.MUTED)));
        inv.setItem(51, item(Material.SPECTRAL_ARROW, Txt.t("Next gem  ▶", Txt.MUTED), null));
        p.openInventory(inv);
        click(p, 1.4f);
    }

    // ------------------------------------------------------------------------------ CONTROLS
    public static void openControls(Player p) {
        Inventory inv = create("controls", null, 54, title("controls"));
        frame(inv);
        inv.setItem(4, item(Material.KNOWLEDGE_BOOK, Txt.grad("✦ " + Txt.caps("how it works"), true, 0x9B8CFF, 0x5CE1E6), List.of(
            Txt.t("Hold a gem in your OFFHAND to channel it.", Txt.MUTED), Txt.t("Passives are always on. Abilities unlock by tier.", Txt.MUTED))));
        inv.setItem(20, item(Material.LIME_DYE, Txt.b("F", Txt.GOOD), List.of(Txt.t("Cast Ability Ⅰ", Txt.WHITE), Txt.t("Available from Tier Ⅰ.", Txt.DIM))));
        inv.setItem(22, item(Material.YELLOW_DYE, Txt.b("⇧ Shift  +  F", Txt.WARN), List.of(Txt.t("Cast Ability Ⅱ", Txt.WHITE), Txt.t("Unlocks at Tier Ⅱ.", Txt.DIM))));
        inv.setItem(24, item(Material.ORANGE_DYE, Txt.b("Hold ⇧ ~1s, then F", Txt.GOLD), List.of(Txt.t("Cast your ULTIMATE", Txt.WHITE), Txt.t("Unlocks at Tier Ⅲ (Awakened).", Txt.DIM), Txt.t("The action bar shows PRIMED when ready.", Txt.DIM))));
        inv.setItem(29, item(Material.COMMAND_BLOCK, Txt.b("Commands", Txt.ACCENT), List.of(Txt.t("/ability 1", Txt.WHITE), Txt.t("/ability 2", Txt.WHITE), Txt.t("/ultimate", Txt.WHITE), Txt.t("Bind these to keys with a keybind mod.", Txt.DIM))));
        inv.setItem(31, item(Material.AMETHYST_SHARD, Txt.b("Progression", 0xC77DFF), List.of(Txt.t("Ability Upgraders raise your tier.", Txt.MUTED), Txt.t("Pristine grades the gem: -3 … +3.", Txt.MUTED), Txt.t("Each grade shifts cooldowns by 4–10%.", Txt.DIM))));
        inv.setItem(33, item(Material.SKELETON_SKULL, Txt.b("Death & PvP", Txt.BAD), List.of(Txt.t("Dying to a player costs one tier", Txt.MUTED), Txt.t("(dropping an Upgrader) and 1 Pristine.", Txt.MUTED), Txt.t("At -3 the gem breaks until restored.", Txt.DIM))));
        boolean hk = Controls.hotkeys(p), hud = Controls.hud(p);
        inv.setItem(39, item(hk ? Material.LIME_CONCRETE : Material.RED_CONCRETE, Txt.b("Hotkeys: " + (hk ? "ON" : "OFF"), hk ? Txt.GOOD : Txt.BAD), List.of(Txt.t("Use F / ⇧F to cast.", Txt.MUTED), Txt.t("When off, F swaps hands as normal.", Txt.DIM), Component.empty(), Txt.t("▸ Click to toggle", Txt.DIM))));
        inv.setItem(41, item(hud ? Material.LIME_CONCRETE : Material.RED_CONCRETE, Txt.b("Action-bar HUD: " + (hud ? "ON" : "OFF"), hud ? Txt.GOOD : Txt.BAD), List.of(Txt.t("Cooldowns and passive meters.", Txt.MUTED), Component.empty(), Txt.t("▸ Click to toggle", Txt.DIM))));
        inv.setItem(45, item(Material.ARROW, Txt.b("◀  Back to Codex", Txt.ACCENT), null));
        p.openInventory(inv);
        click(p, 1.3f);
    }

    // ------------------------------------------------------------------------------ YOUR GEM
    public static void openMyGem(Player p) {
        GemState st = ElementalGemsPlugin.get().active(p);
        Inventory inv = create("mygem", null, 54, title("your gem"));
        frame(inv);
        if (st == null) {
            inv.setItem(22, item(Material.BARRIER, Txt.b("No gem in your offhand", Txt.BAD), List.of(Txt.t("Move a gem into your offhand slot", Txt.MUTED), Txt.t("to channel it.", Txt.MUTED))));
        } else {
            Gem g = Gems.byId(st.id());
            List<Component> head = new ArrayList<>();
            head.add(Txt.join(Txt.t(g.role.label, g.role.rgb), Txt.t("  ·  Tier " + Txt.roman(st.tier()), Txt.MUTED)));
            head.add(Txt.join(Txt.t(Txt.bar((st.pristine() + 3) / 6.0, 7) + "  ", GemItems.conditionColor(st.pristine())), Txt.t(GemItems.signed(st.pristine()) + " " + GemItems.conditionName(st.pristine()), GemItems.conditionColor(st.pristine()))));
            inv.setItem(4, GemItems.icon(g, st.tier(), st.pristine(), Txt.join(Txt.b(g.symbol + "  ", g.rgb), Txt.b(g.name.toUpperCase(java.util.Locale.ROOT) + " GEM", g.rgb)), head));
            inv.setItem(19, item(g.icon, Txt.join(Txt.t("✦ ", g.rgb), Txt.b(g.passive.name(), g.rgb)), Txt.lore(g.passive.desc(), 34, Txt.MUTED)));
            int[] slots = {21, 23, 25};
            for (int s = 1; s <= 3; s++) {
                Ability a = g.ability(s);
                boolean off = !GemConfig.gemEnabled(g.id) || !GemConfig.abilityEnabled(g.id, s);
                boolean open = st.tier() >= s && !st.broken() && !off;
                long rem = Cooldowns.remaining(p.getUniqueId(), st.token(), s);
                List<Component> lore = new ArrayList<>();
                lore.add(!open ? Txt.t(st.broken() ? "Disabled — gem is broken" : off ? "Disabled by an operator" : "Locked — needs Tier " + Txt.roman(s), Txt.BAD)
                    : rem <= 0 ? Txt.b("✔ Ready", Txt.GOOD) : Txt.join(Txt.t("⌛ ", Txt.WARN), Txt.b(((rem + 999) / 1000) + "s remaining", Txt.WARN)));
                lore.add(Txt.t("Base cooldown " + Caster.baseCooldown(g, s) + "s  ·  yours " + Math.round(Caster.cooldownSeconds(g, s, st)) + "s", Txt.DIM));
                lore.add(Component.empty());
                for (String l : Txt.wrap(a.desc(), 34)) lore.add(Txt.t(l, Txt.MUTED));
                inv.setItem(slots[s - 1], item(open ? a.icon() : Material.GRAY_DYE, Txt.join(Txt.b(Txt.roman(s) + "  ", open ? g.rgb : Txt.DIM), Txt.b(a.name(), open ? 0xFFFFFF : Txt.DIM)), lore));
            }
            int trusted = ElementalGemsPlugin.get().getConfig().getStringList("trusted." + p.getUniqueId()).size();
            inv.setItem(40, item(Material.SHIELD, Txt.b("Trusted players: " + trusted, Txt.WARN), List.of(Txt.t("/trust <player>  ·  /untrust <player>", Txt.DIM))));
        }
        inv.setItem(45, item(Material.ARROW, Txt.b("◀  Back to Codex", Txt.ACCENT), null));
        p.openInventory(inv);
        click(p, 1.3f);
    }

    // ------------------------------------------------------------------------------ RECIPES
    public static void openRecipes(Player p) {
        Inventory inv = create("recipes", null, 54, title("recipes"));
        frame(inv);
        int[] slots = {11, 13, 15, 29, 31};
        List<Recipes.R> rs = Recipes.all();
        for (int i = 0; i < rs.size() && i < slots.length; i++) {
            Recipes.R r = rs.get(i);
            ItemStack base = GemItems.utility(r.utility());
            ItemMeta meta = base.getItemMeta();
            List<Component> lore = new ArrayList<>(Txt.lore(GemItems.utilityText(r.utility()), 34, Txt.MUTED));
            lore.add(Component.empty());
            lore.add(Txt.t("Crafting grid", Txt.DIM));
            for (String row : r.shape()) {
                StringBuilder sb = new StringBuilder("  ");
                for (char c : row.toCharArray()) sb.append('[').append(c).append("] ");
                lore.add(Txt.b(sb.toString().stripTrailing(), GemItems.utilityColor(r.utility())));
            }
            for (Map.Entry<Character, Material> en : r.ingredients().entrySet())
                lore.add(Txt.join(Txt.b("  " + en.getKey(), Txt.WHITE), Txt.t("  " + pretty(en.getValue()), Txt.MUTED)));
            meta.lore(lore);
            base.setItemMeta(meta);
            inv.setItem(slots[i], base);
        }
        inv.setItem(45, item(Material.ARROW, Txt.b("◀  Back to Codex", Txt.ACCENT), null));
        p.openInventory(inv);
        click(p, 1.3f);
    }

    private static String pretty(Material m) {
        String[] parts = m.name().toLowerCase(java.util.Locale.ROOT).split("_");
        StringBuilder sb = new StringBuilder();
        for (String s : parts) sb.append(Character.toUpperCase(s.charAt(0))).append(s.substring(1)).append(' ');
        return sb.toString().trim();
    }

    // ------------------------------------------------------------------------------ clicks
    private static int[] gemSlots() {
        int[] out = new int[24];
        int[] rows = {9, 18, 27, 36};
        int n = 0;
        for (int r = 0; r < 4; r++) for (int i = 0; i < 6; i++) out[n++] = rows[r] + 2 + i;
        return out;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof MenuHolder h)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p) || e.getClickedInventory() != e.getView().getTopInventory()) return;
        int slot = e.getSlot();
        switch (h.page) {
            case "codex" -> {
                if (slot == 1) { openControls(p); return; }
                if (slot == 3) { openMyGem(p); return; }
                if (slot == 5) { openRecipes(p); return; }
                if (slot == 7) { p.closeInventory(); p.performCommand("trustlist"); return; }
                List<Gem> all = Gems.all();
                int[] gs = gemSlots();
                for (int i = 0; i < gs.length && i < all.size(); i++) if (gs[i] == slot) { openDetail(p, all.get(i)); return; }
            }
            case "detail" -> {
                List<Gem> all = Gems.all();
                int idx = all.indexOf(h.gem);
                if (slot == 45) openCodex(p);
                else if (slot == 47 && idx >= 0) openDetail(p, all.get((idx + all.size() - 1) % all.size()));
                else if (slot == 51 && idx >= 0) openDetail(p, all.get((idx + 1) % all.size()));
            }
            case "controls" -> {
                if (slot == 45) openCodex(p);
                else if (slot == 39) { Controls.setHotkeys(p, !Controls.hotkeys(p)); openControls(p); }
                else if (slot == 41) { Controls.setHud(p, !Controls.hud(p)); openControls(p); }
            }
            default -> { if (slot == 45) openCodex(p); }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDrag(InventoryDragEvent e) { if (e.getView().getTopInventory().getHolder() instanceof MenuHolder) e.setCancelled(true); }
}
