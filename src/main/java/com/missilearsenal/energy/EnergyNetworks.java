package com.missilearsenal.energy;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import com.missilearsenal.blockentity.BatteryBlockEntity;
import com.missilearsenal.blockentity.GeneratorBlockEntity;
import com.missilearsenal.blockentity.LauncherBlockEntity;

import net.minecraft.block.entity.BlockEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;

/**
 * Энергосеть без кабелей: блоки мода (установка, генератор, батарея)
 * соединяются, если стоят вплотную. Поиск в ширину от установки.
 */
public final class EnergyNetworks {
	private static final int MAX_NODES = 256;

	private EnergyNetworks() {
	}

	public static boolean isEnergyBlock(BlockEntity be) {
		return be instanceof LauncherBlockEntity || be instanceof GeneratorBlockEntity
				|| be instanceof BatteryBlockEntity;
	}

	public static SimpleEnergyStorage storageOf(BlockEntity be) {
		if (be instanceof LauncherBlockEntity l) {
			return l.getEnergy();
		}
		if (be instanceof GeneratorBlockEntity g) {
			return g.getEnergy();
		}
		if (be instanceof BatteryBlockEntity b) {
			return b.getEnergy();
		}
		return null;
	}

	/** Все блоки энергосети, достижимые от origin (включая сам origin, если это энергоблок). */
	public static List<BlockEntity> collectNodes(World world, BlockPos origin) {
		List<BlockEntity> nodes = new ArrayList<>();
		BlockEntity start = world.getBlockEntity(origin);
		if (start == null || !isEnergyBlock(start)) {
			return nodes;
		}
		Set<BlockPos> visited = new HashSet<>();
		ArrayDeque<BlockPos> queue = new ArrayDeque<>();
		queue.add(origin);
		visited.add(origin);

		while (!queue.isEmpty() && visited.size() <= MAX_NODES) {
			BlockPos pos = queue.poll();
			BlockEntity be = world.getBlockEntity(pos);
			if (be == null) {
				continue;
			}
			nodes.add(be);
			for (Direction dir : Direction.values()) {
				BlockPos next = pos.offset(dir);
				if (!visited.contains(next) && visited.size() < MAX_NODES) {
					BlockEntity nextBe = world.getBlockEntity(next);
					if (nextBe != null && isEnergyBlock(nextBe)) {
						visited.add(next);
						queue.add(next);
					}
				}
			}
		}
		return nodes;
	}

	/** Суммарная энергия и ёмкость кластера: [0] — энергия, [1] — ёмкость. */
	public static long[] networkStats(World world, BlockPos origin) {
		long energy = 0;
		long capacity = 0;
		for (BlockEntity be : collectNodes(world, origin)) {
			SimpleEnergyStorage storage = storageOf(be);
			if (storage != null) {
				energy += storage.getAmount();
				capacity += storage.getCapacity();
			}
		}
		return new long[] { energy, capacity };
	}

	/** Суммарная энергия в кластере (для отображения в GUI). */
	public static long networkEnergy(World world, BlockPos origin) {
		return networkStats(world, origin)[0];
	}

	/** Суммарная ёмкость кластера. */
	public static long networkCapacity(World world, BlockPos origin) {
		return networkStats(world, origin)[1];
	}

	/**
	 * Списывает amount энергии из сети (без лимита maxExtract на отдельный блок).
	 * Если энергии не хватает — ничего не списывает и возвращает 0.
	 */
	public static long collectEnergy(World world, BlockPos origin, long amount) {
		if (amount <= 0) {
			return 0;
		}
		List<BlockEntity> nodes = collectNodes(world, origin);
		long total = 0;
		for (BlockEntity be : nodes) {
			SimpleEnergyStorage storage = storageOf(be);
			if (storage != null) {
				total += storage.getAmount();
			}
		}
		if (total < amount) {
			return 0;
		}
		long collected = 0;
		for (BlockEntity be : nodes) {
			if (collected >= amount) {
				break;
			}
			SimpleEnergyStorage storage = storageOf(be);
			if (storage == null) {
				continue;
			}
			long got = storage.extractInternal(amount - collected);
			if (got > 0) {
				collected += got;
				be.markDirty();
			}
		}
		return collected;
	}

	/** Обходит кластер и вызывает callback для каждого генератора (нагрев при пуске). */
	public static void forEachGenerator(World world, BlockPos origin, Consumer<GeneratorBlockEntity> consumer) {
		for (BlockEntity be : collectNodes(world, origin)) {
			if (be instanceof GeneratorBlockEntity gen) {
				consumer.accept(gen);
			}
		}
	}
}
