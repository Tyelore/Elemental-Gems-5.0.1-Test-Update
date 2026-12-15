package com.elementalgems.core;

/** An ability script. Return false when the cast failed (no valid target etc.) so the cooldown is refunded. */
@FunctionalInterface
public interface Cast { boolean run(Ctx c); }
