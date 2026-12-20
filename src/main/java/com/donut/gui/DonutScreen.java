package com.donut.gui;

import com.donut.config.ConfigManager;
import com.donut.module.Module;
import com.donut.module.ModuleManager;
import com.donut.setting.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.DoubleConsumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** The Donut click GUI: Modules / Favorites / Appearance tabs, module cards, and a per-module settings view. */
public class DonutScreen extends Screen {
	private enum Tab {
		MODULES("Modules"), FAVORITES("Favorites"), APPEARANCE("Appearance");

		final String label;

		Tab(String label) {
			this.label = label;
		}
	}

	private static final int W = 470, H = 304;
	private static final String[] CATEGORIES = {"Overview", "Storage", "Spawners", "ESP", "Visual", "Camera"};

	private Tab tab = Tab.MODULES;
	private String category = "Overview";
	private Module configuring;

	private double scroll, contentHeight;
	private int viewTop, viewBottom;
	private int px, py;
	private EditBox search;

	private final List<Hit> hits = new ArrayList<>();
	private Hit dragging;
	private int clipTop = Integer.MIN_VALUE, clipBottom = Integer.MAX_VALUE;

	private static final class Hit {
		int x, y, w, h, clipTop, clipBottom;
		DoubleConsumer action;
		boolean drag;
	}

	public DonutScreen() {
		super(Component.literal("Donut"));
	}

	@Override
	protected void init() {
		search = new EditBox(this.font, 0, 0, 110, 12, Component.literal("Search"));
		search.setBordered(false);
		search.setHint(Component.literal("Search modules..."));
		search.setTextColor(Theme.TEXT);
		search.setResponder(s -> scroll = 0);
		addRenderableWidget(search);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
		// Intentionally empty: we draw our own dim, and avoid vanilla's once-per-frame blur.
	}

	@Override
	public void removed() {
		ConfigManager.save();
	}

	// ------------------------------------------------------------------ hit registry

	private void hit(int x, int y, int w, int h, DoubleConsumer action, boolean drag) {
		Hit hit = new Hit();
		hit.x = x;
		hit.y = y;
		hit.w = w;
		hit.h = h;
		hit.clipTop = clipTop;
		hit.clipBottom = clipBottom;
		hit.action = action;
		hit.drag = drag;
		hits.add(hit);
	}

	private void click(int x, int y, int w, int h, Runnable r) {
		hit(x, y, w, h, mx -> r.run(), false);
	}

	private boolean over(double mx, double my, int x, int y, int w, int h) {
		return mx >= x && mx < x + w && my >= y && my < y + h && my >= clipTop && my < clipBottom;
	}

