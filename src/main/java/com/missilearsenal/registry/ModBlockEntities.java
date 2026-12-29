package com.missilearsenal.registry;

import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

import com.missilearsenal.MissileArsenal;
import com.missilearsenal.blockentity.BatteryBlockEntity;
import com.missilearsenal.blockentity.GeneratorBlockEntity;
import com.missilearsenal.blockentity.LauncherBlockEntity;

/**
 * Регистрация blockentity.
 */
public class ModBlockEntities {
	public static final BlockEntityType<LauncherBlockEntity> LAUNCHER = register("launcher",
			BlockEntityType.Builder
					.create((pos, state) -> new LauncherBlockEntity(ModBlockEntities.LAUNCHER, pos, state),
							ModBlocks.LAUNCHER)
					.build(null));

	public static final BlockEntityType<GeneratorBlockEntity> GENERATOR = register("generator",
			BlockEntityType.Builder
					.create((pos, state) -> new GeneratorBlockEntity(ModBlockEntities.GENERATOR, pos, state),
							ModBlocks.GENERATOR)
					.build(null));

	public static final BlockEntityType<BatteryBlockEntity> BATTERY = register("battery",
			BlockEntityType.Builder
					.create((pos, state) -> new BatteryBlockEntity(ModBlockEntities.BATTERY, pos, state),
							ModBlocks.BATTERY)
					.build(null));

	private static <T extends net.minecraft.block.entity.BlockEntity> BlockEntityType<T> register(
			String name, BlockEntityType<T> type) {
		return Registry.register(Registries.BLOCK_ENTITY_TYPE, Identifier.of(MissileArsenal.MOD_ID, name), type);
	}

	public static void init() {
		// статическая инициализация выше
	}
}
