package com.elementalgems;

import com.elementalgems.core.Caster;
import com.elementalgems.core.Conceal;
import com.elementalgems.core.Controls;
import com.elementalgems.core.Gem;
import com.elementalgems.core.GemConfig;
import com.elementalgems.core.GemItems;
import com.elementalgems.core.GemState;
import com.elementalgems.core.Gems;
import com.elementalgems.core.Mods;
import com.elementalgems.core.Recipes;
import com.elementalgems.core.StatusEngine;
import com.elementalgems.core.Summons;
import com.elementalgems.core.TempBlocks;
import com.elementalgems.fx.Disp;
import com.elementalgems.fx.Fx;
import com.elementalgems.gems.FoundryGems;
import com.elementalgems.gems.UmbralGems;
import com.elementalgems.listeners.CombatListener;
import com.elementalgems.listeners.ControlListener;
import com.elementalgems.listeners.GemRules;
import com.elementalgems.listeners.LifeListener;
import com.elementalgems.ui.Aura;
import com.elementalgems.ui.ConfigGui;
import com.elementalgems.ui.Hud;
import com.elementalgems.ui.Menus;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;

/** ElementGems 5.0 — bootstrap, configuration, trust and the main heartbeat. */
public final class ElementalGemsPlugin extends JavaPlugin {
    private static ElementalGemsPlugin instance;
    public static ElementalGemsPlugin get() { return instance; }

    private final Map<UUID, Gem> equipped = new HashMap<>();
    private final Set<UUID> noCooldown = new HashSet<>();
    private final Map<UUID, ItemStack> pendingReturns = new HashMap<>();
    private long tick;
    private boolean loopFault;

    @Override public void onEnable() {
        instance = this;
        saveDefaultConfig();
        GemConfig.load();
        Gems.init();
        Fx.setDensity(getConfig().getDouble("fx.density", 1.0));
        Disp.sweep();
        registerRecipes();
        for (var l : List.of(new GemRules(), new CombatListener(), new ControlListener(), new LifeListener(), new Menus(), new ConfigGui()))
            Bukkit.getPluginManager().registerEvents(l, this);
        Commands cmds = new Commands();
        for (String name : List.of("gem", "ability", "ultimate", "trust", "trustlist", "untrust", "toggle")) {
            PluginCommand pc = getCommand(name);
            if (pc != null) { pc.setExecutor(cmds); pc.setTabCompleter(cmds); }
        }
        Bukkit.getScheduler().runTaskTimer(this, this::heartbeat, 1L, 1L);
        getLogger().info("ElementGems " + getPluginMeta().getVersion() + " enabled: " + Gems.all().size() + " gems, " + (Gems.all().size() * 3) + " abilities, " + Gems.all().size() + " passives.");
    }

