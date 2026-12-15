package com.elementalgems.ui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import org.bukkit.command.CommandSender;

/** Consistent chat output: one prefix, one banner style, clickable command lines. */
public final class Msg {
    private Msg() { }

    public static Component prefix() {
        return Txt.join(Txt.grad("✦ " + Txt.caps("element gems"), true, 0x9B8CFF, 0x5CE1E6), Txt.t("  ›  ", Txt.DIM));
    }

    private static void say(CommandSender s, String text, int rgb) { s.sendMessage(Txt.join(prefix(), Txt.t(text, rgb))); }
    public static void info(CommandSender s, String text) { say(s, text, Txt.MUTED); }
    public static void ok(CommandSender s, String text) { say(s, text, Txt.GOOD); }
    public static void warn(CommandSender s, String text) { say(s, text, Txt.WARN); }
    public static void err(CommandSender s, String text) { say(s, text, Txt.BAD); }
    public static void line(CommandSender s, Component c) { s.sendMessage(c); }
    public static void blank(CommandSender s) { s.sendMessage(Component.empty()); }

    public static void header(CommandSender s, String title) { header(s, title, 0x9B8CFF, 0x5CE1E6); }

    public static void header(CommandSender s, String title, int from, int to) {
        s.sendMessage(Txt.join(Txt.grad("▬▬▬▬▬▬▬▬", false, 0x2B2F3F, from), Txt.t("  ", 0),
            Txt.grad("✦ " + Txt.caps(title), true, from, to), Txt.t("  ", 0), Txt.grad("▬▬▬▬▬▬▬▬", false, to, 0x2B2F3F)));
    }

    public static void footer(CommandSender s) { s.sendMessage(Txt.grad("▬".repeat(34), false, 0x2B2F3F, 0x5B6075, 0x2B2F3F)); }

    /** "  › /command   description" — click to put the command in chat. */
    public static Component cmd(String command, String desc, int accent) {
        return Txt.join(Txt.t("  › ", Txt.DIM), Txt.t(command, accent).clickEvent(ClickEvent.suggestCommand(command.split(" <")[0].split(" \\[")[0] + (command.contains("<") ? " " : "")))
            .hoverEvent(HoverEvent.showText(Txt.t("Click to use", Txt.MUTED))), Txt.t("   " + desc, Txt.MUTED));
    }

    public static Component key(String keys, String does, int accent) {
        return Txt.join(Txt.t("  ", 0), Txt.b(keys, accent), Txt.t("  ›  ", Txt.DIM), Txt.t(does, Txt.WHITE));
    }

    public static Component clickable(String text, int rgb, String command, String hover) {
        return Txt.t(text, rgb).clickEvent(ClickEvent.runCommand(command)).hoverEvent(HoverEvent.showText(Txt.t(hover, Txt.MUTED)));
    }
}
