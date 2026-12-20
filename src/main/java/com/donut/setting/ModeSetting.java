package com.donut.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

public class ModeSetting extends Setting {
	public final String[] modes;
	private int index;

	public ModeSetting(String name, String def, String... modes) {
		super(name);
		this.modes = modes;
		for (int i = 0; i < modes.length; i++) if (modes[i].equals(def)) index = i;
	}

	public String get() {
		return modes[index];
	}

	public boolean is(String mode) {
		return modes[index].equals(mode);
	}

	public int index() {
		return index;
	}

	public void setIndex(int i) {
		index = Math.max(0, Math.min(modes.length - 1, i));
	}

	@Override
	public JsonElement save() {
		return new JsonPrimitive(modes[index]);
	}

	@Override
	public void load(JsonElement e) {
		if (!e.isJsonPrimitive()) return;
		String s = e.getAsString();
		for (int i = 0; i < modes.length; i++) if (modes[i].equals(s)) index = i;
	}
}
