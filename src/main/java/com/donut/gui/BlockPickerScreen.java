package com.donut.gui;

import com.donut.config.ConfigManager;
import com.donut.module.BlockEsp;
import com.donut.setting.BlockListSetting;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.DoubleConsumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;

/** Searchable list of every block in the game; click to add/remove it from the ESP list. */
public class BlockPickerScreen extends Screen {
	private record Entry(String id, String name, String haystack) {}

	private static List<Entry> ALL;

	private static final int W = 330, H = 306, ROW = 20;

	private final Screen parent;
	private final BlockListSetting setting;
	private EditBox box;
	private List<Entry> shown = new ArrayList<>();
	private double scroll;
	private int px, py, listTop, listBottom;
	private final List<int[]> hitRects = new ArrayList<>();
	private final List<Runnable> hitActions = new ArrayList<>();

	public BlockPickerScreen(Screen parent, BlockListSetting setting) {
		super(Component.literal("Choose blocks"));
		this.parent = parent;
		this.setting = setting;
	}

	private static List<Entry> all() {
		if (ALL == null) {
			List<Entry> list = new ArrayList<>();
			for (Block b : BuiltInRegistries.BLOCK) {
				if (b.defaultBlockState().isAir()) continue;
				String id = BuiltInRegistries.BLOCK.getKey(b).toString();
				String name = b.getName().getString();
				list.add(new Entry(id, name, (name + " " + id).toLowerCase(Locale.ROOT)));
			}
			list.sort(Comparator.comparing(e -> e.name().toLowerCase(Locale.ROOT)));
			ALL = list;
		}
		return ALL;
	}

	@Override
	protected void init() {
		box = new EditBox(this.font, 0, 0, W - 56, 12, Component.literal("Search"));
		box.setBordered(false);
		box.setHint(Component.literal("Search blocks, e.g. diamond, spawner, chest..."));
		box.setTextColor(Theme.TEXT);
		box.setResponder(s -> refilter());
		addRenderableWidget(box);
		setInitialFocus(box);
		refilter();
	}

	private void refilter() {
		String q = box == null ? "" : box.getValue().trim().toLowerCase(Locale.ROOT);
		String[] tokens = q.isEmpty() ? new String[0] : q.split("\\s+");
		List<Entry> out = new ArrayList<>();
		for (Entry e : all()) {
			boolean ok = true;
			for (String t : tokens) {
				if (!e.haystack().contains(t)) {
					ok = false;
					break;
				}
			}
			if (ok) out.add(e);
		}
		if (tokens.length == 0) {
			// With no search, show the selected blocks first.
			out.sort(Comparator.comparing((Entry e) -> !setting.contains(e.id())));
		}
		shown = out;
		scroll = 0;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {}

	@Override
	public void onClose() {
		this.minecraft.setScreen(parent);
	}

	@Override
	public void removed() {
		ConfigManager.save();
	}

	private void hit(int x, int y, int w, int h, Runnable r) {
		hit(x, y, w, h, r, false);
	}

	/** {@code clipped} regions only react inside the visible list area. */
	private void hit(int x, int y, int w, int h, Runnable r, boolean clipped) {
		hitRects.add(new int[] {x, y, w, h, clipped ? 1 : 0});
		hitActions.add(r);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick)) return true;
		if (event.button() != 0) return false;
		double mx = event.x(), my = event.y();
		for (int i = hitRects.size() - 1; i >= 0; i--) {
			int[] r = hitRects.get(i);
			if (r[4] == 1 && (my < listTop || my >= listBottom)) continue;
			if (mx >= r[0] && mx < r[0] + r[2] && my >= r[1] && my < r[1] + r[3]) {
				hitActions.get(i).run();
				return true;
			}
		}
		return false;
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
		scroll -= scrollY * ROW * 2;
		return true;
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
		hitRects.clear();
		hitActions.clear();
		px = (this.width - W) / 2;
		py = (this.height - H) / 2;
		int accent = Theme.accent();

		if (Theme.DIM_BACKGROUND.get()) g.fill(0, 0, this.width, this.height, 0x88000000);
		Draw.round(g, px - 2, py - 2, W + 4, H + 4, Theme.radius() + 2, 0x33000000);
		Draw.round(g, px, py, W, H, Theme.radius() + 2, Draw.argb(Theme.PANEL, Theme.PANEL_OPACITY.percent()));

