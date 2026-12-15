package com.elementalgems.ui;

import com.elementalgems.ElementalGemsPlugin;
import com.elementalgems.core.Conceal;
import com.elementalgems.core.Cooldowns;
import com.elementalgems.core.Gem;
import com.elementalgems.core.GemItems;
import com.elementalgems.core.GemState;
import com.elementalgems.fx.Disp;
import com.elementalgems.fx.Fx;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** The Awakened halo: a floating gem with a slow orbit ring. Brighter and faster whenever the ultimate is ready. */
public final class Aura {
    private Aura() { }

    private static final Map<UUID, ItemDisplay> GEMS = new HashMap<>();
    private static long time;

    /** Called every 2 ticks for each player holding a gem. */
    public static void update(Player p, Gem g, GemState st) {
        String mode = ElementalGemsPlugin.get().getConfig().getString("fx.awakened-halo", "BOTH").toUpperCase(Locale.ROOT);
        boolean show = st.tier() >= 3 && !st.broken() && !mode.equals("OFF") && !p.isDead() && !Conceal.isHidden(p)
            && p.getGameMode() != GameMode.SPECTATOR && !p.isInvisible();
        if (!show) { remove(p); return; }
        time += 1;
        boolean ready = Cooldowns.remaining(p.getUniqueId(), st.token(), 3) <= 0;
        double t = time * 0.5;
        Location head = p.getLocation().add(0, p.getHeight() + 0.3, 0);
        if (mode.equals("DISPLAY") || mode.equals("BOTH")) {
            ItemDisplay d = GEMS.get(p.getUniqueId());
            if (d == null || !d.isValid() || d.getWorld() != p.getWorld()) {
                remove(p);
                d = Disp.item(head.clone().add(0, 0.7, 0), GemItems.make(g, 3, 3, "aura"), 0.62f, 0f, 0, true);
                if (d != null) { d.setBillboard(Display.Billboard.VERTICAL); GEMS.put(p.getUniqueId(), d); }
            }
            if (d != null) Disp.glide(d, head.clone().add(0, 0.72 + Math.sin(t * 0.22) * 0.06, 0), 2);
        }
        if (mode.equals("PARTICLES") || mode.equals("BOTH")) {
            int core = ready ? 0xFFFFFF : Fx.lerp(g.rgb, 0x2B2F3F, 0.35);
            double spin = t * (ready ? 0.55 : 0.22);
            Location ringC = head.clone().add(0, 0.38, 0);
            for (int i = 0; i < 7; i++) {
                double a = spin + i * Math.PI * 2 / 7;
                Fx.fade(ringC.clone().add(Math.cos(a) * 0.44, 0, Math.sin(a) * 0.44), g.rgb, core, ready ? 0.8f : 0.6f);
            }
            if (ready) {
                for (int k = 0; k < 3; k++) {
                    double a = -spin * 0.8 + k * Math.PI * 2 / 3;
                    Fx.spawn(Particle.END_ROD, head.clone().add(Math.cos(a) * 0.62, 0.55 + Math.sin(t * 0.3 + k) * 0.1, Math.sin(a) * 0.62), 1, 0, 0, 0, 0);
                }
                if (time % 8 == 0) Fx.spawn(Particle.END_ROD, head.clone().add(0, 0.9, 0), 1, 0.12, 0, 0.12, 0.01);
            }
        }
    }

    public static void remove(Player p) {
        ItemDisplay d = GEMS.remove(p.getUniqueId());
        if (d != null) Disp.kill(d);
    }

    public static void clearAll() {
        for (ItemDisplay d : new ArrayList<>(GEMS.values())) Disp.kill(d);
        GEMS.clear();
    }
}
