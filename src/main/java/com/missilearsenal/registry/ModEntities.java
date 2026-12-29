package com.missilearsenal.registry;

import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

import com.missilearsenal.MissileArsenal;
import com.missilearsenal.entity.MissileEntity;

/**
 * Регистрация сущностей.
 */
public class ModEntities {
	private static EntityType<MissileEntity> buildMissileType() {
		return EntityType.Builder
				.<MissileEntity>create((type, world) -> new MissileEntity(type, world), SpawnGroup.MISC)
				.dimensions(0.5f, 0.5f)
				.maxTrackingRange(1024)
				.build("missile");
	}

	public static final EntityType<MissileEntity> MISSILE = register("missile", buildMissileType());

	private static <T extends net.minecraft.entity.Entity> EntityType<T> register(String name, EntityType<T> type) {
		return Registry.register(Registries.ENTITY_TYPE, Identifier.of(MissileArsenal.MOD_ID, name), type);
	}

	public static void init() {
		// статическая инициализация выше
	}
}
