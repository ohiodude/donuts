package com.donut.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.awt.Color;

public class ColorSetting extends Setting {
	public float h, s, b;

	public ColorSetting(String name, int rgb) {
		super(name);
		setRgb(rgb);
	}

	public int rgb() {
		return Color.HSBtoRGB(h, s, b) & 0xFFFFFF;
	}

	public void setRgb(int rgb) {
		float[] hsb = Color.RGBtoHSB((rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255, null);
		h = hsb[0];
		s = hsb[1];
		b = hsb[2];
	}

	@Override
	public JsonElement save() {
		return new JsonPrimitive(rgb());
	}

	@Override
	public void load(JsonElement e) {
		if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber()) setRgb(e.getAsInt());
	}
}
