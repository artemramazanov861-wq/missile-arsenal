package com.missilearsenal.blockentity;

import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;

import com.missilearsenal.energy.SimpleEnergyStorage;

/**
 * Батарея: буфер энергии на 100 000. Сама перекачивает энергию соседним
 * установкам и батареям (до 200 за тик), чтобы цепочки генератор → батарея → установка работали.
 */
public class BatteryBlockEntity extends MachineBlockEntity {
	public static final int PUSH_PER_TICK = 200;

	public BatteryBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state, 100_000, 1_000, 1_000);
	}

	@Override
	public void serverTick(World world, BlockPos pos, BlockState state) {
		if (energy.isEmpty()) {
			return;
		}
		long available = energy.extract(PUSH_PER_TICK, true);
		if (available <= 0) {
			return;
		}
		long pushed = 0;
		for (Direction dir : Direction.values()) {
			if (pushed >= available) {
				break;
			}
			var neighbor = world.getBlockEntity(pos.offset(dir));
			SimpleEnergyStorage target = null;
			if (neighbor instanceof LauncherBlockEntity launcher) {
				target = launcher.getEnergy();
			} else if (neighbor instanceof BatteryBlockEntity battery) {
				target = battery.getEnergy();
			}
			if (target == null) {
				continue;
			}
			long inserted = target.insert(available - pushed, false);
			if (inserted > 0) {
				pushed += inserted;
				neighbor.markDirty();
			}
		}
		if (pushed > 0) {
			energy.extract(pushed, false);
			markDirty();
		}
	}
}
