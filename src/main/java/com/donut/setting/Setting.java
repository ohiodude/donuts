package com.donut.setting;

import com.google.gson.JsonElement;
import java.util.function.BooleanSupplier;

public abstract class Setting {
	public final String name;
	public String group = "";
	private BooleanSupplier visible = () -> true;

	protected Setting(String name) {
		this.name = name;
	}

	@SuppressWarnings("unchecked")
	public <T extends Setting> T group(String group) {
		this.group = group;
		return (T) this;
	}

	@SuppressWarnings("unchecked")
	public <T extends Setting> T when(BooleanSupplier visible) {
		this.visible = visible;
		return (T) this;
	}

	public boolean isVisible() {
		return visible.getAsBoolean();
	}

	public abstract JsonElement save();

	public abstract void load(JsonElement element);
}
