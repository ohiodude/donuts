package com.donut;

import com.donut.config.ConfigManager;
import com.donut.gui.DonutScreen;
import com.donut.module.ModuleManager;
import com.donut.render.WorldDraw;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

public class DonutClient implements ClientModInitializer {
	public static KeyMapping openGui;
	public static KeyMapping toggleFreecam;

	@Override
	public void onInitializeClient() {
		ModuleManager.init();
		ConfigManager.load();

		openGui = KeyBindingHelper.registerKeyBinding(new KeyMapping(
			"key.donut.open_gui", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, KeyMapping.Category.MISC));

		toggleFreecam = KeyBindingHelper.registerKeyBinding(new KeyMapping(
			"key.donut.toggle_freecam", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, KeyMapping.Category.MISC));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			ModuleManager.tick(client);
			while (openGui.consumeClick()) {
				if (client.screen == null && client.level != null) client.setScreen(new DonutScreen());
			}
			while (toggleFreecam.consumeClick()) {
				if (client.screen != null || client.level == null) continue;
				for (com.donut.module.Module m : ModuleManager.all()) {
					if (m instanceof com.donut.module.Freecam) m.toggle();
				}
			}
		});

		WorldRenderEvents.BEFORE_TRANSLUCENT.register(WorldDraw::onRender);
	}
}
