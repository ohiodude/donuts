package com.donut.module;

import com.donut.render.WorldDraw;
import com.donut.setting.*;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Matrix4fc;

/** Shared scanning + rendering + customization for block-entity highlighters. */
public abstract class FinderModule extends Module {
	public record Target(int kind, BlockPos pos, AABB box) {}

	// ---- Render ----
	protected final ModeSetting mode = add(new ModeSetting("Render mode", "Outline + Fill", "Outline", "Fill", "Outline + Fill", "Corners").group("Render"));
	protected final NumberSetting outlineOpacity = add(new NumberSetting("Outline opacity", 0, 100, 1, 90, "%").group("Render"));
	protected final NumberSetting fillOpacity = add(new NumberSetting("Fill opacity", 0, 100, 1, 18, "%").group("Render")
		.when(() -> mode.is("Fill") || mode.is("Outline + Fill")));
	protected final NumberSetting thickness = add(new NumberSetting("Outline width", 0.005, 0.1, 0.005, 0.02, "").group("Render")
		.when(() -> !mode.is("Fill")));
	protected final NumberSetting cornerLength = add(new NumberSetting("Corner length", 10, 50, 1, 30, "%").group("Render")
		.when(() -> mode.is("Corners")));
	protected final NumberSetting expand = add(new NumberSetting("Box size offset", -0.05, 0.25, 0.005, 0.002, "").group("Render"));
	protected final BoolSetting exactShape = add(new BoolSetting("Exact block shape", true).group("Render"));

	// ---- Color ----
	protected final ModeSetting colorMode = add(new ModeSetting("Color mode", "Per type", "Per type", "Single", "Rainbow", "Distance").group("Color"));
	protected final ColorSetting singleColor = add(new ColorSetting("Color", 0x5B7CFA).group("Color").when(() -> colorMode.is("Single")));
	protected final NumberSetting rainbowSpeed = add(new NumberSetting("Rainbow speed", 0.5, 5, 0.1, 1.5, "x").group("Color")
		.when(() -> colorMode.is("Rainbow")));
	protected final ColorSetting nearColor = add(new ColorSetting("Near color", 0x4DFF88).group("Color").when(() -> colorMode.is("Distance")));
	protected final ColorSetting farColor = add(new ColorSetting("Far color", 0xFF4D6A).group("Color").when(() -> colorMode.is("Distance")));

	// ---- Behavior ----
	protected final BoolSetting throughWalls = add(new BoolSetting("Through walls", true).group("Behavior"));
	protected final NumberSetting range = add(new NumberSetting("Range", 8, 256, 4, 96, " blocks").group("Behavior"));
	protected final BoolSetting fade = add(new BoolSetting("Fade with distance", false).group("Behavior"));
	protected final BoolSetting pulse = add(new BoolSetting("Pulse", false).group("Behavior"));
	protected final NumberSetting pulseSpeed = add(new NumberSetting("Pulse speed", 0.2, 4, 0.1, 1.0, " Hz").group("Behavior")
		.when(() -> pulse.get()));
	protected final NumberSetting scanInterval = add(new NumberSetting("Scan interval", 2, 100, 1, 20, " ticks").group("Behavior"));

	private volatile List<Target> targets = List.of();

	protected void setTargets(List<Target> list) {
		targets = list;
	}
	private int tickCounter;

	protected FinderModule(String id, String name, String description, String category, String icon) {
		super(id, name, description, category, icon);
	}

	/** Return the kind index for this block entity, or -1 to ignore it. */
	protected abstract int kindOf(BlockEntity be);

	protected abstract int typeColor(int kind);

	@Override
	public void onDisable() {
		targets = List.of();
	}

	@Override
	public void onTick(Minecraft mc) {
		if (!enabled) return;
		ClientLevel level = mc.level;
		LocalPlayer player = mc.player;
		if (level == null || player == null) {
			targets = List.of();
			return;
		}
		if (tickCounter++ % Math.max(1, scanInterval.getInt()) != 0) return;

		double r = range.get();
		double r2 = r * r;
		BlockPos pp = player.blockPosition();
		int pcx = pp.getX() >> 4, pcz = pp.getZ() >> 4;
		int cr = (int) Math.ceil(r / 16.0) + 1;
		boolean exact = exactShape.get();
		List<Target> found = new ArrayList<>();

		for (int dx = -cr; dx <= cr; dx++) {
			for (int dz = -cr; dz <= cr; dz++) {
				ChunkAccess access = level.getChunk(pcx + dx, pcz + dz, ChunkStatus.FULL, false);
				// getBlockEntities() is declared on LevelChunk, not ChunkAccess.
				if (!(access instanceof LevelChunk chunk)) continue;
				for (BlockEntity be : chunk.getBlockEntities().values()) {
					BlockPos pos = be.getBlockPos();
					if (pos.distSqr(pp) > r2) continue;
					int kind = kindOf(be);
					if (kind < 0) continue;
					AABB box = new AABB(pos);
					if (exact) {
						BlockState st = be.getBlockState();
						VoxelShape shape = st.getShape(level, pos);
						if (!shape.isEmpty()) box = shape.bounds().move(pos);
					}
					found.add(new Target(kind, pos, box));
				}
			}
		}
		targets = found;
	}

	/** Called every frame from the world render event. Coordinates are absolute; the matrix is camera-relative. */
	public void render(Vec3 cam, Matrix4fc m) {
		List<Target> list = targets;
		if (list.isEmpty()) return;

		boolean through = throughWalls.get();
		String md = mode.get();
		double maxRange = range.get();
		long now = System.currentTimeMillis();
		float pulseF = 1f;
		if (pulse.get()) pulseF = 0.65f + 0.35f * (float) Math.sin(now * 0.001 * pulseSpeed.get() * Math.PI * 2);

		boolean doFill = md.equals("Fill") || md.equals("Outline + Fill");
		boolean doOutline = md.equals("Outline") || md.equals("Outline + Fill");
		boolean doCorners = md.equals("Corners");

		for (Target t : list) {
			double dist = cam.distanceTo(t.box().getCenter());
			if (dist > maxRange) continue;

			int rgb = colorOf(t, dist, maxRange, now);
			float k = pulseF * (fade.get() ? (float) Math.max(0.15, 1.0 - dist / maxRange) : 1f);
			AABB b = t.box().inflate(expand.get());

			if (doFill) WorldDraw.fill(through, m, b, rgb, fillOpacity.percent() * k);
			if (doOutline) WorldDraw.outline(through, m, b, thickness.getFloat(), rgb, outlineOpacity.percent() * k);
			if (doCorners) WorldDraw.corners(through, m, b, thickness.getFloat(), cornerLength.percent(), rgb, outlineOpacity.percent() * k);
		}
	}

	private int colorOf(Target t, double dist, double maxRange, long now) {
		switch (colorMode.get()) {
			case "Single":
				return singleColor.rgb();
			case "Rainbow": {
				float h = (now % 10000L) / 10000f * (float) rainbowSpeed.get() + (t.pos().getX() + t.pos().getZ()) * 0.01f;
				h -= (float) Math.floor(h);
				return Color.HSBtoRGB(h, 0.7f, 1f) & 0xFFFFFF;
			}
			case "Distance": {
				float f = (float) Math.max(0, Math.min(1, dist / maxRange));
				return lerp(nearColor.rgb(), farColor.rgb(), f);
			}
			default:
				return typeColor(t.kind());
		}
	}

	private static int lerp(int a, int b, float t) {
		int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
		int g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
		int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
		return (r << 16) | (g << 8) | bl;
	}
}
