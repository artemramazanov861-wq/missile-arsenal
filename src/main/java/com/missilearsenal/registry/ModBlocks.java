package com.missilearsenal.registry;

import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.MapColor;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.util.Identifier;

import com.missilearsenal.MissileArsenal;
import com.missilearsenal.block.BatteryBlock;
import com.missilearsenal.block.GeneratorBlock;
import com.missilearsenal.block.LauncherBlock;

/**
 * Регистрация блоков мода.
 */
public class ModBlocks {
	public static final Block LAUNCHER = register("launcher",
			new LauncherBlock(settings()
					.strength(3.5f, 8f)
					.nonOpaque()
					.mapColor(MapColor.IRON_GRAY)));
	public static final Block GENERATOR = register("generator",
			new GeneratorBlock(settings()
					.strength(3.5f, 8f)
					.nonOpaque()
					.mapColor(MapColor.ORANGE)));
	public static final Block BATTERY = register("battery",
			new BatteryBlock(settings()
					.strength(3.0f, 8f)
					.nonOpaque()
					.mapColor(MapColor.CYAN)));

	private static AbstractBlock.Settings settings() {
		return AbstractBlock.Settings.create()
				.sounds(BlockSoundGroup.METAL)
				.requiresTool();
	}

	private static Block register(String name, Block block) {
		Block registered = Registry.register(Registries.BLOCK, Identifier.of(MissileArsenal.MOD_ID, name), block);
		Registry.register(Registries.ITEM, Identifier.of(MissileArsenal.MOD_ID, name),
				new BlockItem(registered, new Item.Settings()));
		return registered;
	}

	public static void init() {
		// статическая инициализация выше
	}
}
