package com.missilearsenal;

import net.fabricmc.api.ModInitializer;

import com.missilearsenal.explosion.NukeManager;
import com.missilearsenal.registry.ModBlockEntities;
import com.missilearsenal.registry.ModBlocks;
import com.missilearsenal.registry.ModEntities;
import com.missilearsenal.registry.ModItems;
import com.missilearsenal.registry.ModScreenHandlers;
import com.missilearsenal.network.ModPayloads;

import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;

/**
 * Missile Arsenal: пусковые установки, ракеты, батареи и перегревающиеся генераторы.
 */
public class MissileArsenal implements ModInitializer {
	public static final String MOD_ID = "missile_arsenal";

	public static Identifier id(String path) {
		return Identifier.of(MOD_ID, path);
	}

	public static final ItemGroup MAIN_GROUP = FabricItemGroup.builder()
			.icon(() -> new ItemStack(ModBlocks.LAUNCHER.asItem()))
			.displayName(Text.translatable("itemgroup.missile_arsenal"))
			.build();

	@Override
	public void onInitialize() {
		ModBlocks.init();
		ModItems.init();
		ModBlockEntities.init();
		ModEntities.init();
		ModScreenHandlers.init();
		ModPayloads.init();
		NukeManager.init();

		Registry.register(Registries.ITEM_GROUP, id("main"), MAIN_GROUP);
		ItemGroupEvents.modifyEntriesEvent(RegistryKey.of(RegistryKeys.ITEM_GROUP, id("main"))).register(entries -> {
			entries.add(ModBlocks.LAUNCHER);
			entries.add(ModBlocks.GENERATOR);
			entries.add(ModBlocks.BATTERY);
			entries.add(ModItems.MISSILE_BALLISTIC);
			entries.add(ModItems.MISSILE_NUCLEAR);
			entries.add(ModItems.MISSILE_THERMONUCLEAR);
		});
	}
}
