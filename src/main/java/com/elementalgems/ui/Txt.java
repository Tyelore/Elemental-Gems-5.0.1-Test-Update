package com.elementalgems.ui;

import com.elementalgems.fx.Fx;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;

import java.util.ArrayList;
import java.util.List;

/** Text helpers: theme colours, gradients, small caps, wrapping and progress bars. */
public final class Txt {
    private Txt() { }

    public static final int PRIMARY = 0x9B8CFF, ACCENT = 0x5CE1E6, GOOD = 0x7CFC9A, WARN = 0xFFD166,
        BAD = 0xFF6B6B, MUTED = 0x9AA0B4, DIM = 0x5B6075, WHITE = 0xFFFFFF, GOLD = 0xFFC857, INK = 0x2B2F3F;

    public static Component t(String s, int rgb) {
        return Component.text(s, TextColor.color(rgb)).decoration(TextDecoration.ITALIC, false);
    }

    public static Component b(String s, int rgb) {
        return Component.text(s, TextColor.color(rgb)).decorations(java.util.Map.of(TextDecoration.BOLD, TextDecoration.State.TRUE, TextDecoration.ITALIC, TextDecoration.State.FALSE));
    }

    public static Component join(Component... parts) {
        Component out = Component.empty().decoration(TextDecoration.ITALIC, false);
        for (Component c : parts) out = out.append(c);
        return out;
    }

    /** Per-character gradient across any number of colour stops. */
    public static Component grad(String s, boolean bold, int... stops) {
        Component out = Component.empty().decoration(TextDecoration.ITALIC, false);
        int len = Math.max(1, s.length() - 1);
        for (int i = 0; i < s.length(); i++) {
            double pos = (double) i / len * (stops.length - 1);
            int seg = Math.min(stops.length - 2, (int) pos);
            int rgb = stops.length == 1 ? stops[0] : Fx.lerp(stops[seg], stops[seg + 1], pos - seg);
            Component ch = Component.text(String.valueOf(s.charAt(i)), TextColor.color(rgb));
            out = out.append(bold ? ch.decoration(TextDecoration.BOLD, true) : ch);
        }
        return out;
    }

    private static final String SC_FROM = "abcdefghijklmnopqrstuvwxyz";
    private static final String SC_TO = "ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘǫʀꜱᴛᴜᴠᴡxʏᴢ";

    /** Small-caps lettering, the classic clean server look. */
    public static String caps(String s) {
        StringBuilder sb = new StringBuilder();
        for (char ch : s.toCharArray()) {
            int i = SC_FROM.indexOf(Character.toLowerCase(ch));
            sb.append(i >= 0 ? SC_TO.charAt(i) : ch);
        }
        return sb.toString();
    }

    public static String roman(int n) { return switch (n) { case 1 -> "Ⅰ"; case 2 -> "Ⅱ"; case 3 -> "Ⅲ"; default -> String.valueOf(n); }; }

    public static List<String> wrap(String text, int width) {
        List<String> out = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            if (line.length() > 0 && line.length() + 1 + word.length() > width) { out.add(line.toString()); line.setLength(0); }
            if (line.length() > 0) line.append(' ');
            line.append(word);
        }
        if (line.length() > 0) out.add(line.toString());
        return out;
    }

    public static List<Component> lore(String text, int width, int rgb) {
        List<Component> out = new ArrayList<>();
        for (String l : wrap(text, width)) out.add(t(l, rgb));
        return out;
    }

    public static String bar(double frac, int len) {
        int on = (int) Math.round(Math.max(0, Math.min(1, frac)) * len);
        return "▰".repeat(on) + "▱".repeat(len - on);
    }

    public static Component rule(int rgb, int len) { return t("▬".repeat(len), rgb); }
}
