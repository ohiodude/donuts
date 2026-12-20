package com.donut.mixin;

import com.donut.module.Freecam;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(KeyMapping.class)
public class KeyMappingMixin {
	/** While Freecam is on, the game sees movement (and optionally attack/use) keys as released. */
	@Inject(method = "isDown", at = @At("HEAD"), cancellable = true)
	private void donut$isDown(CallbackInfoReturnable<Boolean> cir) {
		if (Freecam.blocks((KeyMapping) (Object) this)) cir.setReturnValue(false);
	}

	@Inject(method = "consumeClick", at = @At("HEAD"), cancellable = true)
	private void donut$consumeClick(CallbackInfoReturnable<Boolean> cir) {
		if (Freecam.blocks((KeyMapping) (Object) this)) cir.setReturnValue(false);
	}
}
