package com.donut.module;

import com.donut.setting.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/**
 * Purely visual first-person tweaks: slower swing animation (mining / placing / attacking) and
 * smaller held items. Nothing here changes what the server sees: swing packets, attack timing and
 * block interaction are untouched.
 */
public class Animations extends Module {
	private static Animations instance;

	// ---- Swing ----
	private final BoolSetting slowSwing = add(new BoolSetting("Slow swing animation", true).group("Swing"));
	private final NumberSetting swingSlowdown = add(new NumberSetting("Swing slowdown", 1.0, 6.0, 0.1, 2.5, "x").group("Swing")
		.when(() -> slowSwing.get()));

	// ---- Held items ----
	private final BoolSetting smallItems = add(new BoolSetting("Smaller held items", true).group("Held items"));
	private final NumberSetting itemScale = add(new NumberSetting("Item size", 10, 100, 1, 45, "%").group("Held items")
		.when(() -> smallItems.get()));
	private final ModeSetting hands = add(new ModeSetting("Apply to", "Both hands", "Both hands", "Main hand", "Off hand").group("Held items")
		.when(() -> smallItems.get()));
	private final BoolSetting onlyItems = add(new BoolSetting("Only when holding an item", true).group("Held items")
		.when(() -> smallItems.get()));
	private final NumberSetting offsetX = add(new NumberSetting("Offset left / right", -1.0, 1.0, 0.01, 0.0, "").group("Held items")
		.when(() -> smallItems.get()));
	private final NumberSetting offsetY = add(new NumberSetting("Offset down / up", -1.0, 1.0, 0.01, 0.0, "").group("Held items")
		.when(() -> smallItems.get()));
	private final NumberSetting offsetZ = add(new NumberSetting("Offset away / closer", -1.0, 1.0, 0.01, 0.0, "").group("Held items")
		.when(() -> smallItems.get()));

	public Animations() {
		super("animations", "Animations", "Slower swings, smaller held items", "Visual", "sparkle");
		instance = this;
	}

	// ------------------------------------------------------------------ used by mixins

	/** Swing duration in ticks (vanilla is 6, modified by Haste / Mining Fatigue). */
	public static int swingDuration(int vanilla) {
		Animations a = instance;
		if (a == null || !a.enabled || !a.slowSwing.get()) return vanilla;
		return Math.max(1, Math.round((float) (vanilla * a.swingSlowdown.get())));
	}

	/** Returns the size multiplier to apply to this hand's item, or -1 when nothing should change. */
	public static float handScale(InteractionHand hand, ItemStack stack) {
		Animations a = instance;
		if (a == null || !a.enabled || !a.smallItems.get()) return -1f;
		if (a.onlyItems.get() && stack.isEmpty()) return -1f;
		if (a.hands.is("Main hand") && hand != InteractionHand.MAIN_HAND) return -1f;
		if (a.hands.is("Off hand") && hand != InteractionHand.OFF_HAND) return -1f;
		return a.itemScale.percent();
	}

	public static float offsetX() {
		return instance == null ? 0f : instance.offsetX.getFloat();
	}

	public static float offsetY() {
		return instance == null ? 0f : instance.offsetY.getFloat();
	}

	public static float offsetZ() {
		return instance == null ? 0f : instance.offsetZ.getFloat();
	}
}
