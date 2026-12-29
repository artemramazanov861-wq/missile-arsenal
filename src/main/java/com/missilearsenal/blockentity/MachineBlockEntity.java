package com.missilearsenal.blockentity;

import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import com.missilearsenal.energy.SimpleEnergyStorage;

/**
 * Общая база для наших энерго-блоков.
 */
public abstract class MachineBlockEntity extends BlockEntity {
	protected final SimpleEnergyStorage energy;

	protected MachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state,
			long capacity, long maxInsert, long maxExtract) {
		super(type, pos, state);
		this.energy = new SimpleEnergyStorage(capacity, maxInsert, maxExtract);
	}

	public SimpleEnergyStorage getEnergy() {
		return energy;
	}

	@Override
	protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		super.writeNbt(nbt, lookup);
		nbt.putLong("Energy", energy.getAmount());
	}

	@Override
	protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		super.readNbt(nbt, lookup);
		energy.setAmount(nbt.getLong("Energy"));
	}

	public void serverTick(World world, BlockPos pos, BlockState state) {
	}
}
