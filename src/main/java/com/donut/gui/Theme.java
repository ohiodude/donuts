package com.donut.gui;

import com.donut.setting.*;
import java.util.ArrayList;
import java.util.List;

public final class Theme {
	public static final List<Setting> SETTINGS = new ArrayList<>();

	public static final ColorSetting ACCENT = reg(new ColorSetting("Accent color", 0x5B7CFA).group("Colors"));
	public static final NumberSetting PANEL_OPACITY = reg(new NumberSetting("Panel opacity", 40, 100, 1, 96, "%").group("Window"));
	public static final NumberSetting ROUNDNESS = reg(new NumberSetting("Corner roundness", 0, 10, 1, 6, " px").group("Window"));
	public static final BoolSetting DIM_BACKGROUND = reg(new BoolSetting("Dim game behind GUI", true).group("Window"));

	public static final int PANEL = 0x141926;
	public static final int CARD = 0x1B2233;
	public static final int CARD_OFF_ICON = 0x262F45;
	public static final int LINE = 0x242C3F;
	public static final int FIELD = 0x1B2131;
	public static final int TEXT = 0xFFE8ECF8;
	public static final int MUTED = 0xFF8E99B5;
	public static final int SOFT = 0xFFB6C0DA;

	private Theme() {}

	private static <T extends Setting> T reg(T s) {
		SETTINGS.add(s);
		return s;
	}

	public static int accent() {
		return 0xFF000000 | ACCENT.rgb();
	}

	public static int radius() {
		return ROUNDNESS.getInt();
	}
}
