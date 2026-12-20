package com.donut.module;

import com.donut.setting.*;
import java.awt.Color;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * ESP for any block. The user picks which blocks to highlight; scanning is spread over several
 * ticks (a few chunks per tick) so it never causes a lag spike.
 */
public class BlockEsp extends FinderModule {
	public final BlockListSetting blocks = add(new BlockListSetting("Highlighted blocks",
		"minecraft:diamond_ore", "minecraft:deepslate_diamond_ore", "minecraft:ancient_debris").group("Blocks"));
	private final BoolSetting exposedOnly = add(new BoolSetting("Only exposed blocks", false).group("Blocks"));
	private final NumberSetting minY = add(new NumberSetting("Min height", -64, 320, 1, -64, "").group("Blocks"));
	private final NumberSetting maxY = add(new NumberSetting("Max height", -64, 320, 1, 320, "").group("Blocks"));
	private final NumberSetting chunksPerTick = add(new NumberSetting("Chunks scanned per tick", 1, 32, 1, 6, "").group("Blocks"));
	private final NumberSetting maxTargets = add(new NumberSetting("Max highlights", 100, 5000, 100, 1500, "").group("Blocks"));

	private final Map<Block, Integer> wanted = new HashMap<>();
	private final List<String> kindIds = new ArrayList<>();
	private int wantedVersion = -1;

	private final Map<Long, List<Target>> cache = new HashMap<>();
	private final ArrayDeque<Long> queue = new ArrayDeque<>();
	private int idleTicks;

	public BlockEsp() {
		super("blockesp", "BlockESP", "Highlight any blocks you choose", "ESP", "block");
		// Put the block-related settings at the top of the list.
		List<Setting> mine = new ArrayList<>(List.of(blocks, exposedOnly, minY, maxY, chunksPerTick, maxTargets));
		settings.removeAll(mine);
		settings.addAll(0, mine);
		range.set(64);
		scanInterval.set(20);
	}

	// ------------------------------------------------------------------ colors

	/** Sensible default color for a block id, used for "Per type" coloring and in the picker. */
	public static int colorFor(String id) {
		String s = id.toLowerCase();
		if (s.contains("diamond")) return 0x4DE8FF;
		if (s.contains("emerald")) return 0x2EE86B;
		if (s.contains("ancient_debris")) return 0xC2753A;
		if (s.contains("gold")) return 0xFFD84D;
		if (s.contains("iron")) return 0xE0B89A;
		if (s.contains("coal")) return 0x8A8A8A;
		if (s.contains("copper")) return 0xE8864D;
		if (s.contains("redstone")) return 0xFF3B3B;
		if (s.contains("lapis")) return 0x4A6BFF;
		if (s.contains("quartz")) return 0xF2EAD8;
		if (s.contains("obsidian")) return 0x8A4DFF;
		if (s.contains("spawner")) return 0xFF4D6A;
		return Color.HSBtoRGB((Math.abs(s.hashCode()) % 360) / 360f, 0.65f, 1f) & 0xFFFFFF;
	}

	@Override
	protected int typeColor(int kind) {
		if (kind < 0 || kind >= kindIds.size()) return 0xFFFFFF;
		return colorFor(kindIds.get(kind));
	}

	@Override
	protected int kindOf(BlockEntity be) {
		return -1; // unused: this module scans block states, not block entities
	}

	// ------------------------------------------------------------------ scanning

	@Override
	public void onDisable() {
		cache.clear();
		queue.clear();
		super.onDisable();
	}

	@Override
	public void onTick(Minecraft mc) {
		if (!enabled) return;
		ClientLevel level = mc.level;
		LocalPlayer player = mc.player;
		if (level == null || player == null) {
			cache.clear();
			queue.clear();
			setTargets(List.of());
			return;
		}

		if (blocks.version() != wantedVersion) {
			rebuildWanted();
			cache.clear();
			queue.clear();
			idleTicks = Integer.MAX_VALUE / 2;
			setTargets(List.of());
		}
		if (wanted.isEmpty()) return;

		boolean changed = false;
		if (queue.isEmpty() && ++idleTicks >= Math.max(1, scanInterval.getInt())) {
			idleTicks = 0;
			changed |= buildQueue(player);
		}

		boolean exposed = exposedOnly.get();
		boolean exact = exactShape.get();
		int lo = minY.getInt(), hi = maxY.getInt();
		int budget = chunksPerTick.getInt();
		while (budget-- > 0 && !queue.isEmpty()) {
			long key = queue.poll();
			int cx = (int) (key >> 32), cz = (int) key;
			ChunkAccess chunk = level.getChunk(cx, cz, ChunkStatus.FULL, false);
			if (chunk == null) {
				if (cache.remove(key) != null) changed = true;
				continue;
			}
			cache.put(key, scanChunk(level, chunk, cx, cz, exposed, exact, lo, hi));
			changed = true;
		}
		if (changed) publish(player);
	}

