package com.donut.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

public class NumberSetting extends Setting {
	public final double min, max, step;
	public final String suffix;
	private double value;

	public NumberSetting(String name, double min, double max, double step, double def, String suffix) {
		super(name);
		this.min = min;
		this.max = max;
		this.step = step;
		this.suffix = suffix;
		this.value = def;
	}

	public double get() {
		return value;
	}

	public float getFloat() {
		return (float) value;
	}

	/** Value / 100, for percentage settings. */
	public float percent() {
		return (float) (value / 100.0);
	}

	public int getInt() {
		return (int) Math.round(value);
	}

	public void set(double v) {
		v = Math.round(v / step) * step;
		value = Math.max(min, Math.min(max, v));
	}

	public void setFromRatio(double ratio) {
		set(min + Math.max(0, Math.min(1, ratio)) * (max - min));
	}

	public double ratio() {
		return (value - min) / (max - min);
	}

	public String display() {
		int decimals = step >= 1 ? 0 : (int) Math.ceil(-Math.log10(step) - 1e-9);
		return String.format("%." + decimals + "f", value) + suffix;
	}

	@Override
	public JsonElement save() {
		return new JsonPrimitive(value);
	}

	@Override
	public void load(JsonElement e) {
		if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber()) set(e.getAsDouble());
	}
}
