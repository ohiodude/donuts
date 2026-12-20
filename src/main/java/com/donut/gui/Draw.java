package com.donut.gui;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** Small immediate-mode drawing helpers (rounded rects, text, icons). */
final class Draw {
	private Draw() {}

	static void rect(GuiGraphics g, int x, int y, int w, int h, int argb) {
		g.fill(x, y, x + w, y + h, argb);
	}

	static void round(GuiGraphics g, int x, int y, int w, int h, int r, int argb) {
		r = Math.min(r, Math.min(w, h) / 2);
		if (r <= 0) {
			rect(g, x, y, w, h, argb);
			return;
		}
		g.fill(x, y + r, x + w, y + h - r, argb);
		for (int i = 0; i < r; i++) {
			double dy = r - i - 0.5;
			int inset = (int) Math.round(r - Math.sqrt(r * r - dy * dy));
			g.fill(x + inset, y + i, x + w - inset, y + i + 1, argb);
			g.fill(x + inset, y + h - i - 1, x + w - inset, y + h - i, argb);
		}
	}

	static void roundBorder(GuiGraphics g, int x, int y, int w, int h, int r, int fill, int border) {
		round(g, x, y, w, h, r, border);
		round(g, x + 1, y + 1, w - 2, h - 2, Math.max(0, r - 1), fill);
	}

	static void text(GuiGraphics g, Font font, String s, int x, int y, int argb, boolean bold) {
		Component c = bold ? Component.literal(s).withStyle(ChatFormatting.BOLD) : Component.literal(s);
		g.drawString(font, c, x, y, argb, false);
	}

	static int width(Font font, String s, boolean bold) {
		Component c = bold ? Component.literal(s).withStyle(ChatFormatting.BOLD) : Component.literal(s);
		return font.width(c);
	}

	static int argb(int rgb, float alpha) {
		int a = Math.max(0, Math.min(255, (int) (alpha * 255)));
		return (a << 24) | (rgb & 0xFFFFFF);
	}

	/** Mixes two ARGB/RGB colors (alpha forced opaque unless both carry alpha). */
	static int mix(int a, int b, float t) {
		int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
		int g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
		int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
		return 0xFF000000 | (r << 16) | (g << 8) | bl;
	}

	static void toggle(GuiGraphics g, int x, int y, boolean on) {
		round(g, x, y, 28, 14, 7, on ? Theme.accent() : 0xFF3A4259);
		round(g, on ? x + 16 : x + 2, y + 2, 10, 10, 5, 0xFFFFFFFF);
	}

	// ---- icons (drawn into a ~16px box at x,y) ----

	static void iconChest(GuiGraphics g, int x, int y, int c) {
		rect(g, x + 1, y + 3, 14, 1, c);
		rect(g, x + 1, y + 12, 14, 1, c);
		rect(g, x + 1, y + 3, 1, 10, c);
		rect(g, x + 14, y + 3, 1, 10, c);
		rect(g, x + 1, y + 7, 14, 1, c);
		rect(g, x + 6, y + 6, 4, 4, c);
	}

	static void iconGrid(GuiGraphics g, int x, int y, int c) {
		rect(g, x + 1, y + 1, 14, 1, c);
		rect(g, x + 1, y + 14, 14, 1, c);
		rect(g, x + 1, y + 1, 1, 14, c);
		rect(g, x + 14, y + 1, 1, 14, c);
		rect(g, x + 5, y + 1, 1, 14, c);
		rect(g, x + 10, y + 1, 1, 14, c);
		rect(g, x + 1, y + 5, 14, 1, c);
		rect(g, x + 1, y + 10, 14, 1, c);
	}

	static void iconSparkle(GuiGraphics g, int x, int y, int c) {
		rect(g, x + 7, y + 0, 2, 16, c);
		rect(g, x + 0, y + 7, 16, 2, c);
		rect(g, x + 3, y + 3, 2, 2, c);
		rect(g, x + 11, y + 3, 2, 2, c);
		rect(g, x + 3, y + 11, 2, 2, c);
		rect(g, x + 11, y + 11, 2, 2, c);
	}

	static void iconCamera(GuiGraphics g, int x, int y, int c) {
		frame(g, x, y + 4, 14, 9, c);
		rect(g, x + 3, y + 2, 4, 2, c);
		frame(g, x + 4, y + 6, 6, 5, c);
		rect(g, x + 11, y + 6, 2, 1, c);
	}

	static void iconCube(GuiGraphics g, int x, int y, int s, int off, int c) {
		frame(g, x, y + off, s, s, c);
		frame(g, x + off, y, s, s, c);
		for (int i = 0; i <= off; i++) {
			int dy = Math.round(i * (float) off / off);
			g.fill(x + i, y + off - dy, x + i + 1, y + off - dy + 1, c);
			g.fill(x + s - 1 + i, y + off - dy, x + s + i, y + off - dy + 1, c);
			g.fill(x + i, y + off + s - 1 - dy, x + i + 1, y + off + s - dy, c);
			g.fill(x + s - 1 + i, y + off + s - 1 - dy, x + s + i, y + off + s - dy, c);
		}
	}

	static void frame(GuiGraphics g, int x, int y, int w, int h, int c) {
		rect(g, x, y, w, 1, c);
		rect(g, x, y + h - 1, w, 1, c);
		rect(g, x, y, 1, h, c);
		rect(g, x + w - 1, y, 1, h, c);
	}

	static void iconSearch(GuiGraphics g, int x, int y, int c) {
		frame(g, x, y, 7, 7, c);
		for (int i = 0; i < 4; i++) g.fill(x + 6 + i, y + 6 + i, x + 7 + i, y + 7 + i, c);
	}
}