	// ------------------------------------------------------------------ input

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick)) return true;
		if (event.button() != 0) return false;
		double mx = event.x(), my = event.y();
		for (int i = hits.size() - 1; i >= 0; i--) {
			Hit h = hits.get(i);
			if (mx >= h.x && mx < h.x + h.w && my >= h.y && my < h.y + h.h && my >= h.clipTop && my < h.clipBottom) {
				h.action.accept(mx);
				if (h.drag) dragging = h;
				return true;
			}
		}
		return false;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (dragging != null) {
			dragging.action.accept(event.x());
			return true;
		}
		return super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (dragging != null) {
			dragging = null;
			ConfigManager.save();
			return true;
		}
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
		scroll -= scrollY * 18;
		return true;
	}

	// ------------------------------------------------------------------ render

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
		hits.clear();
		clipTop = Integer.MIN_VALUE;
		clipBottom = Integer.MAX_VALUE;
		px = (this.width - W) / 2;
		py = (this.height - H) / 2;
		int r = Theme.radius();

		if (Theme.DIM_BACKGROUND.get()) g.fill(0, 0, this.width, this.height, 0x88000000);

		Draw.round(g, px - 2, py - 2, W + 4, H + 4, r + 2, 0x33000000);
		Draw.round(g, px, py, W, H, r + 2, Draw.argb(Theme.PANEL, Theme.PANEL_OPACITY.percent()));

		topBar(g, mouseX, mouseY);
		sidebar(g, mouseX, mouseY);
		content(g, mouseX, mouseY);
		footer(g);

		boolean showSearch = tab == Tab.MODULES && configuring == null;
		search.visible = showSearch;
		search.active = showSearch;
		if (!showSearch) search.setFocused(false);
		search.setX(px + 126 + 330 - 140 + 20);
		search.setY(py + 49);
		search.setWidth(114);
		super.render(g, mouseX, mouseY, delta);
	}

	private void topBar(GuiGraphics g, int mx, int my) {
		int accent = Theme.accent();
		Draw.round(g, px + 14, py + 9, 20, 20, 10, accent);
		Draw.round(g, px + 21, py + 16, 6, 6, 3, 0xFF000000 | Theme.PANEL);
		Draw.text(g, font, "DONUT", px + 40, py + 14, 0xFFFFFFFF, true);

		int tabW = 72, gap = 8;
		int x0 = px + 150;
		for (Tab t : Tab.values()) {
			int x = x0 + t.ordinal() * (tabW + gap);
			boolean active = t == tab;
			boolean hover = over(mx, my, x, py + 8, tabW, 22);
			if (active) Draw.round(g, x, py + 8, tabW, 22, 6, 0xFF232B40);
			else if (hover) Draw.round(g, x, py + 8, tabW, 22, 6, 0x22FFFFFF);
			int tw = Draw.width(font, t.label, false);
			Draw.text(g, font, t.label, x + (tabW - tw) / 2, py + 15, active ? Theme.TEXT : Theme.MUTED, false);
			click(x, py + 8, tabW, 22, () -> {
				tab = t;
				configuring = null;
				scroll = 0;
			});
		}
		Draw.rect(g, px, py + 36, W, 1, 0xFF000000 | Theme.LINE);
	}

	private void sidebar(GuiGraphics g, int mx, int my) {
		Draw.rect(g, px + 112, py + 37, 1, H - 37 - 28, 0xFF000000 | Theme.LINE);
		int accent = Theme.accent();

		String header = switch (tab) {
			case MODULES -> "VISUAL";
			case FAVORITES -> "FAVORITES";
			case APPEARANCE -> "THEME";
		};
		Draw.text(g, font, header, px + 16, py + 50, Theme.MUTED, false);

		if (tab == Tab.MODULES) {
			for (int i = 0; i < CATEGORIES.length; i++) {
				String c = CATEGORIES[i];
				int x = px + 10, y = py + 66 + i * 26, w = 94, h = 22;
				boolean active = c.equals(category);
				boolean hover = over(mx, my, x, y, w, h);
				if (active) {
					Draw.round(g, x, y, w, h, 6, Draw.mix(Theme.PANEL, accent, 0.18f));
					Draw.round(g, x + 1, y + 5, 2, 12, 1, accent);
				} else if (hover) {
					Draw.round(g, x, y, w, h, 6, 0x18FFFFFF);
				}
				Draw.text(g, font, c, x + 12, y + 7, active ? Theme.TEXT : Theme.SOFT, false);
				if (!c.equals("Overview") && anyEnabled(c)) Draw.round(g, x + w - 10, y + 9, 3, 4, 1, accent);
				click(x, y, w, h, () -> {
					category = c;
					scroll = 0;
					configuring = null;
				});
			}
		}

		int by = py + H - 74;
		Draw.text(g, font, "DONUT CLIENT", px + 16, by, Theme.MUTED, false);
		Draw.text(g, font, "Fabric 1.21.11", px + 16, by + 13, Theme.TEXT, false);
		Draw.text(g, font, ModuleManager.activeCount() + " / " + ModuleManager.all().size() + " active", px + 16, by + 26, Theme.MUTED, false);
	}

	private boolean anyEnabled(String cat) {
		for (Module m : ModuleManager.all()) if (m.category.equals(cat) && m.enabled) return true;
		return false;
	}

	private void footer(GuiGraphics g) {
		Draw.rect(g, px, py + H - 28, W, 1, 0xFF000000 | Theme.LINE);
		Draw.round(g, px + 16, py + H - 16, 5, 5, 2, Theme.accent());
		Draw.text(g, font, "Changes save automatically", px + 27, py + H - 18, Theme.SOFT, false);
		String esc = "ESC  Close";
		Draw.text(g, font, esc, px + W - 16 - font.width(esc), py + H - 18, Theme.MUTED, false);
	}

	// ------------------------------------------------------------------ content

	private void content(GuiGraphics g, int mx, int my) {
		int cx = px + 126, cw = W - 126 - 14;
		viewTop = py + 78;
		viewBottom = py + H - 32;

		String title, sub;
		if (configuring != null) {
			title = configuring.name;
			sub = configuring.description;
		} else if (tab == Tab.MODULES) {
			title = category.equals("Overview") ? "Visual modules" : category + " modules";
			sub = "A clearer view of your world.";
		} else if (tab == Tab.FAVORITES) {
			title = "Favorites";
			sub = "Your starred modules.";
		} else {
			title = "Appearance";
			sub = "Make the client yours.";
		}

		int titleX = cx;
		if (configuring != null) {
			int bw = Draw.width(font, "< Back", false) + 14;
			boolean hover = over(mx, my, cx, py + 46, bw, 20);
			Draw.round(g, cx, py + 46, bw, 20, 6, hover ? 0xFF2A3350 : 0xFF222B40);
			Draw.text(g, font, "< Back", cx + 7, py + 52, Theme.SOFT, false);
			click(cx, py + 46, bw, 20, () -> {
				configuring = null;
				scroll = 0;
			});
			titleX = cx + bw + 10;
			Draw.text(g, font, title, titleX, py + 47, Theme.TEXT, true);
			Draw.text(g, font, sub, titleX, py + 59, Theme.MUTED, false);
			Module m = configuring;
			Draw.toggle(g, cx + cw - 28, py + 52, m.enabled);
			click(cx + cw - 32, py + 48, 36, 22, () -> {
				m.toggle();
				ConfigManager.save();
			});
		} else {
			Draw.text(g, font, title, cx, py + 47, Theme.TEXT, true);
			Draw.text(g, font, sub, cx, py + 59, Theme.MUTED, false);
		}

		if (tab == Tab.MODULES && configuring == null) {
			int sx = cx + cw - 140;
			Draw.round(g, sx, py + 44, 140, 22, 6, 0xFF000000 | Theme.FIELD);
			Draw.iconSearch(g, sx + 8, py + 51, Theme.MUTED);
		}

		// scrollable viewport
		double maxScroll = Math.max(0, contentHeight - (viewBottom - viewTop));
		scroll = Math.max(0, Math.min(maxScroll, scroll));
		g.enableScissor(cx - 4, viewTop, cx + cw + 4, viewBottom);
		clipTop = viewTop;
		clipBottom = viewBottom;
		int y = viewTop - (int) scroll;
		int startY = y;

		if (configuring != null) {
			y += settingsList(g, configuring.settings, cx, y, cw, mx, my);
		} else if (tab == Tab.APPEARANCE) {
			y += settingsList(g, Theme.SETTINGS, cx, y, cw, mx, my);
		} else {
			y += moduleList(g, cx, y, cw, mx, my);
		}
		contentHeight = y - startY + 6;

		g.disableScissor();
		clipTop = Integer.MIN_VALUE;
		clipBottom = Integer.MAX_VALUE;
	}

	private int moduleList(GuiGraphics g, int x, int y, int w, int mx, int my) {
		String q = search != null ? search.getValue().trim().toLowerCase(Locale.ROOT) : "";
		List<Module> list = new ArrayList<>();
		for (Module m : ModuleManager.all()) {
			if (tab == Tab.FAVORITES && !m.favorite) continue;
			if (tab == Tab.MODULES) {
				if (!category.equals("Overview") && !m.category.equals(category)) continue;
				if (!q.isEmpty() && !(m.name + " " + m.description).toLowerCase(Locale.ROOT).contains(q)) continue;
			}
			list.add(m);
		}

		int used = 0;
		for (Module m : list) {
			card(g, m, x, y + used, w, mx, my);
			used += 52;
		}
		if (list.isEmpty()) {
			Draw.text(g, font, tab == Tab.FAVORITES ? "No favorites yet. Star a module to pin it here." : "No modules found.", x + 4, y + 8, Theme.MUTED, false);
			used += 28;
		}

		if (tab == Tab.MODULES) {
			used += 10;
			int h = 56;
			Draw.round(g, x, y + used, w, h, 8, 0xFF000000 | Draw.mix(Theme.PANEL, 0xFFFFFF, 0.04f));
			Draw.iconCube(g, x + 20, y + used + 13, 20, 8, Theme.accent());
			Draw.text(g, font, "Make it yours", x + 62, y + used + 14, Theme.TEXT, true);
			Draw.text(g, font, "Select a module for colors, opacity and render modes.", x + 62, y + used + 29, Theme.SOFT, false);
			used += h + 6;
		}
		return used;
	}

	private void card(GuiGraphics g, Module m, int x, int y, int w, int mx, int my) {
		int accent = Theme.accent();
		int h = 44;
		int base = Draw.mix(Theme.CARD, accent, m.enabled ? 0.34f : 0f);
		if (over(mx, my, x, y, w, h)) base = Draw.mix(base, 0xFFFFFF, 0.04f);
		Draw.round(g, x, y, w, h, 8, base);

		Draw.round(g, x + 10, y + 9, 26, 26, 7, m.enabled ? Draw.mix(Theme.CARD, accent, 0.55f) : 0xFF000000 | Theme.CARD_OFF_ICON);
		if (m.icon.equals("chest")) Draw.iconChest(g, x + 15, y + 14, 0xFFFFFFFF);
		else if (m.icon.equals("grid")) Draw.iconGrid(g, x + 15, y + 14, 0xFFFFFFFF);
		else if (m.icon.equals("block")) Draw.iconCube(g, x + 15, y + 15, 10, 4, 0xFFFFFFFF);
		else if (m.icon.equals("sparkle")) Draw.iconSparkle(g, x + 15, y + 14, 0xFFFFFFFF);
		else Draw.iconCamera(g, x + 15, y + 14, 0xFFFFFFFF);

		Draw.text(g, font, m.name, x + 46, y + 7, Theme.TEXT, true);
		Draw.text(g, font, m.description, x + 46, y + 19, m.enabled ? 0xFFC9D2F0 : Theme.MUTED, false);
		Draw.text(g, font, "Configure >", x + 46, y + 31, m.enabled ? 0xFFE3E9FF : accent, false);
		click(x + 44, y + 28, 70, 14, () -> {
			configuring = m;
			scroll = 0;
		});

		String star = m.favorite ? "\u2605" : "\u2606";
		Draw.text(g, font, star, x + w - 74, y + 17, m.favorite ? 0xFFFFD166 : 0xFFB6C0DA, false);
		click(x + w - 80, y + 10, 24, 24, () -> {
			m.favorite = !m.favorite;
			ConfigManager.save();
		});

		Draw.toggle(g, x + w - 44, y + 15, m.enabled);
		click(x + w - 48, y + 8, 36, 28, () -> {
			m.toggle();
			ConfigManager.save();
		});
	}

	// ------------------------------------------------------------------ settings rows

	private int settingsList(GuiGraphics g, List<Setting> list, int x, int y, int w, int mx, int my) {
		int used = 0;
		String lastGroup = null;
		for (Setting s : list) {
			if (!s.isVisible()) continue;
			if (!s.group.equals(lastGroup)) {
				lastGroup = s.group;
				if (!s.group.isEmpty()) {
					used += used == 0 ? 0 : 6;
					Draw.text(g, font, s.group.toUpperCase(Locale.ROOT), x + 2, y + used + 2, Theme.accent(), false);
					Draw.rect(g, x + 2 + font.width(s.group.toUpperCase(Locale.ROOT)) + 8, y + used + 6, w - font.width(s.group.toUpperCase(Locale.ROOT)) - 12, 1, 0xFF000000 | Theme.LINE);
					used += 16;
				}
			}
			int ry = y + used;
			if (s instanceof BoolSetting b) used += boolRow(g, b, x, ry, w, mx, my);
			else if (s instanceof NumberSetting n) used += numberRow(g, n, x, ry, w);
			else if (s instanceof ModeSetting m) used += modeRow(g, m, x, ry, w, mx, my);
			else if (s instanceof ColorSetting c) used += colorRow(g, c, x, ry, w);
			else if (s instanceof BlockListSetting bl) used += blockListRow(g, bl, x, ry, w, mx, my);
		}
		return used + 4;
	}

	private int boolRow(GuiGraphics g, BoolSetting b, int x, int y, int w, int mx, int my) {
		if (over(mx, my, x, y, w, 24)) Draw.round(g, x, y, w, 24, 6, 0x10FFFFFF);
		Draw.text(g, font, b.name, x + 6, y + 8, Theme.TEXT, false);
		Draw.toggle(g, x + w - 34, y + 5, b.get());
		click(x, y, w, 24, () -> {
			b.toggle();
			ConfigManager.save();
		});
		return 26;
	}

	private int numberRow(GuiGraphics g, NumberSetting n, int x, int y, int w) {
		Draw.text(g, font, n.name, x + 6, y + 3, Theme.TEXT, false);
		String v = n.display();
		Draw.text(g, font, v, x + w - 6 - font.width(v), y + 3, Theme.SOFT, false);
		int tx = x + 6, tw = w - 12, ty = y + 18;
		Draw.round(g, tx, ty, tw, 4, 2, 0xFF2A3350);
		int fw = (int) (tw * n.ratio());
		if (fw > 0) Draw.round(g, tx, ty, Math.max(4, fw), 4, 2, Theme.accent());
		Draw.round(g, tx + fw - 4, ty - 2, 8, 8, 4, 0xFFFFFFFF);
		hit(tx - 4, y + 11, tw + 8, 18, mxv -> n.setFromRatio((mxv - tx) / tw), true);
		return 32;
	}

	private int modeRow(GuiGraphics g, ModeSetting m, int x, int y, int w, int mx, int my) {
		Draw.text(g, font, m.name, x + 6, y + 3, Theme.TEXT, false);
		int cx = x + 6;
		for (int i = 0; i < m.modes.length; i++) {
			String label = m.modes[i];
			int cw = font.width(label) + 14;
			boolean active = m.index() == i;
			boolean hover = over(mx, my, cx, y + 15, cw, 18);
			Draw.round(g, cx, y + 15, cw, 18, 6, active ? Theme.accent() : hover ? 0xFF2A3350 : 0xFF232B40);
			Draw.text(g, font, label, cx + 7, y + 20, active ? 0xFFFFFFFF : Theme.SOFT, false);
			final int idx = i;
			click(cx, y + 15, cw, 18, () -> {
				m.setIndex(idx);
				ConfigManager.save();
			});
			cx += cw + 5;
		}
		return 38;
	}

	private int blockListRow(GuiGraphics g, BlockListSetting b, int x, int y, int w, int mx, int my) {
		Draw.text(g, font, b.name + " (" + b.size() + ")", x + 6, y + 4, Theme.TEXT, false);

		StringBuilder sb = new StringBuilder();
		int shownCount = 0;
		for (String id : b.ids()) {
			String s = id.startsWith("minecraft:") ? id.substring(10) : id;
			String next = sb.length() == 0 ? s : sb + ", " + s;
			if (font.width(next) > w - 110) break;
			sb.setLength(0);
			sb.append(next);
			shownCount++;
		}
		String summary = b.size() == 0 ? "Nothing selected" : sb + (shownCount < b.size() ? " +" + (b.size() - shownCount) + " more" : "");
		Draw.text(g, font, summary, x + 6, y + 18, Theme.MUTED, false);

		int bw = 70, bx = x + w - bw - 4, by = y + 6;
		boolean hover = over(mx, my, bx, by, bw, 20);
		Draw.round(g, bx, by, bw, 20, 6, hover ? Draw.mix(Theme.accent(), 0xFFFFFF, 0.12f) : Theme.accent());
		Draw.text(g, font, "Edit blocks", bx + (bw - Draw.width(font, "Edit blocks", false)) / 2, by + 6, 0xFFFFFFFF, false);
		click(bx, by, bw, 20, () -> this.minecraft.setScreen(new BlockPickerScreen(this, b)));
		return 40;
	}

	private int colorRow(GuiGraphics g, ColorSetting c, int x, int y, int w) {
		Draw.text(g, font, c.name, x + 6, y + 3, Theme.TEXT, false);
		Draw.roundBorder(g, x + w - 34, y + 1, 28, 12, 4, 0xFF000000 | c.rgb(), 0x55FFFFFF);

		int tx = x + 6, tw = w - 12;
		boolean visible = y + 58 >= viewTop && y <= viewBottom;
		String[] labels = {"H", "S", "B"};
		for (int row = 0; row < 3; row++) {
			int ry = y + 18 + row * 14;
			final int which = row;
			if (visible) {
				Draw.text(g, font, labels[row], tx, ry, Theme.MUTED, false);
				int sx = tx + 12, sw = tw - 12;
				for (int px2 = 0; px2 < sw; px2 += 3) {
					float t = px2 / (float) sw;
					int col = switch (row) {
						case 0 -> java.awt.Color.HSBtoRGB(t, 0.85f, 0.95f);
						case 1 -> java.awt.Color.HSBtoRGB(c.h, t, Math.max(0.35f, c.b));
						default -> java.awt.Color.HSBtoRGB(c.h, c.s, t);
					};
					Draw.rect(g, sx + px2, ry, Math.min(3, sw - px2), 8, 0xFF000000 | (col & 0xFFFFFF));
				}
				float val = row == 0 ? c.h : row == 1 ? c.s : c.b;
				int kx = sx + (int) (val * (sw - 1));
				Draw.rect(g, kx - 2, ry - 2, 5, 12, 0xFF000000);
				Draw.rect(g, kx - 1, ry - 1, 3, 10, 0xFFFFFFFF);
				hit(sx - 3, ry - 3, sw + 6, 14, mxv -> {
					float t = (float) Math.max(0, Math.min(1, (mxv - sx) / (double) (sw - 1)));
					if (which == 0) c.h = t;
					else if (which == 1) c.s = t;
					else c.b = t;
				}, true);
			}
		}
		return 64;
	}
}