    @Override public void onDisable() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            Gem g = equipped.get(p.getUniqueId());
            if (g != null) try { g.onUnequip(p); } catch (Throwable ignored) { }
            Aura.remove(p);
            StatusEngine.clearAll(p);
            Mods.clearAll(p);
            Conceal.reveal(p);
            p.resetPlayerTime();
        }
        equipped.clear();
        StatusEngine.wipe();
        Summons.clearAll();
        TempBlocks.restoreAll();
        Aura.clearAll();
        Conceal.clearAll();
        UmbralGems.cleanupAll();
        FoundryGems.cleanupAll();
        Disp.killAll();
        instance = null;
    }

    // ------------------------------------------------------------------------------ recipes
    private void registerRecipes() {
        for (Recipes.R r : Recipes.all()) {
            NamespacedKey key = new NamespacedKey(this, r.id());
            Bukkit.removeRecipe(key);
            ShapedRecipe recipe = new ShapedRecipe(key, GemItems.utility(r.utility()));
            recipe.shape(r.shape());
            r.ingredients().forEach(recipe::setIngredient);
            Bukkit.addRecipe(recipe);
        }
    }

    // ------------------------------------------------------------------------------ state helpers
    /** The gem in the offhand, whatever its condition (or null). */
    public GemState active(Player p) { return GemItems.read(p.getInventory().getItemInOffHand()); }

    /** The gem definition currently channelled by the player — null when there is none or it is broken. */
    public Gem gemOf(Player p) {
        GemState st = active(p);
        if (st == null || st.broken()) return null;
        Gem g = Gems.byId(st.id());
        return g != null && GemConfig.gemEnabled(g.id) ? g : null;
    }

    public boolean isTrusted(Player owner, Player target) {
        return getConfig().getStringList("trusted." + owner.getUniqueId()).contains(target.getUniqueId().toString());
    }

    public int gemLimit(UUID id) { return Math.max(1, getConfig().getInt("limits." + id, getConfig().getInt("default-gem-limit", 1))); }

    public int countGems(Player p) {
        int total = 0;
        for (ItemStack it : p.getInventory().getStorageContents()) if (GemItems.isGem(it)) total += it.getAmount();
        ItemStack off = p.getInventory().getItemInOffHand();
        if (GemItems.isGem(off)) total += off.getAmount();
        return total;
    }

    public boolean hasNoCooldown(Player p) { return noCooldown.contains(p.getUniqueId()); }
    public boolean toggleNoCooldown(Player p) { return noCooldown.add(p.getUniqueId()) || !noCooldown.remove(p.getUniqueId()); }
    public Map<UUID, ItemStack> pendingReturns() { return pendingReturns; }

    /** Detach the equipped-gem record so the heartbeat re-equips (and re-applies passives) on the next pass. */
    public void forceUnequip(Player p) {
        Gem g = equipped.remove(p.getUniqueId());
        if (g != null) try { g.onUnequip(p); } catch (Throwable t) { getLogger().log(Level.WARNING, "onUnequip failed", t); }
        Aura.remove(p);
    }

    public void forgetPlayer(UUID id) {
        equipped.remove(id);
        Hud.forget(id);
        Controls.forget(id);
        Caster.forget(id);
    }

    // ------------------------------------------------------------------------------ heartbeat
    private void heartbeat() {
        tick++;
        try {
            StatusEngine.tick();
            if (tick % 5 == 0) Conceal.tick();
            if (tick % 12000 == 0) com.elementalgems.core.Cooldowns.purge();
            if (tick % 2 != 0) return;
            boolean slow = tick % 10 == 0, hud = tick % 4 == 0;
            for (Player p : Bukkit.getOnlinePlayers()) tickPlayer(p, slow, hud);
            if (slow) Summons.tick();
        } catch (Throwable t) {
            if (!loopFault) { loopFault = true; getLogger().log(Level.SEVERE, "ElementGems heartbeat error (reported once)", t); }
        }
    }

    private void tickPlayer(Player p, boolean slow, boolean hud) {
        if (p.isDead()) return;
        UUID id = p.getUniqueId();
        GemState st = active(p);
        Gem found = st == null ? null : Gems.byId(st.id());
        Gem full = found != null && GemConfig.gemEnabled(found.id) ? found : null;   // operator-disabled gems are inert
        Gem live = full != null && !st.broken() ? full : null;
        Gem prev = equipped.get(id);
        if (live != prev) {
            if (prev != null) try { prev.onUnequip(p); } catch (Throwable t) { getLogger().log(Level.WARNING, "onUnequip failed", t); }
            if (live != null) { equipped.put(id, live); try { live.onEquip(p); } catch (Throwable t) { getLogger().log(Level.WARNING, "onEquip failed", t); } }
            else { equipped.remove(id); p.sendActionBar(Component.empty()); }
        }
        if (full == null) { Aura.remove(p); return; }
        if (live != null) {
            try { live.tickFast(p, st); if (slow) live.tick(p, st); }
            catch (Throwable t) { if (slow) getLogger().log(Level.WARNING, "Passive error in " + live.id, t); }
        }
        if (hud) Hud.update(p, full, st);
        Aura.update(p, full, st);
        if (slow && live != null && !Conceal.isHidden(p) && p.getVelocity().lengthSquared() > 0.02)
            Fx.dust(p.getLocation().add(0, 0.12, 0), full.rgb, 0.8f);
    }
}
