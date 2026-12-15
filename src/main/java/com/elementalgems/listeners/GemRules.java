package com.elementalgems.listeners;

import com.elementalgems.ElementalGemsPlugin;
import com.elementalgems.core.GemItems;
import com.elementalgems.core.TempBlocks;
import com.elementalgems.ui.ConfigGui;
import com.elementalgems.ui.Menus;
import com.elementalgems.ui.Msg;
import org.bukkit.GameMode;
import org.bukkit.entity.Item;
import org.bukkit.entity.ItemFrame;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDispenseEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.ItemDespawnEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

/** Binding rules: gems cannot be dropped, stored, crafted with, or stacked beyond the player's limit. Temporary blocks stay intact. */
public final class GemRules implements Listener {
    private static ElementalGemsPlugin pl() { return ElementalGemsPlugin.get(); }

    private static boolean gem(ItemStack it) { return it != null && GemItems.isGem(it); }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent e) {
        if (!gem(e.getItemDrop().getItemStack()) || e.getPlayer().getGameMode() == GameMode.CREATIVE) return;
        e.setCancelled(true);
        Msg.warn(e.getPlayer(), "Gems are bound to you and cannot be dropped.");
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent e) {
        ItemStack stack = e.getItem().getItemStack();
        if (!gem(stack)) return;
        if (!(e.getEntity() instanceof Player p)) { e.setCancelled(true); return; }
        if (pl().countGems(p) + stack.getAmount() > pl().gemLimit(p.getUniqueId())) {
            e.setCancelled(true);
            Msg.warn(p, "You can only carry " + pl().gemLimit(p.getUniqueId()) + " gem(s).");
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDespawn(ItemDespawnEvent e) { if (gem(e.getEntity().getItemStack())) e.setCancelled(true); }

    @EventHandler(ignoreCancelled = true)
    public void onItemHurt(EntityDamageEvent e) { if (e.getEntity() instanceof Item it && gem(it.getItemStack())) e.setCancelled(true); }

    @EventHandler(ignoreCancelled = true)
    public void onCraft(PrepareItemCraftEvent e) {
        for (ItemStack it : e.getInventory().getMatrix()) if (gem(it)) { e.getInventory().setResult(null); return; }
    }

    @EventHandler(ignoreCancelled = true)
    public void onHopper(InventoryMoveItemEvent e) { if (gem(e.getItem())) e.setCancelled(true); }

    @EventHandler(ignoreCancelled = true)
    public void onDispense(BlockDispenseEvent e) { if (gem(e.getItem())) e.setCancelled(true); }

    @EventHandler(ignoreCancelled = true)
    public void onFrame(PlayerInteractEntityEvent e) {
        if (!(e.getRightClicked() instanceof ItemFrame)) return;
        Player p = e.getPlayer();
        if (gem(p.getInventory().getItemInMainHand()) || gem(p.getInventory().getItemInOffHand())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onStand(PlayerArmorStandManipulateEvent e) { if (gem(e.getPlayerItem()) || gem(e.getArmorStandItem())) e.setCancelled(true); }

    private static boolean bundle(ItemStack it) { return it != null && it.getType().name().endsWith("BUNDLE"); }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onClick(InventoryClickEvent e) {
        Inventory top = e.getView().getTopInventory();
        if (Menus.isMenu(top) || ConfigGui.isGui(top) || !(e.getWhoClicked() instanceof Player p) || p.getGameMode() == GameMode.CREATIVE) return;
        ItemStack cursor = e.getCursor(), current = e.getCurrentItem();
        boolean playerView = top.getType() == InventoryType.CRAFTING;
        boolean clickedTop = e.getClickedInventory() != null && e.getClickedInventory().equals(top);
        boolean bad = false;
        if (gem(cursor) && (clickedTop || e.getSlotType() == org.bukkit.event.inventory.InventoryType.SlotType.ARMOR)) bad = true;
        if (gem(cursor) && bundle(current)) bad = true;
        if (gem(current) && bundle(cursor)) bad = true;
        if (e.isShiftClick() && gem(current) && !clickedTop && !playerView) bad = true;
        if (e.getClick() == org.bukkit.event.inventory.ClickType.NUMBER_KEY && (clickedTop || e.getSlotType() == org.bukkit.event.inventory.InventoryType.SlotType.ARMOR)) {
            if (gem(p.getInventory().getItem(e.getHotbarButton()))) bad = true;
        }
        if (bad) { e.setCancelled(true); Msg.warn(p, "Gems stay in your own inventory slots."); }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrag(InventoryDragEvent e) {
        Inventory top = e.getView().getTopInventory();
        if (Menus.isMenu(top) || ConfigGui.isGui(top) || !(e.getWhoClicked() instanceof Player p) || p.getGameMode() == GameMode.CREATIVE) return;
        if (!gem(e.getOldCursor())) return;
        boolean playerView = top.getType() == InventoryType.CRAFTING;
        for (int raw : e.getRawSlots()) if (raw < top.getSize() || (playerView && raw >= 5 && raw <= 8)) { e.setCancelled(true); return; }
    }

    // ------------------------------------------------------------------ temporary blocks stay put
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) { if (TempBlocks.isTemp(e.getBlock())) e.setCancelled(true); }

    @EventHandler(ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent e) { e.blockList().removeIf(TempBlocks::isTemp); }

    @EventHandler(ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent e) { e.blockList().removeIf(TempBlocks::isTemp); }

    @EventHandler(ignoreCancelled = true)
    public void onPistonOut(BlockPistonExtendEvent e) { if (e.getBlocks().stream().anyMatch(TempBlocks::isTemp)) e.setCancelled(true); }

    @EventHandler(ignoreCancelled = true)
    public void onPistonIn(BlockPistonRetractEvent e) { if (e.getBlocks().stream().anyMatch(TempBlocks::isTemp)) e.setCancelled(true); }
}
