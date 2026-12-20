package com.donut.module;

import com.donut.setting.*;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Detaches the camera from the player. The real player is frozen: movement keys, mouse-look and
 * (optionally) attack/use are masked in {@link com.donut.mixin.KeyMappingMixin} and
 * {@link com.donut.mixin.EntityMixin}, so nothing about the player changes server-side.
 */
public class Freecam extends Module {
	private static Freecam instance;

	/** True while Freecam itself reads the real key state (bypasses the key masking). */
	public static boolean reading;

	private final NumberSetting speed = add(new NumberSetting("Speed", 0.1, 4.0, 0.1, 0.8, " b/t").group("Movement"));
	private final NumberSetting boost = add(new NumberSetting("Sprint boost", 1, 5, 0.1, 2.0, "x").group("Movement"));
	private final NumberSetting vertical = add(new NumberSetting("Vertical speed", 0.25, 2.0, 0.05, 1.0, "x").group("Movement"));
	private final NumberSetting smoothing = add(new NumberSetting("Smoothing", 0, 90, 1, 35, "%").group("Movement"));
	private final BoolSetting blockInteractions = add(new BoolSetting("Block attack / use", true).group("Player"));

	private boolean running;
	private Vec3 pos = Vec3.ZERO, prevPos = Vec3.ZERO, vel = Vec3.ZERO;
	private float yaw, pitch;

	public Freecam() {
		super("freecam", "Freecam", "Detached camera, player stays put", "Camera", "camera");
		instance = this;
	}

	// ------------------------------------------------------------------ state used by mixins

	public static boolean isActive() {
		return instance != null && instance.enabled && instance.running;
	}

	public static Vec3 position(float partial) {
		Freecam f = instance;
		return new Vec3(
			f.prevPos.x + (f.pos.x - f.prevPos.x) * partial,
			f.prevPos.y + (f.pos.y - f.prevPos.y) * partial,
			f.prevPos.z + (f.pos.z - f.prevPos.z) * partial);
	}

	public static float yaw() {
		return instance.yaw;
	}

	public static float pitch() {
		return instance.pitch;
	}

	/** Mouse-look while active rotates the camera, not the player. */
	public static void turn(double yRot, double xRot) {
		Freecam f = instance;
		f.yaw += (float) yRot * 0.15f;
		f.pitch = Math.max(-90f, Math.min(90f, f.pitch + (float) xRot * 0.15f));
	}

	/** Should this key read as "not pressed" to the rest of the game? */
	public static boolean blocks(KeyMapping key) {
		if (!isActive() || reading) return false;
		Options o = Minecraft.getInstance().options;
		if (key == o.keyUp || key == o.keyDown || key == o.keyLeft || key == o.keyRight
			|| key == o.keyJump || key == o.keyShift || key == o.keySprint) return true;
		return instance.blockInteractions.get() && (key == o.keyAttack || key == o.keyUse || key == o.keyPickItem);
	}

	// ------------------------------------------------------------------ lifecycle

	@Override
	public boolean persistsEnabled() {
		return false; // never auto-start on launch
	}

	@Override
	public void onEnable() {
		start(Minecraft.getInstance());
	}

	@Override
	public void onDisable() {
		stop(Minecraft.getInstance());
	}

	private void start(Minecraft mc) {
		LocalPlayer p = mc.player;
		if (p == null) return;
		pos = prevPos = p.getEyePosition();
		vel = Vec3.ZERO;
		yaw = p.getYRot();
		pitch = p.getXRot();
		running = true;
	}

	private void stop(Minecraft mc) {
		running = false;
		// Clicks were swallowed while active; drop any queued ones so they don't fire afterwards.
		Options o = mc.options;
		while (o.keyAttack.consumeClick()) { }
		while (o.keyUse.consumeClick()) { }
		while (o.keyPickItem.consumeClick()) { }
	}

	@Override
	public void onTick(Minecraft mc) {
		if (!enabled) return;
		if (mc.player == null || mc.level == null) {
			enabled = false;
			running = false;
			return;
		}
		if (!running) start(mc);

		Options o = mc.options;
		boolean up, down, left, right, jump, shift, sprint;
		reading = true;
		try {
			up = o.keyUp.isDown();
			down = o.keyDown.isDown();
			left = o.keyLeft.isDown();
			right = o.keyRight.isDown();
			jump = o.keyJump.isDown();
			shift = o.keyShift.isDown();
			sprint = o.keySprint.isDown();
		} finally {
			reading = false;
		}

		double fwd = (up ? 1 : 0) - (down ? 1 : 0);
		double strafe = (left ? 1 : 0) - (right ? 1 : 0);
		double rise = ((jump ? 1 : 0) - (shift ? 1 : 0)) * vertical.get();

		double yr = Math.toRadians(yaw), pr = Math.toRadians(pitch);
		Vec3 forward = new Vec3(-Math.sin(yr) * Math.cos(pr), -Math.sin(pr), Math.cos(yr) * Math.cos(pr));
		Vec3 leftV = new Vec3(Math.cos(yr), 0, Math.sin(yr));

		Vec3 dir = forward.scale(fwd).add(leftV.scale(strafe));
		if (dir.lengthSqr() > 1) dir = dir.normalize();
		dir = dir.add(0, rise, 0);

		double s = speed.get() * (sprint ? boost.get() : 1.0);
		Vec3 target = dir.scale(s);
		double inertia = smoothing.get() / 100.0;
		vel = vel.add(target.subtract(vel).scale(1.0 - inertia));
		if (vel.lengthSqr() < 1.0E-6) vel = Vec3.ZERO;

		prevPos = pos;
		pos = pos.add(vel);
	}
}
