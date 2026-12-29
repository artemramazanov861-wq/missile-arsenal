package com.missilearsenal.registry;

import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import com.missilearsenal.MissileArsenal;
import com.missilearsenal.screen.GeneratorScreenHandler;
import com.missilearsenal.screen.LauncherScreenHandler;

/**
 * Регистрация типов контейнеров (с передачей BlockPos на клиент).
 */
public class ModScreenHandlers {
	public static final ScreenHandlerType<LauncherScreenHandler> LAUNCHER = register("launcher",
			new net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerType<>(
					(syncId, inventory, pos) -> new LauncherScreenHandler(syncId, inventory, pos),
					BlockPos.PACKET_CODEC));

	public static final ScreenHandlerType<GeneratorScreenHandler> GENERATOR = register("generator",
			new net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerType<>(
					(syncId, inventory, pos) -> new GeneratorScreenHandler(syncId, inventory, pos),
					BlockPos.PACKET_CODEC));

	private static <T extends ScreenHandlerType<?>> T register(String name, T type) {
		return Registry.register(Registries.SCREEN_HANDLER, Identifier.of(MissileArsenal.MOD_ID, name), type);
	}

	public static void init() {
		// статическая инициализация выше
	}
}
