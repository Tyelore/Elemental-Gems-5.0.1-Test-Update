package com.elementalgems.ui;

import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;

/** Paged, clean chat help. */
public final class Help {
    private Help() { }

    public static final int PAGES = 3;

    public static void send(CommandSender s, int page, boolean admin) {
        int total = admin ? PAGES + 1 : PAGES;
        int pg = Math.max(1, Math.min(total, page));
        switch (pg) {
            case 1 -> controls(s);
            case 2 -> commands(s);
            case 3 -> progression(s);
            default -> adminPage(s);
        }
        Msg.blank(s);
        Component prev = pg > 1 ? Msg.clickable("« prev", Txt.ACCENT, "/gems help " + (pg - 1), "Previous page") : Txt.t("« prev", Txt.DIM);
        Component next = pg < total ? Msg.clickable("next »", Txt.ACCENT, "/gems help " + (pg + 1), "Next page") : Txt.t("next »", Txt.DIM);
        s.sendMessage(Txt.join(Txt.t("  ", 0), prev, Txt.t("    page " + pg + "/" + total + "    ", Txt.MUTED), next, Txt.t("      ", 0), Msg.clickable("[ open codex ]", 0xC77DFF, "/gems menu", "Open the Element Codex")));
        Msg.footer(s);
    }

    private static void controls(CommandSender s) {
        Msg.header(s, "help · controls");
        Msg.line(s, Txt.t("  Hold a gem in your OFFHAND to channel it. Passives are always on.", Txt.MUTED));
        Msg.blank(s);
        Msg.line(s, Msg.key("F", "Ability Ⅰ", Txt.GOOD));
        Msg.line(s, Msg.key("⇧ + F", "Ability Ⅱ   (Tier Ⅱ)", Txt.WARN));
        Msg.line(s, Msg.key("Hold ⇧ ~1s, then F", "Ultimate ✹   (Tier Ⅲ)", Txt.GOLD));
        Msg.blank(s);
        Msg.line(s, Txt.join(Txt.t("  Prefer commands?  ", Txt.MUTED), Txt.t("/ability 1", Txt.ACCENT), Txt.t("  ·  ", Txt.DIM), Txt.t("/ability 2", Txt.ACCENT), Txt.t("  ·  ", Txt.DIM), Txt.t("/ultimate", Txt.ACCENT)));
        Msg.blank(s);
        Msg.line(s, Txt.t("  ▸ The action bar shows every cooldown. ✔ means ready.", Txt.DIM));
        Msg.line(s, Txt.t("  ▸ Cooldowns belong to the gem, not to you.", Txt.DIM));
        Msg.line(s, Txt.t("  ▸ Trusted players are never hurt by your abilities.", Txt.DIM));
    }

    private static void commands(CommandSender s) {
        Msg.header(s, "help · commands");
        Msg.line(s, Txt.t("  Gems", Txt.WHITE));
        Msg.line(s, Msg.cmd("/gems menu", "open the Element Codex", Txt.ACCENT));
        Msg.line(s, Msg.cmd("/gems list", "every gem, sorted by role", Txt.ACCENT));
        Msg.line(s, Msg.cmd("/gems info <gem>", "full breakdown of one gem", Txt.ACCENT));
        Msg.line(s, Msg.cmd("/gems status", "your gem, tier and cooldowns", Txt.ACCENT));
        Msg.blank(s);
        Msg.line(s, Txt.t("  Casting", Txt.WHITE));
        Msg.line(s, Msg.cmd("/ability <1|2>", "cast an ability", Txt.GOOD));
        Msg.line(s, Msg.cmd("/ultimate", "cast your ultimate", Txt.GOLD));
        Msg.blank(s);
        Msg.line(s, Txt.t("  Friends & settings", Txt.WHITE));
        Msg.line(s, Msg.cmd("/trust <player>", "your abilities never harm them", Txt.WARN));
        Msg.line(s, Msg.cmd("/untrust <player>", "remove a trusted player", Txt.WARN));
        Msg.line(s, Msg.cmd("/trustlist", "who you trust", Txt.WARN));
        Msg.line(s, Msg.cmd("/toggle <hotkeys|hud>", "personal settings", Txt.WARN));
    }

