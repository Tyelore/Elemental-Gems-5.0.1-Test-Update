package com.elementalgems.core;

import com.elementalgems.ElementalGemsPlugin;
import com.elementalgems.fx.Fx;
import com.elementalgems.ui.Txt;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** Creates and reads gem and utility items. Persistent-data keys match earlier versions, so old gems keep working. */
public final class GemItems {
    private GemItems() { }

    public enum Utility { UPGRADER, ENERGY, TRADER, REPAIR, RESTORATION }

    private static NamespacedKey k(String s) { return new NamespacedKey(ElementalGemsPlugin.get(), s); }

    public static String newToken() { return UUID.randomUUID().toString(); }

    // ---------------------------------------------------------------- condition helpers
    public static String conditionName(int p) {
        return switch (p) { case 3 -> "Perfect"; case 2 -> "Pristine"; case 1 -> "Polished"; case 0 -> "Normal"; case -1 -> "Cracked"; case -2 -> "Heavily Cracked"; default -> "Broken"; };
    }

    public static int conditionColor(int p) {
        return switch (p) { case 3 -> 0xFFC857; case 2 -> 0x5CE1E6; case 1 -> 0x7CFC9A; case 0 -> 0xE6E8F0; case -1 -> 0xFFD166; case -2 -> 0xFF9A3D; default -> 0xFF6B6B; };
    }

    public static String signed(int p) { return (p > 0 ? "+" : "") + p; }

    // ---------------------------------------------------------------- gems
    public static boolean isGem(ItemStack it) { return read(it) != null; }

    public static GemState read(ItemStack it) {
        if (it == null || it.getType().isAir() || !it.hasItemMeta()) return null;
        PersistentDataContainer pdc = it.getItemMeta().getPersistentDataContainer();
        String id = pdc.get(k("gem_id"), PersistentDataType.STRING);
        if (id == null || Gems.byId(id) == null) return null;
        int tier = Math.max(1, Math.min(3, pdc.getOrDefault(k("gem_tier"), PersistentDataType.INTEGER, 1)));
        int pr = Math.max(-3, Math.min(3, pdc.getOrDefault(k("gem_pristine"), PersistentDataType.INTEGER, 0)));
        String token = pdc.get(k("gem_token"), PersistentDataType.STRING);
        return new GemState(id.toLowerCase(Locale.ROOT), tier, pr, token == null ? id : token);
    }

    public static ItemStack make(Gem g, int tier, int pristine, String token) {
        ItemStack item = new ItemStack(Material.PAPER);
        ItemMeta meta = item.getItemMeta();
        write(meta, new GemState(g.id, tier, pristine, token));
        item.setItemMeta(meta);
        return item;
    }

    public static void write(ItemStack item, GemState st) {
        ItemMeta meta = item.getItemMeta();
        write(meta, st);
        item.setItemMeta(meta);
    }

    private static void write(ItemMeta meta, GemState st) {
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        pdc.set(k("gem_id"), PersistentDataType.STRING, st.id());
        pdc.set(k("gem_tier"), PersistentDataType.INTEGER, st.tier());
        pdc.set(k("gem_pristine"), PersistentDataType.INTEGER, st.pristine());
        pdc.set(k("gem_token"), PersistentDataType.STRING, st.token());
        applyMeta(meta, Gems.byId(st.id()), st.tier(), st.pristine());
    }