		Draw.text(g, font, "Choose blocks", px + 16, py + 14, Theme.TEXT, true);
		String count = setting.size() + " selected";
		Draw.text(g, font, count, px + W - 16 - font.width(count), py + 14, Theme.MUTED, false);
		Draw.rect(g, px, py + 32, W, 1, 0xFF000000 | Theme.LINE);

		// search field
		Draw.round(g, px + 16, py + 42, W - 32, 22, 6, 0xFF000000 | Theme.FIELD);
		Draw.iconSearch(g, px + 24, py + 49, Theme.MUTED);
		box.setX(px + 38);
		box.setY(py + 47);
		box.setWidth(W - 62);

		// quick actions
		int by = py + 72;
		button(g, px + 16, by, "Add all ores", mouseX, mouseY, () -> {
			for (Entry e : all()) if (e.id().endsWith("_ore") || e.id().endsWith(":ancient_debris")) setting.add(e.id());
		});
		button(g, px + 16 + 90, by, "Clear all", mouseX, mouseY, setting::clear);
		button(g, px + W - 16 - 56, by, "Done", mouseX, mouseY, this::onClose);

		// list
		listTop = py + 100;
		listBottom = py + H - 30;
		double maxScroll = Math.max(0, shown.size() * ROW - (listBottom - listTop));
		scroll = Math.max(0, Math.min(maxScroll, scroll));

		g.enableScissor(px + 8, listTop, px + W - 8, listBottom);
		int first = (int) (scroll / ROW);
		int y = listTop - (int) (scroll % ROW);
		for (int i = first; i < shown.size() && y < listBottom; i++, y += ROW) {
			Entry e = shown.get(i);
			boolean on = setting.contains(e.id());
			boolean hover = mouseX >= px + 16 && mouseX < px + W - 16 && mouseY >= Math.max(y, listTop) && mouseY < Math.min(y + ROW, listBottom) && mouseY >= y;
			if (on) Draw.round(g, px + 14, y, W - 28, ROW - 2, 5, Draw.mix(Theme.PANEL, accent, 0.20f));
			else if (hover) Draw.round(g, px + 14, y, W - 28, ROW - 2, 5, 0x18FFFFFF);

			Draw.roundBorder(g, px + 22, y + 3, 12, 12, 3, on ? accent : 0xFF000000 | Theme.FIELD, on ? accent : 0xFF3A4259);
			if (on) {
				Draw.rect(g, px + 25, y + 8, 2, 2, 0xFFFFFFFF);
				Draw.rect(g, px + 27, y + 9, 2, 2, 0xFFFFFFFF);
				Draw.rect(g, px + 29, y + 6, 2, 4, 0xFFFFFFFF);
			}
			Draw.round(g, px + 40, y + 6, 6, 6, 2, 0xFF000000 | BlockEsp.colorFor(e.id()));
			Draw.text(g, font, e.name(), px + 52, y + 5, on ? Theme.TEXT : Theme.SOFT, false);
			String id = e.id().startsWith("minecraft:") ? e.id().substring(10) : e.id();
			int maxW = 110;
			while (font.width(id) > maxW && id.length() > 4) id = id.substring(0, id.length() - 2);
			Draw.text(g, font, id, px + W - 22 - font.width(id), y + 5, Theme.MUTED, false);

			final String bid = e.id();
			hit(px + 14, y, W - 28, ROW - 2, () -> setting.toggle(bid), true);
		}
		g.disableScissor();

		if (shown.isEmpty()) Draw.text(g, font, "No blocks match.", px + 22, listTop + 6, Theme.MUTED, false);

		Draw.rect(g, px, py + H - 28, W, 1, 0xFF000000 | Theme.LINE);
		Draw.text(g, font, "Click a block to toggle it. Changes save automatically.", px + 16, py + H - 18, Theme.MUTED, false);

		super.render(g, mouseX, mouseY, delta);
	}

	private void button(GuiGraphics g, int x, int y, String label, int mx, int my, Runnable r) {
		int w = font.width(label) + 20;
		boolean hover = mx >= x && mx < x + w && my >= y && my < y + 20;
		Draw.round(g, x, y, w, 20, 6, hover ? 0xFF2A3350 : 0xFF232B40);
		Draw.text(g, font, label, x + 10, y + 6, Theme.SOFT, false);
		hit(x, y, w, 20, r);
	}
}