    private static void progression(CommandSender s) {
        Msg.header(s, "help · progression");
        Msg.line(s, Txt.join(Txt.b("  Tiers  ", Txt.GOLD), Txt.t("Ⅰ → Ⅱ → Ⅲ", Txt.WHITE)));
        Msg.line(s, Txt.t("    Each Ability Upgrader unlocks the next ability. Tier Ⅲ awakens the", Txt.MUTED));
        Msg.line(s, Txt.t("    ultimate and crowns you with a floating halo.", Txt.MUTED));
        Msg.blank(s);
        Msg.line(s, Txt.join(Txt.b("  Pristine  ", Txt.ACCENT), Txt.t("-3 … +3", Txt.WHITE)));
        Msg.line(s, Txt.t("    Higher grades cool down faster (up to -12%). Cracked gems are slower.", Txt.MUTED));
        Msg.line(s, Txt.t("    At -3 the gem breaks and every ability is disabled.", Txt.MUTED));
        Msg.blank(s);
        Msg.line(s, Txt.b("  Items", Txt.WHITE));
        Msg.line(s, Txt.join(Txt.t("    ✦ Upgrader     ", 0xC77DFF), Txt.t("tier up", Txt.MUTED)));
        Msg.line(s, Txt.join(Txt.t("    ✧ Energy       ", 0x5CE1E6), Txt.t("+1 pristine (0 and up)", Txt.MUTED)));
        Msg.line(s, Txt.join(Txt.t("    ⚒ Repair Kit   ", 0xFFD166), Txt.t("+1 pristine on cracked gems", Txt.MUTED)));
        Msg.line(s, Txt.join(Txt.t("    ✹ Restoration  ", 0xFFC857), Txt.t("fix a broken gem", Txt.MUTED)));
        Msg.line(s, Txt.join(Txt.t("    ♙ Trader Token ", 0x7CFC9A), Txt.t("buy kits with emeralds", Txt.MUTED)));
        Msg.blank(s);
        Msg.line(s, Txt.t("  Dying to a player costs your gem one tier and one pristine grade.", Txt.DIM));
    }

    private static void adminPage(CommandSender s) {
        Msg.header(s, "help · admin", Txt.BAD, Txt.WARN);
        Msg.line(s, Msg.cmd("/gems give <gem> [player] [tier] [pristine]", "hand out a gem", Txt.WARN));
        Msg.line(s, Msg.cmd("/gems give <item> [player] [amount]", "upgrader · energy · repair · restoration · trader", Txt.WARN));
        Msg.line(s, Msg.cmd("/gems tier <player> <1-3>", "set offhand gem tier", Txt.WARN));
        Msg.line(s, Msg.cmd("/gems pristine <player> <-3..3>", "set offhand gem grade", Txt.WARN));
        Msg.line(s, Msg.cmd("/gems allowance <player> <n>", "gem carry limit", Txt.WARN));
        Msg.line(s, Msg.cmd("/gems nocooldown [player]", "toggle cooldown bypass", Txt.WARN));
        Msg.line(s, Msg.cmd("/gems resetcd [player]", "clear their gem cooldowns", Txt.WARN));
        Msg.line(s, Msg.cmd("/gems config", "settings GUI: gems, abilities, cooldowns, damage, duration", Txt.GOOD));
        Msg.line(s, Msg.cmd("/gems config <gem>", "jump straight to one gem's settings", Txt.GOOD));
        Msg.line(s, Msg.cmd("/gems config reset <gem|all>", "restore default gem values", Txt.GOOD));
        Msg.line(s, Msg.cmd("/gems reload", "re-read config.yml and gems.yml from disk", Txt.WARN));
    }
}
