package com.elementalgems;

import com.elementalgems.core.Ability;
import com.elementalgems.core.Caster;
import com.elementalgems.core.Controls;
import com.elementalgems.core.Cooldowns;
import com.elementalgems.core.Gem;
import com.elementalgems.core.GemConfig;
import com.elementalgems.core.GemItems;
import com.elementalgems.core.GemState;
import com.elementalgems.core.Gems;
import com.elementalgems.core.Role;
import com.elementalgems.fx.Fx;
import com.elementalgems.ui.ConfigGui;
import com.elementalgems.ui.Help;
import com.elementalgems.ui.Menus;
import com.elementalgems.ui.Msg;
import com.elementalgems.ui.Txt;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** All commands: /gems, /ability, /ultimate, /trust, /untrust, /trustlist, /toggle. */
public final class Commands implements CommandExecutor, TabCompleter {
    private static ElementalGemsPlugin pl() { return ElementalGemsPlugin.get(); }
    private static boolean admin(CommandSender s) { return s.hasPermission("elementgems.admin") || s.isOp(); }

    private static Player player(CommandSender s) {
        if (s instanceof Player p) return p;
        Msg.err(s, "That command is for players.");
        return null;
    }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        switch (cmd.getName().toLowerCase(Locale.ROOT)) {
            case "ability" -> {
                Player p = player(s);
                if (p == null) return true;
                if (a.length < 1 || !(a[0].equals("1") || a[0].equals("2") || a[0].equals("3"))) { Msg.err(s, "Usage: /ability <1|2>   (or /ultimate)"); return true; }
                Caster.cast(p, Integer.parseInt(a[0]));
            }
            case "ultimate" -> { Player p = player(s); if (p != null) Caster.cast(p, 3); }
            case "trust" -> trust(s, a, true);
            case "untrust" -> trust(s, a, false);
            case "trustlist" -> trustList(s);
            case "toggle" -> toggle(s, a);
            default -> gem(s, a);
        }
        return true;
    }

    // ------------------------------------------------------------------------------ /gems
    private void gem(CommandSender s, String[] a) {
        if (a.length == 0) {
            if (s instanceof Player p) Menus.openCodex(p); else Help.send(s, 1, admin(s));
            return;
        }
        String sub = a[0].toLowerCase(Locale.ROOT);
        if (Gems.byId(sub) != null) { info(s, sub); return; }
        switch (sub) {
            case "menu", "codex", "gui" -> { Player p = player(s); if (p != null) Menus.openCodex(p); }
            case "help", "controls" -> Help.send(s, a.length > 1 ? parse(a[1], 1) : (sub.equals("controls") ? 1 : 1), admin(s));
            case "list" -> list(s);
            case "info" -> { if (a.length < 2) Msg.err(s, "Usage: /gems info <gem>"); else info(s, a[1].toLowerCase(Locale.ROOT)); }
            case "status" -> status(s);
            case "recipes" -> { Player p = player(s); if (p != null) Menus.openRecipes(p); }
            case "config", "settings" -> {
                if (!admin(s)) { Msg.err(s, "You do not have permission."); return; }
                configCommand(s, a);
            }
            case "give", "tier", "pristine", "allowance", "nocooldown", "nocd", "resetcd", "reload" -> {
                if (!admin(s)) { Msg.err(s, "You do not have permission."); return; }
                adminCommand(s, sub, a);
            }
            default -> Msg.err(s, "Unknown subcommand. Try /gems help");
        }
    }

    private static int parse(String s, int def) { try { return Integer.parseInt(s); } catch (NumberFormatException ex) { return def; } }

    private void list(CommandSender s) {
        Msg.header(s, "the elements");
        for (Role r : Role.values()) {
            Msg.line(s, Txt.join(Txt.b("  " + r.label.toUpperCase(Locale.ROOT) + "  ", r.rgb), Txt.t(r.blurb, Txt.DIM)));
            Component row = Txt.t("   ", 0);
            for (Gem g : Gems.byRole(r)) row = row.append(Msg.clickable(g.symbol + " " + g.name + "  ", g.rgb, "/gems info " + g.id, g.flavor));
            Msg.line(s, row);
        }
        Msg.blank(s);
        Msg.line(s, Txt.t("  Click a gem for details, or use /gems menu.", Txt.DIM));
        Msg.footer(s);
    }

    private void info(CommandSender s, String id) {
        Gem g = Gems.byId(id);
        if (g == null) { Msg.err(s, "No gem called '" + id + "'. Try /gems list"); return; }
        Msg.header(s, g.name + " gem", g.rgb, Fx.lerp(g.rgb, 0xFFFFFF, 0.5));
        Msg.line(s, Txt.join(Txt.b("  " + g.role.label, g.role.rgb), Txt.t("  ·  " + g.flavor, Txt.MUTED)));
        Msg.blank(s);
        Msg.line(s, Txt.join(Txt.b("  ✦ " + g.passive.name(), g.rgb), Txt.t("   passive", Txt.DIM)));
        for (String l : Txt.wrap(g.passive.desc(), 52)) Msg.line(s, Txt.t("    " + l, Txt.MUTED));
        for (int slot = 1; slot <= 3; slot++) {
            Ability ab = g.ability(slot);
            Msg.blank(s);
            Msg.line(s, Txt.join(Txt.b("  " + Txt.roman(slot) + "  " + ab.name(), g.rgb), Txt.t("   " + ab.kind().label + "  ·  " + Caster.baseCooldown(g, slot) + "s", Txt.DIM)));
            for (String l : Txt.wrap(ab.desc(), 52)) Msg.line(s, Txt.t("    " + l, Txt.MUTED));
        }
        Msg.footer(s);
    }

    private void status(CommandSender s) {
        Player p = player(s);
        if (p == null) return;
        GemState st = pl().active(p);
        if (st == null) { Msg.warn(p, "Hold a gem in your offhand to see its status."); return; }
        Gem g = Gems.byId(st.id());
        Msg.header(p, "your gem", g.rgb, Fx.lerp(g.rgb, 0xFFFFFF, 0.5));
        Msg.line(p, Txt.join(Txt.b("  " + g.symbol + " " + g.name.toUpperCase(Locale.ROOT), g.rgb), Txt.t("   " + g.role.label + "  ·  Tier " + Txt.roman(st.tier()), Txt.MUTED)));
        Msg.line(p, Txt.join(Txt.t("  Condition  ", Txt.DIM), Txt.t(Txt.bar((st.pristine() + 3) / 6.0, 7) + "  " + GemItems.signed(st.pristine()) + " " + GemItems.conditionName(st.pristine()), GemItems.conditionColor(st.pristine()))));
        Msg.blank(p);
        for (int slot = 1; slot <= 3; slot++) {
            Ability ab = g.ability(slot);
            Component state;
            if (st.broken()) state = Txt.t("disabled", Txt.BAD);
            else if (slot > st.tier()) state = Txt.t("locked — Tier " + Txt.roman(slot), Txt.DIM);
            else {
                long rem = Cooldowns.remaining(p.getUniqueId(), st.token(), slot);
                state = rem <= 0 ? Txt.b("ready", Txt.GOOD) : Txt.t(((rem + 999) / 1000) + "s", Txt.WARN);
            }
            Msg.line(p, Txt.join(Txt.t("  " + Txt.roman(slot) + "  ", g.rgb), Txt.t(ab.name() + "   ", Txt.WHITE), state));
        }
        Msg.footer(p);
    }

    // ------------------------------------------------------------------------------ /gems config
    private void configCommand(CommandSender s, String[] a) {
        if (a.length >= 2 && a[1].equalsIgnoreCase("reset")) {
            if (a.length < 3) { Msg.err(s, "Usage: /gems config reset <gem|all>"); return; }
            String what = a[2].toLowerCase(Locale.ROOT);
            if (what.equals("all")) { GemConfig.resetAll(); Msg.ok(s, "Every gem is back to its default values."); return; }
            Gem g = Gems.byId(what);
            if (g == null) { Msg.err(s, "No gem called '" + what + "'."); return; }
            GemConfig.resetGem(g.id);
            Msg.ok(s, g.name + " is back to its default values.");
            return;
        }
        Player p = player(s);
        if (p == null) return;
        if (a.length >= 2) {
            Gem g = Gems.byId(a[1]);
            if (g == null) { Msg.err(s, "No gem called '" + a[1] + "'. Use /gems config for the full menu."); return; }
            ConfigGui.openGem(p, g);
            return;
        }
        ConfigGui.openHome(p);
    }

    // ------------------------------------------------------------------------------ admin
    private void adminCommand(CommandSender s, String sub, String[] a) {
        switch (sub) {
            case "reload" -> { pl().reloadConfig(); GemConfig.load(); Fx.setDensity(pl().getConfig().getDouble("fx.density", 1.0)); Msg.ok(s, "Configuration reloaded (config.yml and gems.yml)."); }
            case "give" -> give(s, a);
            case "tier", "pristine" -> {
                if (a.length < 3) { Msg.err(s, "Usage: /gems " + sub + " <player> <value>"); return; }
                Player t = Bukkit.getPlayerExact(a[1]);
                GemState st = t == null ? null : pl().active(t);
                if (st == null) { Msg.err(s, "That player is not holding a gem in their offhand."); return; }
                int v = parse(a[2], Integer.MIN_VALUE);
                if (v == Integer.MIN_VALUE) { Msg.err(s, "Value must be a number."); return; }
                GemState next = sub.equals("tier") ? st.withTier(Math.max(1, Math.min(3, v))) : st.withPristine(Math.max(-3, Math.min(3, v)));
                ItemStack off = t.getInventory().getItemInOffHand().clone();
                GemItems.write(off, next);
                t.getInventory().setItemInOffHand(off);
                Msg.ok(s, t.getName() + "'s gem is now Tier " + Txt.roman(next.tier()) + ", pristine " + GemItems.signed(next.pristine()) + ".");
            }
            case "allowance" -> {
                if (a.length < 3) { Msg.err(s, "Usage: /gems allowance <player> <amount>"); return; }
                Player t = Bukkit.getPlayerExact(a[1]);
                if (t == null) { Msg.err(s, "Player not found."); return; }
                int n = Math.max(1, Math.min(9, parse(a[2], 1)));
                pl().getConfig().set("limits." + t.getUniqueId(), n);
                pl().saveConfig();
                Msg.ok(s, t.getName() + " may now carry " + n + " gem(s).");
            }
            case "nocooldown", "nocd" -> {
                Player t = a.length > 1 ? Bukkit.getPlayerExact(a[1]) : (s instanceof Player p ? p : null);
                if (t == null) { Msg.err(s, "Player not found."); return; }
                boolean on = pl().toggleNoCooldown(t);
                Msg.ok(s, "Cooldown bypass for " + t.getName() + ": " + (on ? "ON" : "OFF"));
            }
            case "resetcd" -> {
                Player t = a.length > 1 ? Bukkit.getPlayerExact(a[1]) : (s instanceof Player p ? p : null);
                GemState st = t == null ? null : pl().active(t);
                if (st == null) { Msg.err(s, "That player is not holding a gem."); return; }
                Cooldowns.reset(t.getUniqueId(), st.token());
                Msg.ok(s, "Cooldowns cleared for " + t.getName() + ".");
            }
            default -> { }
        }
    }

    private void give(CommandSender s, String[] a) {
        if (a.length < 2) { Msg.err(s, "Usage: /gems give <gem|item> [player] [tier|amount] [pristine]"); return; }
        String what = a[1].toLowerCase(Locale.ROOT);
        Player t = a.length > 2 ? Bukkit.getPlayerExact(a[2]) : (s instanceof Player p ? p : null);
        if (t == null) { Msg.err(s, "Player not found."); return; }
        ItemStack item;
        Gem g = Gems.byId(what);
        if (g != null) {
            int tier = Math.max(1, Math.min(3, a.length > 3 ? parse(a[3], 1) : 1));
            int pr = Math.max(-3, Math.min(3, a.length > 4 ? parse(a[4], 0) : 0));
            item = GemItems.make(g, tier, pr, GemItems.newToken());
        } else {
            GemItems.Utility u = utility(what);
            if (u == null) { Msg.err(s, "Unknown gem or item '" + what + "'."); return; }
            item = GemItems.utility(u);
            item.setAmount(Math.max(1, Math.min(64, a.length > 3 ? parse(a[3], 1) : 1)));
        }
        t.getInventory().addItem(item).values().forEach(rest -> t.getWorld().dropItemNaturally(t.getLocation(), rest));
        Msg.ok(s, "Gave " + (g != null ? g.name + " gem" : what) + " to " + t.getName() + ".");
    }

    private static GemItems.Utility utility(String name) {
        return switch (name) {
            case "upgrader", "upgrade" -> GemItems.Utility.UPGRADER;
            case "energy", "bottle" -> GemItems.Utility.ENERGY;
            case "repair", "kit" -> GemItems.Utility.REPAIR;
            case "restoration", "core" -> GemItems.Utility.RESTORATION;
            case "trader", "token" -> GemItems.Utility.TRADER;
            default -> null;
        };
    }

    // ------------------------------------------------------------------------------ trust & toggles
    private void trust(CommandSender s, String[] a, boolean add) {
        Player p = player(s);
        if (p == null) return;
        if (a.length < 1) { Msg.err(p, "Usage: /" + (add ? "trust" : "untrust") + " <player>"); return; }
        Player t = Bukkit.getPlayerExact(a[0]);
        if (t == null) { Msg.err(p, "That player is not online."); return; }
        if (t.equals(p)) { Msg.warn(p, "You are always safe from your own abilities."); return; }
        String path = "trusted." + p.getUniqueId();
        List<String> list = new ArrayList<>(pl().getConfig().getStringList(path));
        String id = t.getUniqueId().toString();
        if (add) {
            if (list.contains(id)) { Msg.warn(p, t.getName() + " is already trusted."); return; }
            list.add(id);
            Msg.ok(p, "Your abilities will no longer harm " + t.getName() + ".");
            Msg.info(t, p.getName() + " trusts you.");
        } else {
            if (!list.remove(id)) { Msg.warn(p, t.getName() + " was not trusted."); return; }
            Msg.ok(p, t.getName() + " is no longer trusted.");
        }
        pl().getConfig().set(path, list);
        pl().saveConfig();
    }

    private void trustList(CommandSender s) {
        Player p = player(s);
        if (p == null) return;
        List<String> list = pl().getConfig().getStringList("trusted." + p.getUniqueId());
        Msg.header(p, "trusted players", Txt.WARN, 0xFFC857);
        if (list.isEmpty()) Msg.line(p, Txt.t("  Nobody yet. Use /trust <player>.", Txt.MUTED));
        for (String id : list) {
            try {
                UUID u = UUID.fromString(id);
                String name = Bukkit.getOfflinePlayer(u).getName();
                Msg.line(p, Txt.join(Txt.t("  › ", Txt.DIM), Txt.t(name == null ? id : name, Txt.WHITE), Txt.t(Bukkit.getPlayer(u) != null ? "   online" : "", Txt.GOOD)));
            } catch (IllegalArgumentException ignored) { }
        }
        Msg.footer(p);
    }

    private void toggle(CommandSender s, String[] a) {
        Player p = player(s);
        if (p == null) return;
        String what = a.length > 0 ? a[0].toLowerCase(Locale.ROOT) : "";
        switch (what) {
            case "hotkeys" -> { boolean on = !Controls.hotkeys(p); Controls.setHotkeys(p, on); Msg.ok(p, "Hotkeys " + (on ? "enabled: F / ⇧F / hold ⇧ then F." : "disabled: F swaps hands as normal.")); }
            case "hud", "ability" -> { boolean on = !Controls.hud(p); Controls.setHud(p, on); Msg.ok(p, "Action-bar HUD " + (on ? "enabled." : "disabled.")); }
            default -> Msg.err(p, "Usage: /toggle <hotkeys|hud>");
        }
    }

    // ------------------------------------------------------------------------------ tab completion
    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String label, String[] a) {
        List<String> out = new ArrayList<>();
        String name = cmd.getName().toLowerCase(Locale.ROOT);
        String cur = a.length == 0 ? "" : a[a.length - 1].toLowerCase(Locale.ROOT);
        switch (name) {
            case "ability" -> { if (a.length == 1) out.addAll(List.of("1", "2", "3")); }
            case "trust", "untrust" -> { if (a.length == 1) for (Player p : Bukkit.getOnlinePlayers()) out.add(p.getName()); }
            case "toggle" -> { if (a.length == 1) out.addAll(List.of("hotkeys", "hud")); }
            case "gem" -> {
                if (a.length == 1) {
                    out.addAll(List.of("menu", "help", "list", "info", "status", "recipes"));
                    if (admin(s)) out.addAll(List.of("config", "give", "tier", "pristine", "allowance", "nocooldown", "resetcd", "reload"));
                    for (Gem g : Gems.all()) out.add(g.id);
                } else if (a.length == 2) {
                    String sub = a[0].toLowerCase(Locale.ROOT);
                    switch (sub) {
                        case "info" -> { for (Gem g : Gems.all()) out.add(g.id); }
                        case "config", "settings" -> { if (admin(s)) { out.add("reset"); for (Gem g : Gems.all()) out.add(g.id); } }
                        case "help" -> out.addAll(List.of("1", "2", "3", "4"));
                        case "give" -> { for (Gem g : Gems.all()) out.add(g.id); out.addAll(List.of("upgrader", "energy", "repair", "restoration", "trader")); }
                        case "tier", "pristine", "allowance", "nocooldown", "nocd", "resetcd" -> { for (Player p : Bukkit.getOnlinePlayers()) out.add(p.getName()); }
                        default -> { }
                    }
                } else if (a.length == 3) {
                    String sub = a[0].toLowerCase(Locale.ROOT);
                    if (sub.equals("give")) for (Player p : Bukkit.getOnlinePlayers()) out.add(p.getName());
                    if ((sub.equals("config") || sub.equals("settings")) && a[1].equalsIgnoreCase("reset") && admin(s)) { out.add("all"); for (Gem g : Gems.all()) out.add(g.id); }
                    if (sub.equals("tier")) out.addAll(List.of("1", "2", "3"));
                    if (sub.equals("pristine")) out.addAll(List.of("-3", "-2", "-1", "0", "1", "2", "3"));
                    if (sub.equals("allowance")) out.addAll(List.of("1", "2", "3"));
                } else if (a.length == 4 && a[0].equalsIgnoreCase("give")) out.addAll(List.of("1", "2", "3"));
            }
            default -> { }
        }
        out.removeIf(x -> !x.toLowerCase(Locale.ROOT).startsWith(cur));
        return out;
    }
}
