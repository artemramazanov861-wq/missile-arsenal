package com.missilearsenal.blockentity;

import java.util.Map;

import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;

import com.missilearsenal.energy.EnergyNetworks;

/**
 * Генератор: сжигает топливо печи, выдаёт энергию, толкает её соседям.
 * Каждая ракета греет генератор. Перегрелся (100) — взрывается как динамит.
 */
public class GeneratorBlockEntity extends MachineBlockEntity {
	public static final float HEAT_MAX = 100.0f;
	public static final float HEAT_DECAY_PER_TICK = 0.25f;
	public static final int GENERATION_PER_TICK = 40;
	public static final int PUSH_PER_TICK = 200;

	public static final int STATUS_IDLE = 0;
	public static final int STATUS_BURNING = 1;
	public static final int STATUS_HOT = 2;

	private final SimpleInventory fuel = new SimpleInventory(1);
	private float heat;
	private int burnTicks;
	private int fuelTotalTicks;
	// кеш для GUI
	private int statusForGui;

	public GeneratorBlockEntity(BlockEntityType<?> type, BlockPos pos, net.minecraft.block.BlockState state) {
		super(type, pos, state, 20_000, 0, 300);
		this.fuel.addListener(i -> markDirty());
	}

	public SimpleInventory getFuelInventory() {
		return fuel;
	}

	/** Суммарная энергия всей сети (генератор + соседние батареи/установки). */
	public long getNetworkEnergy() {
		return world != null ? EnergyNetworks.networkEnergy(world, pos) : 0;
	}

	/** Суммарная ёмкость сети. */
	public long getNetworkCapacity() {
		return world != null ? EnergyNetworks.networkCapacity(world, pos) : 0;
	}

	public float getHeat() {
		return heat;
	}

	public int getStatusForGui() {
		return statusForGui;
	}

	public void addHeat(float amount) {
		heat = Math.min(HEAT_MAX, heat + amount);
		markDirty();
	}

	@Override
	public void serverTick(World world, BlockPos pos, net.minecraft.block.BlockState state) {
		if (!(world instanceof net.minecraft.server.world.ServerWorld serverWorld)) {
			return;
		}
		boolean burning = false;

		// остывание
		if (heat > 0) {
			heat = Math.max(0, heat - HEAT_DECAY_PER_TICK);
		}

		// ПЕРЕГРЕВ - БАБАХ!
		if (heat >= HEAT_MAX) {
			overheatExplosion(world, pos);
			return;
		}

		// генерация при горении
		if (burnTicks > 0) {
			burnTicks--;
			energy.addInternal(GENERATION_PER_TICK);
			burning = true;
		} else {
			// запускаем новое топливо, если есть куда девать энергию
			ItemStack fuelStack = fuel.getStack(0);
			if (!fuelStack.isEmpty() && !energy.isFull()) {
				int burnTime = getFuelTime(fuelStack);
				if (burnTime > 0) {
					fuelTotalTicks = burnTime;
					burnTicks = burnTime;
					fuelStack.decrement(1);
					markDirty();
					burning = true;
				}
			}
		}

		// выталкиваем энергию соседям
		if (!energy.isEmpty()) {
			pushEnergyToNeighbors(world, pos);
		}

		// предупреждения о перегреве
		if (heat >= 90) {
			world.playSound(null, pos, SoundEvents.BLOCK_FIRE_EXTINGUISH, SoundCategory.BLOCKS, 0.6f, 0.4f);
			serverWorld.spawnParticles(ParticleTypes.FLAME,
					pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5,
					3, 0.3, 0.2, 0.3, 0.01);
			statusForGui = STATUS_HOT;
		} else if (heat >= 70) {
			serverWorld.spawnParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,
					pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5,
					2, 0.2, 0.1, 0.2, 0.005);
			statusForGui = STATUS_HOT;
		} else {
			statusForGui = burning ? STATUS_BURNING : STATUS_IDLE;
		}

		if (world.getTime() % 20 == 0) {
			markDirty();
		}
	}

	private void pushEnergyToNeighbors(World world, BlockPos pos) {
		long available = energy.extract(PUSH_PER_TICK, true);
		if (available <= 0) {
			return;
		}
		long pushed = 0;
		for (Direction dir : Direction.values()) {
			if (pushed >= available) {
				break;
			}
			var neighborBe = world.getBlockEntity(pos.offset(dir));
			if (neighborBe == null || neighborBe instanceof GeneratorBlockEntity) {
				continue;
			}
			var storage = EnergyNetworks.storageOf(neighborBe);
			if (storage == null) {
				continue;
			}
			// отдаём не больше, чем реально выработано (available), а не "из воздуха"
			long inserted = storage.insert(available - pushed, false);
			if (inserted > 0) {
				pushed += inserted;
				neighborBe.markDirty();
			}
		}
		if (pushed > 0) {
			energy.extract(pushed, false);
			markDirty();
		}
	}

	private void overheatExplosion(World world, BlockPos pos) {
		// взрыв как у динамита (сила 4)
		world.removeBlock(pos, false);
		world.createExplosion(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
				4.0f, false, World.ExplosionSourceType.TNT);
	}

	private static Map<net.minecraft.item.Item, Integer> fuelTimes;

	/** Можно ли сжигать этот предмет в генераторе. */
	public static boolean isValidFuel(ItemStack stack) {
		return !stack.isEmpty() && getFuelTime(stack) > 0;
	}

	private static int getFuelTime(ItemStack stack) {
		// любое топливо печи, кроме ведра лавы (слишком имба для генератора)
		if (fuelTimes == null) {
			fuelTimes = net.minecraft.block.entity.AbstractFurnaceBlockEntity.createFuelTimeMap();
		}
		Integer time = fuelTimes.get(stack.getItem());
		if (time == null) {
			return 0;
		}
		if (stack.getItem() == Items.LAVA_BUCKET) {
			return time / 4;
		}
		return time;
	}

	public float getBurnProgress() {
		if (fuelTotalTicks <= 0) {
			return 0;
		}
		return (float) burnTicks / (float) fuelTotalTicks;
	}

	public boolean isBurning() {
		return burnTicks > 0;
	}

	@Override
	protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		super.writeNbt(nbt, lookup);
		nbt.putFloat("Heat", heat);
		nbt.putInt("BurnTicks", burnTicks);
		nbt.putInt("FuelTotalTicks", fuelTotalTicks);
		if (!fuel.getStack(0).isEmpty()) {
			nbt.put("FuelItem", fuel.getStack(0).encode(lookup));
		}
	}

	@Override
	protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		super.readNbt(nbt, lookup);
		heat = nbt.getFloat("Heat");
		burnTicks = nbt.getInt("BurnTicks");
		fuelTotalTicks = nbt.getInt("FuelTotalTicks");
		var fuelNbt = nbt.getCompound("FuelItem");
		if (!fuelNbt.isEmpty()) {
			fuel.setStack(0, ItemStack.fromNbtOrEmpty(lookup, fuelNbt));
		} else {
			fuel.setStack(0, ItemStack.EMPTY);
		}
	}

	// открытый слот топлива для воронок
	public net.minecraft.inventory.Inventory getFuelSlot() {
		return fuel;
	}
}