    /** Icon version used in menus: same model as the real gem, but with browsing text instead of item lore. */
    public static ItemStack icon(Gem g, int tier, int pristine, Component name, List<Component> lore) {
        ItemStack item = new ItemStack(Material.PAPER);
        ItemMeta meta = item.getItemMeta();
        boolean cracked = pristine < 0 && tier <= 2;
        meta.setItemModel(new NamespacedKey("elementgems", "gems/" + g.id + "_t" + tier + (cracked ? "_cracked" : "")));
        meta.displayName(name);
        meta.lore(lore);
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ADDITIONAL_TOOLTIP);
        item.setItemMeta(meta);
        return item;
    }

    private static void applyMeta(ItemMeta meta, Gem g, int tier, int pristine) {
        boolean cracked = pristine < 0 && tier <= 2;
        meta.setItemModel(new NamespacedKey("elementgems", "gems/" + g.id + "_t" + tier + (cracked ? "_cracked" : "")));
        int light = Fx.lerp(g.rgb, 0xFFFFFF, 0.5);
        meta.displayName(Txt.join(Txt.b(g.symbol + "  ", g.rgb), Txt.grad(g.name.toUpperCase(Locale.ROOT) + " GEM", true, g.rgb, light), Txt.t("   " + Txt.roman(tier), Txt.MUTED)));
        List<Component> lore = new ArrayList<>();
        lore.add(Txt.join(Txt.t(g.role.label, g.role.rgb), Txt.t("  ·  Tier " + Txt.roman(tier) + " of Ⅲ", Txt.MUTED)));
        lore.add(Txt.join(Txt.t(Txt.bar((pristine + 3) / 6.0, 7) + " ", GemItems.conditionColor(pristine)),
            Txt.t(signed(pristine) + "  " + conditionName(pristine), GemItems.conditionColor(pristine))));
        lore.add(Component.empty());
        lore.add(Txt.join(Txt.t("✦ ", g.rgb), Txt.b(g.passive.name(), g.rgb), Txt.t("  passive", Txt.DIM)));
        for (String line : Txt.wrap(g.passive.desc(), 38)) lore.add(Txt.t("  " + line, Txt.MUTED));
        lore.add(Component.empty());
        for (int s = 1; s <= 3; s++) {
            Ability a = g.ability(s);
            boolean open = tier >= s;
            lore.add(Txt.join(
                Txt.t(Txt.roman(s) + "  ", open ? g.rgb : Txt.DIM),
                open ? Txt.b(a.name(), 0xFFFFFF) : Txt.t(a.name(), Txt.DIM),
                Txt.t(open ? "   " + Caster.baseCooldown(g, s) + "s" : "   🔒 Tier " + Txt.roman(s), open ? Txt.MUTED : Txt.DIM)));
        }
        lore.add(Component.empty());
        if (pristine <= -3) lore.add(Txt.b("✖ BROKEN — abilities disabled", Txt.BAD));
        lore.add(Txt.t("Hold in offhand to channel", Txt.DIM));
        lore.add(Txt.t("F  ·  ⇧F  ·  hold ⇧ then F", Txt.DIM));
        meta.lore(lore);
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ADDITIONAL_TOOLTIP);
        meta.setEnchantmentGlintOverride(tier >= 3 && pristine > -3);
    }

    // ---------------------------------------------------------------- utilities
    public static Utility utilityOf(ItemStack it) {
        if (it == null || it.getType().isAir() || !it.hasItemMeta()) return null;
        String raw = it.getItemMeta().getPersistentDataContainer().get(k("utility_item"), PersistentDataType.STRING);
        if (raw == null) return null;
        try { return Utility.valueOf(raw.toUpperCase(Locale.ROOT)); } catch (IllegalArgumentException ex) { return null; }
    }

    public static String utilityName(Utility u) {
        return switch (u) { case UPGRADER -> "Ability Upgrader"; case ENERGY -> "Energy Bottle"; case TRADER -> "Trader Token"; case REPAIR -> "Gem Repair Kit"; case RESTORATION -> "Restoration Core"; };
    }

    public static int utilityColor(Utility u) {
        return switch (u) { case UPGRADER -> 0xC77DFF; case ENERGY -> 0x5CE1E6; case TRADER -> 0x7CFC9A; case REPAIR -> 0xFFD166; case RESTORATION -> 0xFFC857; };
    }

    public static String utilitySymbol(Utility u) {
        return switch (u) { case UPGRADER -> "✦"; case ENERGY -> "✧"; case TRADER -> "♙"; case REPAIR -> "⚒"; case RESTORATION -> "✹"; };
    }

    public static String utilityText(Utility u) {
        return switch (u) {
            case UPGRADER -> "Right-click with your gem in the offhand. Advances the gem one tier: Ⅰ → Ⅱ → Ⅲ. Tier Ⅲ awakens the ultimate.";
            case ENERGY -> "Right-click with your gem in the offhand. Adds +1 Pristine while the gem is at 0 or higher, up to +3.";
            case TRADER -> "Right-click to open the Elemental Trader. Buy Energy Bottles, Repair Kits and Restoration Cores for emeralds.";
            case REPAIR -> "Right-click with your gem in the offhand. Adds +1 Pristine to a cracked gem at -1 or -2. Cannot fix a broken gem.";
            case RESTORATION -> "Right-click with your gem in the offhand. Restores a fully broken gem from -3 straight back to 0.";
        };
    }

    public static ItemStack utility(Utility u) {
        Material m = switch (u) { case UPGRADER -> Material.AMETHYST_SHARD; case ENERGY -> Material.EXPERIENCE_BOTTLE; case TRADER -> Material.BELL; case REPAIR -> Material.IRON_INGOT; case RESTORATION -> Material.NETHER_STAR; };
        ItemStack item = new ItemStack(m);
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(k("utility_item"), PersistentDataType.STRING, u.name().toLowerCase(Locale.ROOT));
        int rgb = utilityColor(u);
        meta.displayName(Txt.join(Txt.b(utilitySymbol(u) + "  ", rgb), Txt.grad(utilityName(u), true, rgb, Fx.lerp(rgb, 0xFFFFFF, 0.5))));
        List<Component> lore = new ArrayList<>(Txt.lore(utilityText(u), 38, Txt.MUTED));
        lore.add(Component.empty());
        lore.add(Txt.t("ElementGems utility", Txt.DIM));
        meta.lore(lore);
        meta.addItemFlags(ItemFlag.HIDE_ADDITIONAL_TOOLTIP);
        meta.setEnchantmentGlintOverride(u == Utility.RESTORATION || u == Utility.UPGRADER);
        item.setItemMeta(meta);
        return item;
    }
}