	private void rebuildWanted() {
		wanted.clear();
		kindIds.clear();
		for (Block b : BuiltInRegistries.BLOCK) {
			String id = BuiltInRegistries.BLOCK.getKey(b).toString();
			if (blocks.contains(id)) {
				wanted.put(b, kindIds.size());
				kindIds.add(id);
			}
		}
		wantedVersion = blocks.version();
	}

	/** Refills the work queue (nearest chunks first) and drops cached chunks that are now out of range. */
	private boolean buildQueue(LocalPlayer player) {
		BlockPos pp = player.blockPosition();
		int pcx = pp.getX() >> 4, pcz = pp.getZ() >> 4;
		int r = (int) Math.ceil(range.get() / 16.0) + 1;

		List<long[]> coords = new ArrayList<>();
		for (int dx = -r; dx <= r; dx++) {
			for (int dz = -r; dz <= r; dz++) {
				coords.add(new long[] {pack(pcx + dx, pcz + dz), (long) dx * dx + (long) dz * dz});
			}
		}
		coords.sort(Comparator.comparingLong(a -> a[1]));
		for (long[] c : coords) queue.add(c[0]);

		boolean removed = cache.keySet().removeIf(k -> {
			int cx = (int) (k >> 32), cz = (int) k.longValue();
			return Math.abs(cx - pcx) > r || Math.abs(cz - pcz) > r;
		});
		return removed;
	}

	private static long pack(int cx, int cz) {
		return ((long) cx << 32) | (cz & 0xFFFFFFFFL);
	}

	private List<Target> scanChunk(ClientLevel level, ChunkAccess chunk, int cx, int cz, boolean exposed, boolean exact, int lo, int hi) {
		List<Target> out = new ArrayList<>();
		LevelChunkSection[] sections = chunk.getSections();
		int minSection = level.dimensionType().minY() >> 4;
		BlockPos.MutableBlockPos scratch = new BlockPos.MutableBlockPos();

		for (int i = 0; i < sections.length; i++) {
			LevelChunkSection section = sections[i];
			if (section == null || section.hasOnlyAir() || !section.maybeHas(s -> wanted.containsKey(s.getBlock()))) continue;
			int baseY = (minSection + i) << 4;
			if (baseY + 15 < lo || baseY > hi) continue;

			for (int y = 0; y < 16; y++) {
				int wy = baseY + y;
				if (wy < lo || wy > hi) continue;
				for (int z = 0; z < 16; z++) {
					for (int x = 0; x < 16; x++) {
						BlockState state = section.getBlockState(x, y, z);
						Integer kind = wanted.get(state.getBlock());
						if (kind == null) continue;
						BlockPos pos = new BlockPos((cx << 4) + x, wy, (cz << 4) + z);
						if (exposed && !isExposed(level, pos, scratch)) continue;
						AABB box = new AABB(pos);
						if (exact) {
							VoxelShape shape = state.getShape(level, pos);
							if (!shape.isEmpty()) box = shape.bounds().move(pos);
						}
						out.add(new Target(kind, pos, box));
					}
				}
			}
		}
		return out;
	}

	private static boolean isExposed(ClientLevel level, BlockPos pos, BlockPos.MutableBlockPos scratch) {
		for (Direction d : Direction.values()) {
			BlockState n = level.getBlockState(scratch.setWithOffset(pos, d));
			if (n.isAir() || !n.getFluidState().isEmpty()) return true;
		}
		return false;
	}

	private void publish(LocalPlayer player) {
		List<Target> all = new ArrayList<>();
		for (List<Target> l : cache.values()) all.addAll(l);
		int cap = maxTargets.getInt();
		if (all.size() > cap) {
			BlockPos pp = player.blockPosition();
			all.sort(Comparator.comparingDouble(t -> t.pos().distSqr(pp)));
			all = new ArrayList<>(all.subList(0, cap));
		}
		setTargets(all);
	}
}
