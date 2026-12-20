package com.donut.module;

import com.donut.setting.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.entity.TrialSpawnerBlockEntity;

public class SpawnerFinder extends FinderModule {
	private final BoolSetting monster = add(new BoolSetting("Monster spawners", true).group("Targets"));
	private final BoolSetting trial = add(new BoolSetting("Trial spawners", true).group("Targets"));
	private final ColorSetting monsterColor = add(new ColorSetting("Monster spawner color", 0xFF4D6A).group("Type colors")
		.when(() -> colorMode.is("Per type") && monster.get()));
	private final ColorSetting trialColor = add(new ColorSetting("Trial spawner color", 0x38BDF8).group("Type colors")
		.when(() -> colorMode.is("Per type") && trial.get()));

	public SpawnerFinder() {
		super("spawnerfinder", "SpawnerFinder", "Monster & trial spawners", "Spawners", "grid");
	}

	@Override
	protected int kindOf(BlockEntity be) {
		if (be instanceof SpawnerBlockEntity) return monster.get() ? 0 : -1;
		if (be instanceof TrialSpawnerBlockEntity) return trial.get() ? 1 : -1;
		return -1;
	}

	@Override
	protected int typeColor(int kind) {
		return kind == 0 ? monsterColor.rgb() : trialColor.rgb();
	}
}
