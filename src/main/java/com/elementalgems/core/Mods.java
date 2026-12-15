package com.elementalgems.core;

import com.elementalgems.ElementalGemsPlugin;
import com.elementalgems.fx.Sched;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.inventory.EquipmentSlotGroup;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Transient attribute modifiers — the backbone of every custom buff/debuff (no potion icons, no bubbles). */
public final class Mods {
    private Mods() { }

    private static final Map<String, Long> EXPIRY = new HashMap<>();

    private static NamespacedKey key(String id) { return new NamespacedKey(ElementalGemsPlugin.get(), id.toLowerCase(Locale.ROOT)); }

    public static void set(LivingEntity e, Attribute attr, String id, double amount, AttributeModifier.Operation op) {
        AttributeInstance inst = e.getAttribute(attr);
        if (inst == null) return;
        NamespacedKey k = key(id);
        inst.removeModifier(k);
        inst.addTransientModifier(new AttributeModifier(k, amount, op, EquipmentSlotGroup.ANY));
    }

    public static void setFor(LivingEntity e, Attribute attr, String id, double amount, AttributeModifier.Operation op, int ticks) {
        set(e, attr, id, amount, op);
        String ek = e.getUniqueId() + "|" + id + "|" + attr.getKey();
        long until = System.currentTimeMillis() + ticks * 50L;
        EXPIRY.put(ek, until);
        Sched.later(ticks, () -> {
            Long u = EXPIRY.get(ek);
            if (u != null && u <= System.currentTimeMillis() + 30L) { EXPIRY.remove(ek); clear(e, attr, id); }
        });
    }

    public static void clear(LivingEntity e, Attribute attr, String id) {
        AttributeInstance inst = e.getAttribute(attr);
        if (inst != null) inst.removeModifier(key(id));
    }

    /** Removes every modifier this plugin ever added to the entity. */
    public static void clearAll(LivingEntity e) {
        String ns = ElementalGemsPlugin.get().getName().toLowerCase(Locale.ROOT);
        for (Attribute a : Registry.ATTRIBUTE) {
            AttributeInstance inst = e.getAttribute(a);
            if (inst == null) continue;
            for (AttributeModifier m : new ArrayList<>(inst.getModifiers()))
                if (m.getKey().getNamespace().equals(ns)) inst.removeModifier(m);
        }
        EXPIRY.keySet().removeIf(k -> k.startsWith(e.getUniqueId().toString()));
    }

    public static double max(LivingEntity e) {
        AttributeInstance inst = e.getAttribute(Attribute.MAX_HEALTH);
        return inst == null ? 20.0 : inst.getValue();
    }
}
