package com.elementalgems.listeners;

import com.elementalgems.ElementalGemsPlugin;
import com.elementalgems.core.Conceal;
import com.elementalgems.core.Gem;
import com.elementalgems.core.GemItems;
import com.elementalgems.core.GemState;
import com.elementalgems.core.Gems;
import com.elementalgems.core.Mods;
import com.elementalgems.core.StatusEngine;
import com.elementalgems.core.Summons;
import com.elementalgems.ui.Aura;
import com.elementalgems.ui.Msg;
import com.elementalgems.ui.Txt;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Iterator;
import java.util.UUID;

/** Join, quit, death and respawn: cleanup of temporary effects, and the PvP consequences for gems. */
public final class LifeListener implements Listener {
    private static ElementalGemsPlugin pl() { return ElementalGemsPlugin.get(); }

    private static void scrub(Player p) {
        pl().forceUnequip(p);
        StatusEngine.clearAll(p);
        Mods.clearAll(p);
        Conceal.reveal(p);
        Summons.killOwned(p.getUniqueId());
        Aura.remove(p);
        p.resetPlayerTime();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        Mods.clearAll(p);
        p.resetPlayerTime();
        Conceal.onJoin(p);
        giveBack(p);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        scrub(p);
        pl().forgetPlayer(p.getUniqueId());
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDeath(PlayerDeathEvent e) {
        Player victim = e.getEntity();
        scrub(victim);
        Player killer = victim.getKiller();
        if (killer == null || killer.equals(victim)) return;
        ItemStack held = victim.getInventory().getItemInOffHand();
        GemState st = GemItems.read(held);
        if (st == null) return;
        Gem g = Gems.byId(st.id());
        if (g == null) return;
        boolean lostTier = st.tier() > 1;
        GemState next = new GemState(st.id(), Math.max(1, st.tier() - 1), Math.max(-3, st.pristine() - 1), st.token());
        ItemStack updated = held.clone();
        GemItems.write(updated, next);
        victim.getInventory().setItemInOffHand(updated);
        if (lostTier) e.getDrops().add(GemItems.utility(GemItems.Utility.UPGRADER));
        if (!e.getKeepInventory()) {
            for (Iterator<ItemStack> it = e.getDrops().iterator(); it.hasNext(); ) {
                GemState ds = GemItems.read(it.next());
                if (ds != null && ds.token().equals(st.token())) it.remove();
            }
            victim.getInventory().setItemInOffHand(null);
            pl().pendingReturns().put(victim.getUniqueId(), updated.clone());
        }
        Msg.warn(victim, g.name + " gem  ·  Tier " + Txt.roman(st.tier()) + " → " + Txt.roman(next.tier()) + "  ·  Pristine " + GemItems.signed(st.pristine()) + " → " + GemItems.signed(next.pristine()) + (next.broken() ? "  (BROKEN)" : ""));
        Msg.info(killer, "You weakened " + victim.getName() + "'s " + g.name + " gem.");
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTaskLater(pl(), () -> giveBack(p), 2L);
    }

    private static void giveBack(Player p) {
        UUID id = p.getUniqueId();
        ItemStack back = pl().pendingReturns().remove(id);
        if (back == null) return;
        if (p.getInventory().getItemInOffHand().getType().isAir()) p.getInventory().setItemInOffHand(back);
        else p.getInventory().addItem(back).values().forEach(rest -> p.getWorld().dropItemNaturally(p.getLocation(), rest));
        Msg.info(p, "Your gem returned to you.");
    }
}
