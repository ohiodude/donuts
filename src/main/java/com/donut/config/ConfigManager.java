package com.donut.config;

import com.donut.gui.Theme;
import com.donut.module.Module;
import com.donut.module.ModuleManager;
import com.donut.setting.Setting;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

public final class ConfigManager {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	private ConfigManager() {}

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("donut.json");
	}

	public static void load() {
		Path f = file();
		if (!Files.exists(f)) return;
		try {
			JsonObject root = JsonParser.parseString(Files.readString(f)).getAsJsonObject();
			JsonObject mods = root.has("modules") ? root.getAsJsonObject("modules") : new JsonObject();
			for (Module m : ModuleManager.all()) {
				if (!mods.has(m.id)) continue;
				JsonObject o = mods.getAsJsonObject(m.id);
				if (o.has("enabled") && m.persistsEnabled()) m.enabled = o.get("enabled").getAsBoolean();
				if (o.has("favorite")) m.favorite = o.get("favorite").getAsBoolean();
				if (o.has("settings")) loadSettings(m.settings, o.getAsJsonObject("settings"));
			}
			if (root.has("appearance")) loadSettings(Theme.SETTINGS, root.getAsJsonObject("appearance"));
		} catch (Exception e) {
			System.err.println("[Donut] Failed to read config, using defaults: " + e);
		}
	}

	public static void save() {
		JsonObject root = new JsonObject();
		JsonObject mods = new JsonObject();
		for (Module m : ModuleManager.all()) {
			JsonObject o = new JsonObject();
			o.addProperty("enabled", m.enabled);
			o.addProperty("favorite", m.favorite);
			o.add("settings", saveSettings(m.settings));
			mods.add(m.id, o);
		}
		root.add("modules", mods);
		root.add("appearance", saveSettings(Theme.SETTINGS));
		try {
			Files.writeString(file(), GSON.toJson(root));
		} catch (IOException e) {
			System.err.println("[Donut] Failed to save config: " + e);
		}
	}

	private static JsonObject saveSettings(Iterable<Setting> list) {
		JsonObject o = new JsonObject();
		for (Setting s : list) o.add(s.name, s.save());
		return o;
	}

	private static void loadSettings(Iterable<Setting> list, JsonObject o) {
		for (Setting s : list) if (o.has(s.name)) s.load(o.get(s.name));
	}
}
