package com.donut.mixin;

import com.donut.render.HeldItemScaler;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
public class ItemInHandRendererMixin {
	// The three hooks below only observe the arguments (they return them unchanged); the scaling
	// itself happens in HeldItemScaler once all three are known.

	@ModifyVariable(method = "renderArmWithItem", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private PoseStack donut$pose(PoseStack poseStack) {
		HeldItemScaler.pose(poseStack);
		return poseStack;
	}

	@ModifyVariable(method = "renderArmWithItem", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private InteractionHand donut$hand(InteractionHand hand) {
		HeldItemScaler.hand(hand);
		return hand;
	}

	@ModifyVariable(method = "renderArmWithItem", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private ItemStack donut$stack(ItemStack stack) {
		HeldItemScaler.stack(stack);
		return stack;
	}

	@Inject(method = "renderArmWithItem", at = @At("RETURN"))
	private void donut$finish(CallbackInfo ci) {
		HeldItemScaler.finish();
	}
}
