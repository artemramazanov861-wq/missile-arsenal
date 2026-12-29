package com.missilearsenal.block;

import com.mojang.serialization.MapCodec;

import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import com.missilearsenal.blockentity.LauncherBlockEntity;
import com.missilearsenal.registry.ModBlockEntities;

/**
 * Пусковая установка: открывает GUI с картой, стреляет по выбранной цели.
 * Свойство LOADED = в слоте есть ракета (для рендера ракеты в установке).
 */
public class LauncherBlock extends BlockWithEntity {
	public static final MapCodec<LauncherBlock> CODEC = createCodec(LauncherBlock::new);
	public static final BooleanProperty LOADED = BooleanProperty.of("loaded");

	public LauncherBlock(Settings settings) {
		super(settings);
		setDefaultState(getStateManager().getDefaultState().with(LOADED, false));
	}

	@Override
	protected void appendProperties(StateManager.Builder<net.minecraft.block.Block, BlockState> builder) {
		builder.add(LOADED);
	}

	@Override
	public MapCodec<? extends LauncherBlock> getCodec() {
		return CODEC;
	}

	@Override
	public BlockRenderType getRenderType(BlockState state) {
		return BlockRenderType.MODEL;
	}

	@Override
	public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
		return new LauncherBlockEntity(ModBlockEntities.LAUNCHER, pos, state);
	}

	@Override
	protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
		if (!world.isClient) {
			var be = world.getBlockEntity(pos);
			if (be instanceof LauncherBlockEntity launcher) {
				player.openHandledScreen(launcher.createScreenHandlerFactory());
			}
		}
		return ActionResult.SUCCESS;
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(World world, BlockState state, BlockEntityType<T> type) {
		if (world.isClient) {
			return null;
		}
		return validateTicker(type, ModBlockEntities.LAUNCHER,
				(w, p, s, be) -> be.serverTick(w, p, s));
	}
}
