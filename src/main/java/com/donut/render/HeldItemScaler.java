package com.donut.render;

import com.donut.module.Animations;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;

/**
 * Collects the three arguments of the first-person item renderer (pose stack, hand, item) from
 * separate mixin hooks, then scales the pose around the item's resting position once all three are
 * known. The mixin hooks may run in any order, so each one calls {@link #tryApply()}.
 */
public final class HeldItemScaler {
	private static PoseStack pose;
	private static InteractionHand hand;
	private static ItemStack stack;
	private static boolean done, scaled;

	private HeldItemScaler() {}

	public static void pose(PoseStack p) {
		pose = p;
		tryApply();
	}

	public static void hand(InteractionHand h) {
		hand = h;
		tryApply();
	}

	public static void stack(ItemStack s) {
		stack = s;
		tryApply();
	}

	private static void tryApply() {
		if (done || pose == null || hand == null || stack == null) return;
		done = true;

		float s = Animations.handScale(hand, stack);
		if (s < 0f) return;

		// Where vanilla places the item in view space (x mirrors with the arm side).
		var player = Minecraft.getInstance().player;
		boolean rightArm = player == null || player.getMainArm() == HumanoidArm.RIGHT;
		float side = ((hand == InteractionHand.MAIN_HAND) == rightArm) ? 1f : -1f;
		double px = side * 0.56, py = -0.52, pz = -0.72;

		pose.pushPose();
		pose.translate(px + Animations.offsetX(), py + Animations.offsetY(), pz - Animations.offsetZ());
		pose.scale(s, s, s);
		pose.translate(-px, -py, -pz);
		scaled = true;
	}

	/** Called when the vanilla method returns: undo our push and reset for the next hand. */
	public static void finish() {
		if (scaled && pose != null) pose.popPose();
		pose = null;
		hand = null;
		stack = null;
		done = false;
		scaled = false;
	}
}
