package com.donut.module;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;

public final class ModuleManager {
	private static final List<Module> MODULES = new ArrayList<>();

	private ModuleManager() {}

	public static void init() {
		MODULES.add(new StorageFinder());
		MODULES.add(new SpawnerFinder());
		MODULES.add(new BlockEsp());
		MODULES.add(new Animations());
		MODULES.add(new Freecam());
	}

	public static List<Module> all() {
		return MODULES;
	}

	public static void tick(Minecraft mc) {
		for (Module m : MODULES) {
			try {
				m.onTick(mc);
			} catch (Throwable t) {
				// A broken module must never crash the game: report once and switch it off.
				System.err.println("[Donut] " + m.name + " failed and was disabled: " + t);
				t.printStackTrace();
				m.enabled = false;
				try {
					m.onDisable();
				} catch (Throwable ignored) {
				}
			}
		}
	}

	public static int activeCount() {
		int n = 0;
		for (Module m : MODULES) if (m.enabled) n++;
		return n;
	}
}
