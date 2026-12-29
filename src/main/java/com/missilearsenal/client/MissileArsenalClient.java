package com.missilearsenal.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.gui.screen.ingame.HandledScreens;

import com.missilearsenal.network.ModPayloads;
import com.missilearsenal.registry.ModEntities;
import com.missilearsenal.registry.ModScreenHandlers;

/**
 * Клиентская инициализация: экраны, рендер ракеты, вспышка экрана.
 */
public class MissileArsenalClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		HandledScreens.register(ModScreenHandlers.LAUNCHER, LauncherScreen::new);
		HandledScreens.register(ModScreenHandlers.GENERATOR, GeneratorScreen::new);

		EntityRendererRegistry.register(ModEntities.MISSILE, MissileEntityRenderer::new);
		BlockEntityRendererRegistry.register(com.missilearsenal.registry.ModBlockEntities.LAUNCHER,
				LauncherMissileRenderer::new);

		// регистрация слоя модели
		net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry.registerModelLayer(
				ModModelLayers.MISSILE, MissileModel::getTexturedModelData);

		// вспышка экрана от ядерного взрыва
		HudRenderCallback.EVENT.register(HudFlash::render);

		// приём S2C пакета вспышки
		ClientPlayNetworking.registerGlobalReceiver(ModPayloads.FlashPayload.ID, (payload, context) -> {
			context.client().execute(() -> HudFlash.trigger(payload.alpha(), payload.durationTicks()));
		});

		// дымный след при запуске на клиенте не нужен — ракета сама спавнит частицы
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			// резерв: обновление карты открытого экрана делается в tick() экрана
		});
	}
}
