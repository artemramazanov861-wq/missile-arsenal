package com.missilearsenal.registry;

import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;
import net.minecraft.util.Rarity;

import com.missilearsenal.MissileArsenal;
import com.missilearsenal.item.MissileAmmoItem;
import com.missilearsenal.item.MissileType;

/**
 * Регистрация предметов: три ракеты.
 */
public class ModItems {
	public static final Item MISSILE_BALLISTIC = register("missile_ballistic",
			new MissileAmmoItem(MissileType.BALLISTIC, new Item.Settings().maxCount(4)));
	public static final Item MISSILE_NUCLEAR = register("missile_nuclear",
			new MissileAmmoItem(MissileType.NUCLEAR, new Item.Settings().maxCount(2).rarity(Rarity.EPIC)));
	public static final Item MISSILE_THERMONUCLEAR = register("missile_thermonuclear",
			new MissileAmmoItem(MissileType.THERMONUCLEAR, new Item.Settings().maxCount(1).rarity(Rarity.EPIC)));

	private static Item register(String name, Item item) {
		return Registry.register(Registries.ITEM, Identifier.of(MissileArsenal.MOD_ID, name), item);
	}

	public static void init() {
		// статическая инициализация выше
	}
}
