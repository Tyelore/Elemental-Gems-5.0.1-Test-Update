package com.elementalgems.listeners;

import com.elementalgems.ElementalGemsPlugin;
import com.elementalgems.core.Caster;
import com.elementalgems.core.Controls;
import com.elementalgems.core.Gem;
import com.elementalgems.core.GemItems;
import com.elementalgems.core.GemItems.Utility;
import com.elementalgems.core.GemState;
import com.elementalgems.core.Gems;
import com.elementalgems.core.StatusEngine;
import com.elementalgems.fx.Fx;
import com.elementalgems.fx.Sched;
import com.elementalgems.ui.Awakening;
import com.elementalgems.ui.Msg;
import com.elementalgems.ui.Txt;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Merchant;
import org.bukkit.inventory.MerchantRecipe;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;

/** Hotkeys (F / Shift+F / hold Shift then F), flight-toggle hooks and utility item use. */
public final class ControlListener implements Listener {
    private static ElementalGemsPlugin pl() { return ElementalGemsPlugin.get(); }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer();
        if (!GemItems.isGem(e.getMainHandItem()) || !Controls.hotkeys(p)) return;
        e.setCancelled(true);
        Caster.cast(p, !p.isSneaking() ? 1 : Controls.primed(p) ? 3 : 2);
    }

    @EventHandler
    public void onSneak(PlayerToggleSneakEvent e) { Controls.sneak(e.getPlayer(), e.isSneaking()); }

    @EventHandler(priority = EventPriority.HIGH)
    public void onFlight(PlayerToggleFlightEvent e) {
        Player p = e.getPlayer();
        if (!e.isFlying() || p.getGameMode() == GameMode.CREATIVE || p.getGameMode() == GameMode.SPECTATOR) return;
        Gem g = pl().gemOf(p);
        if (g != null && g.onFlightToggle(p)) e.setCancelled(true);
    }

    // ------------------------------------------------------------------ utility items
    private static void consume(Player p) {
        ItemStack h = p.getInventory().getItemInMainHand();
        ItemStack c = h.clone();
        c.setAmount(h.getAmount() - 1);
        p.getInventory().setItemInMainHand(c.getAmount() <= 0 ? null : c);
    }

    private static void setOffhand(Player p, GemState next) {
        ItemStack off = p.getInventory().getItemInOffHand().clone();
        GemItems.write(off, next);
        p.getInventory().setItemInOffHand(off);
    }

    private static void sparkle(Player p, Gem g, int rgb) {
        Location at = p.getLocation();
        Fx.play(at, "block.amethyst_block.resonate", 1.4f, 1.3f);
        Fx.play(at, "entity.player.levelup", 0.8f, 1.5f);
        Sched.loop(1, 14, i -> {
            Fx.helix(p.getLocation(), new Vector(0, 1, 0), 2.2, 0.9, 1.2, i * 0.6, 14, q -> Fx.fade(q, rgb, 0xFFFFFF, 1.1f));
            return p.isOnline();
        });
        Fx.spawn(Particle.END_ROD, at.clone().add(0, 1.2, 0), 24, 0.5, 0.8, 0.5, 0.05);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onUse(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK)) return;
        Utility u = GemItems.utilityOf(e.getItem());
        if (u == null) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        if (StatusEngine.attackLocked(p)) return;
        if (u == Utility.TRADER) { consume(p); openTrader(p); return; }
        GemState st = pl().active(p);
        if (st == null) { Msg.err(p, "Hold the gem you want to improve in your offhand."); return; }
        Gem g = Gems.byId(st.id());
        if (g == null) return;
        switch (u) {
            case UPGRADER -> {
                if (st.broken()) { Msg.err(p, "A broken gem cannot be upgraded. Use a Restoration Core."); return; }
                if (st.tier() >= 3) { Msg.warn(p, "This gem is already Tier Ⅲ."); return; }
                consume(p);
                GemState next = st.withTier(st.tier() + 1);
                setOffhand(p, next);
                sparkle(p, g, g.rgb);
                Msg.ok(p, g.name + " gem advanced to Tier " + Txt.roman(next.tier()) + " — " + g.ability(next.tier()).name() + " unlocked.");
                if (next.tier() >= 3) Awakening.play(p, g);
            }
            case ENERGY -> {
                if (st.pristine() < 0) { Msg.err(p, "Cracked gems need a Repair Kit first."); return; }
                if (st.pristine() >= 3) { Msg.warn(p, "This gem is already Perfect."); return; }
                consume(p);
                GemState next = st.withPristine(st.pristine() + 1);
                setOffhand(p, next);
                sparkle(p, g, 0x5CE1E6);
                Msg.ok(p, "Pristine raised to " + GemItems.signed(next.pristine()) + " (" + GemItems.conditionName(next.pristine()) + ").");
            }
            case REPAIR -> {
                if (st.broken()) { Msg.err(p, "This gem is broken. Use a Restoration Core."); return; }
                if (st.pristine() >= 0) { Msg.warn(p, "This gem has no cracks to repair."); return; }
                consume(p);
                GemState next = st.withPristine(st.pristine() + 1);
                setOffhand(p, next);
                sparkle(p, g, 0xFFD166);
                Msg.ok(p, "Gem repaired to " + GemItems.signed(next.pristine()) + " (" + GemItems.conditionName(next.pristine()) + ").");
            }
            case RESTORATION -> {
                if (!st.broken()) { Msg.warn(p, "This gem is not broken."); return; }
                consume(p);
                setOffhand(p, st.withPristine(0));
                sparkle(p, g, 0xFFC857);
                Msg.ok(p, "The core dissolves — your " + g.name + " gem is whole again.");
            }
            default -> { }
        }
    }

    private void openTrader(Player p) {
        Merchant m = Bukkit.createMerchant(Txt.grad(Txt.caps("elemental trader"), true, 0x7CFC9A, 0xFFD166));
        List<MerchantRecipe> offers = new ArrayList<>();
        offers.add(offer(Utility.ENERGY, pl().getConfig().getInt("trader.energy-price", 12)));
        offers.add(offer(Utility.REPAIR, pl().getConfig().getInt("trader.repair-price", 24)));
        offers.add(offer(Utility.RESTORATION, pl().getConfig().getInt("trader.restoration-price", 48)));
        m.setRecipes(offers);
        p.openMerchant(m, true);
        Fx.play(p.getLocation(), "entity.villager.trade", 1f, 1.2f);
    }

    private static MerchantRecipe offer(Utility u, int emeralds) {
        MerchantRecipe r = new MerchantRecipe(GemItems.utility(u), 0, 9999, false);
        r.addIngredient(new ItemStack(Material.EMERALD, Math.max(1, Math.min(64, emeralds))));
        return r;
    }
}
