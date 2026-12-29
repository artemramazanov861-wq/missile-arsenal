package com.missilearsenal.block;

import com.mojang.serialization.MapCodec;

import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import com.missilearsenal.blockentity.BatteryBlockEntity;
import com.missilearsenal.registry.ModBlockEntities;

/**
 * Батарея: буфер энергии на 100 000. Требует тикер, чтобы перекачивать
 * энергию соседним установкам и батареям (генератор → батарея → установка).
 */
public class BatteryBlock extends BlockWithEntity {
	public static final MapCodec<BatteryBlock> CODEC = createCodec(BatteryBlock::new);

	public BatteryBlock(Settings settings) {
		super(settings);
	}

	@Override
	public MapCodec<? extends BatteryBlock> getCodec() {
		return CODEC;
	}

	@Override
	public BlockRenderType getRenderType(BlockState state) {
		return BlockRenderType.MODEL;
	}

	@Override
	public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
		return new BatteryBlockEntity(ModBlockEntities.BATTERY, pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(World world, BlockState state, BlockEntityType<T> type) {
		if (world.isClient) {
			return null;
		}
		return validateTicker(type, ModBlockEntities.BATTERY,
				(w, p, s, be) -> be.serverTick(w, p, s));
	}
}
