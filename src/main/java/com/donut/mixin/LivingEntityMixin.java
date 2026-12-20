package com.donut.mixin;

import com.donut.module.Animations;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public class LivingEntityMixin {
	/** Slows the local player's swing animation. Only the animation: attack timing is separate. */
	@Inject(method = "getCurrentSwingDuration", at = @At("RETURN"), cancellable = true)
	private void donut$swingDuration(CallbackInfoReturnable<Integer> cir) {
		if ((Object) this == Minecraft.getInstance().player) {
			cir.setReturnValue(Animations.swingDuration(cir.getReturnValueI()));
		}
	}
}
