package com.donut.mixin;

import com.donut.module.Freecam;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class CameraMixin {
	@Shadow
	protected abstract void setPosition(double x, double y, double z);

	@Shadow
	protected abstract void setRotation(float yRot, float xRot);

	/** Force "detached" (third-person style) so the player model is drawn and the hand is hidden. */
	@ModifyVariable(method = "setup", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private boolean donut$forceDetached(boolean detached) {
		return detached || Freecam.isActive();
	}

	@Inject(method = "setup", at = @At("RETURN"))
	private void donut$freecam(CallbackInfo ci) {
		if (!Freecam.isActive()) return;
		float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
		Vec3 p = Freecam.position(partial);
		setPosition(p.x, p.y, p.z);
		setRotation(Freecam.yaw(), Freecam.pitch());
	}
}
