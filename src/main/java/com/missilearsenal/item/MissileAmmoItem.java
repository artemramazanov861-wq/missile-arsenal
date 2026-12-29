package com.missilearsenal.item;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.List;

/**
 * Боеприпас-ракета. Три вида, характеристики из MissileType.
 */
public class MissileAmmoItem extends Item {
	private final MissileType type;

	public MissileAmmoItem(MissileType type, Settings settings) {
		super(settings);
		this.type = type;
	}

	public MissileType getType() {
		return type;
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType options) {
		tooltip.add(Text.translatable("tooltip.missile_arsenal.energy_cost", type.energyCost)
				.formatted(Formatting.AQUA));
		tooltip.add(Text.translatable("tooltip.missile_arsenal.blast_radius", type.craterRadius)
				.formatted(Formatting.RED));
		tooltip.add(Text.translatable("tooltip.missile_arsenal.max_range", type.maxRange)
				.formatted(Formatting.GRAY));
		if (type == MissileType.NUCLEAR) {
			tooltip.add(Text.translatable("tooltip.missile_arsenal.nuclear_note").formatted(Formatting.GOLD));
		} else if (type == MissileType.THERMONUCLEAR) {
			tooltip.add(Text.translatable("tooltip.missile_arsenal.thermonuclear_note").formatted(Formatting.LIGHT_PURPLE));
		}
		super.appendTooltip(stack, context, tooltip, options);
	}
}
