package com.missilearsenal.block;

import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import com.missilearsenal.blockentity.GeneratorBlockEntity;
import com.missilearsenal.registry.ModBlockEntities;
import com.missilearsenal.screen.GeneratorScreenHandler;

/**
 * Генератор: жжёт топливо, греется от пусков ракет, взрывается при перегреве.
 */
public class GeneratorBlock extends BlockWithEntity {
	public static final com.mojang.serialization.MapCodec<GeneratorBlock> CODEC = createCodec(GeneratorBlock::new);

	public GeneratorBlock(Settings settings) {
		super(settings);
	}

	@Override
	public com.mojang.serialization.MapCodec<? extends GeneratorBlock> getCodec() {
		return CODEC;
	}

	@Override
	public BlockRenderType getRenderType(BlockState state) {
		return BlockRenderType.MODEL;
	}

	@Override
	public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
		return new GeneratorBlockEntity(ModBlockEntities.GENERATOR, pos, state);
	}

	@Override
	protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
		if (!world.isClient) {
			var be = world.getBlockEntity(pos);
			if (be instanceof GeneratorBlockEntity generator) {
				player.openHandledScreen(new net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory<BlockPos>() {
					@Override
					public BlockPos getScreenOpeningData(net.minecraft.server.network.ServerPlayerEntity player2) {
						return pos;
					}

					@Override
					public net.minecraft.text.Text getDisplayName() {
						return net.minecraft.text.Text.translatable("block.missile_arsenal.generator");
					}

					@Override
					public net.minecraft.screen.ScreenHandler createMenu(int syncId,
							net.minecraft.entity.player.PlayerInventory inventory, net.minecraft.entity.player.PlayerEntity player2) {
						return new GeneratorScreenHandler(syncId, inventory, pos, generator);
					}
				});
			}
		}
		return ActionResult.SUCCESS;
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(World world, BlockState state, BlockEntityType<T> type) {
		if (world.isClient) {
			return null;
		}
		return validateTicker(type, ModBlockEntities.GENERATOR,
				(w, p, s, be) -> be.serverTick(w, p, s));
	}
}
