package com.kitorik.axismulti.client;

import com.kitorik.axismulti.AXISMultitools;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

import java.util.HashMap;
import java.util.Map;

public class AXISMultitoolsClient implements ClientModInitializer {

	// Позиция для перемещения игрока
	private static final Vec3 POSITION = new Vec3(5.5, 1.0, 5.5);
	// Позиция куда направить игрока
	private static final Vec3 POS_LINE = new Vec3(5.5, 0.0, 4.25);

	private static final KeyMapping.Category CATEGORY =
			KeyMapping.Category.register(AXISMultitools.id("keys"));

	public static KeyMapping next;
	public static KeyMapping past;

	public final Map<String, String> BC_Description = new HashMap<>();

	private ResourceKey<Level> currentDimension;
	private ResourceKey<Level> lastDimension;

	private int line = 1;
	private int block = 1;
	private int savedBlock = 1;

	private boolean ctrlWasDown;

	// Время последнего успешного перемещения
	private long lastMovementTime;

	@Override
	public void onInitializeClient() {
		next = KeyBindingHelper.registerKeyBinding(new KeyMapping(
				"key.axismulti.next",
				InputConstants.Type.KEYSYM,
				GLFW.GLFW_KEY_O,
				CATEGORY
		));

		past = KeyBindingHelper.registerKeyBinding(new KeyMapping(
				"key.axismulti.past",
				InputConstants.Type.KEYSYM,
				GLFW.GLFW_KEY_I,
				CATEGORY
		));

		ClientCommandRegistrationCallback.EVENT.register((dispatcher, buildContext) -> {
			dispatcher.register(
					LiteralArgumentBuilder.<FabricClientCommandSource>literal("port")
							.then(LiteralArgumentBuilder.<FabricClientCommandSource>literal("teleport")
									.then(RequiredArgumentBuilder.<FabricClientCommandSource, Integer>argument("line", IntegerArgumentType.integer(1, 37))
											.then(RequiredArgumentBuilder.<FabricClientCommandSource, Integer>argument("block", IntegerArgumentType.integer(1, 37))
													.executes(context -> {
														if (Minecraft.getInstance().level == null) {
															return 0;
														}

														currentDimension = Minecraft.getInstance().level.dimension();

														if (!currentDimension.identifier().getPath().endsWith("/world-dev")) {
															context.getSource().sendError(Component.literal("Эта команда работает только в world-dev"));
															return 0;
														}

														AXISCodeMovement(IntegerArgumentType.getInteger(context, "line"), IntegerArgumentType.getInteger(context, "block"));
														return 1;
													})
											)
									)
							)
			);
		});

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (client.player == null || client.level == null) {
				return;
			}

			currentDimension = client.level.dimension();

			if (client.player.getPlainTextName().equalsIgnoreCase("kitorik")) {
				if (!currentDimension.equals(lastDimension) && currentDimension.identifier().getPath().endsWith("/world-dev")) {
					BC_Description.clear();

					for (int slot = 0; slot < client.player.getInventory().getContainerSize(); slot++) {
						ItemStack stack = client.player.getInventory().getItem(slot);

						if (stack.isEmpty()) {
							continue;
						}

						BC_Description.put(
								BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(),
								stack.getDisplayName().getString()
						);
					}

					BC_Description.forEach((id, name) -> client.player.displayClientMessage(Component.literal(id + " -> " + name), false));
				}
			}

			lastDimension = currentDimension;

			if ((InputConstants.isKeyDown(client.getWindow(), GLFW.GLFW_KEY_LEFT_CONTROL)
					|| InputConstants.isKeyDown(client.getWindow(), GLFW.GLFW_KEY_RIGHT_CONTROL))
					&& !ctrlWasDown) {
				savedBlock = block;
			}

			ctrlWasDown = InputConstants.isKeyDown(client.getWindow(), GLFW.GLFW_KEY_LEFT_CONTROL)
					|| InputConstants.isKeyDown(client.getWindow(), GLFW.GLFW_KEY_RIGHT_CONTROL);

			int direction = 0;

			while (next.consumeClick()) { if (currentDimension.identifier().getPath().endsWith("/world-dev")) { direction++; }}

			while (past.consumeClick()) { if (currentDimension.identifier().getPath().endsWith("/world-dev")) { direction--; }}

			if (direction == 0) {
				return;
			}

			if (client.options.keyShift.isDown()) {
				block = Math.floorMod(block + direction, 37);
			} else {
				line = Math.floorMod(line + direction, 37);
				block = savedBlock;
			}

			AXISCodeMovement(line, block);
		});
	}

	public void AXISCodeMovement(int line, int block) {
		Minecraft client = Minecraft.getInstance();
		if (System.currentTimeMillis() - lastMovementTime < 500) {client.player.displayClientMessage(Component.literal("§cПодождите перед повторным использованием"), false);return;}
		if (currentDimension.identifier().getPath().equalsIgnoreCase("/world-dev")) { client.player.displayClientMessage(Component.literal("§cДля использования вы должна быть в мире кодинга"), false); return;}

		lastMovementTime = System.currentTimeMillis();

		Vec3 posLine = POS_LINE.add(2 * (block - 1), 0, 3 * (line - 1));
		Vec3 posPlayer = POSITION.add(2 * (block - 1), 0, 3 * (line - 1));

		client.getConnection().sendCommand("teleport @s " + posPlayer.x + " " + posPlayer.y + " " + posPlayer.z + " facing " + posLine.x + " " + posLine.y + " " + posLine.z);
	}
}
