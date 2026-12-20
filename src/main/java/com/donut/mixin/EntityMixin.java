package com.donut.mixin;

import com.donut.module.Freecam;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public class EntityMixin {
	/** Redirect mouse-look from the player to the freecam camera. */
	@Inject(method = "turn", at = @At("HEAD"), cancellable = true)
	private void donut$turn(double yRot, double xRot, CallbackInfo ci) {
		if (Freecam.isActive() && (Object) this == Minecraft.getInstance().player) {
			Freecam.turn(yRot, xRot);
			ci.cancel();
		}
	}
}
