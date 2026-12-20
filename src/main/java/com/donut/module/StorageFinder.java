package com.donut.module;

import com.donut.setting.*;
import net.minecraft.world.level.block.entity.*;

public class StorageFinder extends FinderModule {
	private static final String[] NAMES = {"Chests", "Trapped chests", "Ender chests", "Barrels", "Shulker boxes", "Droppers", "Dispensers", "Hoppers"};
	private static final int[] DEFAULT_COLORS = {0xE8A33D, 0xE5484D, 0xA855F7, 0xB07A4A, 0xF472B6, 0x5B7CFA, 0x38BDF8, 0x9CA3AF};
	private static final boolean[] DEFAULT_ON = {true, true, false, true, true, true, false, false};

	private final BoolSetting[] enabledKinds = new BoolSetting[NAMES.length];
	private final ColorSetting[] colors = new ColorSetting[NAMES.length];

	public StorageFinder() {
		super("storagefinder", "StorageFinder", "Chests, shulkers & droppers", "Storage", "chest");
		for (int i = 0; i < NAMES.length; i++) {
			enabledKinds[i] = add(new BoolSetting(NAMES[i], DEFAULT_ON[i]).group("Targets"));
		}
		for (int i = 0; i < NAMES.length; i++) {
			final int idx = i;
			colors[i] = add(new ColorSetting(NAMES[i] + " color", DEFAULT_COLORS[i]).group("Type colors")
				.when(() -> colorMode.is("Per type") && enabledKinds[idx].get()));
		}
	}

	@Override
	protected int kindOf(BlockEntity be) {
		int kind;
		// Order matters: subclasses first.
		if (be instanceof TrappedChestBlockEntity) kind = 1;
		else if (be instanceof ChestBlockEntity) kind = 0;
		else if (be instanceof EnderChestBlockEntity) kind = 2;
		else if (be instanceof BarrelBlockEntity) kind = 3;
		else if (be instanceof ShulkerBoxBlockEntity) kind = 4;
		else if (be instanceof DropperBlockEntity) kind = 5;
		else if (be instanceof DispenserBlockEntity) kind = 6;
		else if (be instanceof HopperBlockEntity) kind = 7;
		else return -1;
		return enabledKinds[kind].get() ? kind : -1;
	}

	@Override
	protected int typeColor(int kind) {
		return colors[kind].rgb();
	}
}
