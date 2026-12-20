package com.donut.setting;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.util.LinkedHashSet;
import java.util.Set;

/** A set of block ids (e.g. "minecraft:diamond_ore") chosen by the user. */
public class BlockListSetting extends Setting {
	private final Set<String> ids = new LinkedHashSet<>();
	private int version;

	public BlockListSetting(String name, String... defaults) {
		super(name);
		for (String d : defaults) ids.add(d);
	}

	public boolean contains(String id) {
		return ids.contains(id);
	}

	public void toggle(String id) {
		if (!ids.remove(id)) ids.add(id);
		version++;
	}

	public void add(String id) {
		if (ids.add(id)) version++;
	}

	public void clear() {
		if (!ids.isEmpty()) {
			ids.clear();
			version++;
		}
	}

	public int size() {
		return ids.size();
	}

	public Set<String> ids() {
		return ids;
	}

	/** Bumps whenever the selection changes, so scanners know to rebuild. */
	public int version() {
		return version;
	}

	@Override
	public JsonElement save() {
		JsonArray a = new JsonArray();
		for (String s : ids) a.add(new JsonPrimitive(s));
		return a;
	}

	@Override
	public void load(JsonElement e) {
		if (!e.isJsonArray()) return;
		ids.clear();
		for (JsonElement el : e.getAsJsonArray()) {
			if (el.isJsonPrimitive()) ids.add(el.getAsString());
		}
		version++;
	}
}
