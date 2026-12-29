package com.missilearsenal.blockentity;

import org.jetbrains.annotations.Nullable;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.SidedInventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkStatus;

import com.missilearsenal.block.LauncherBlock;
import com.missilearsenal.entity.MissileEntity;
import com.missilearsenal.energy.EnergyNetworks;
import com.missilearsenal.energy.SimpleEnergyStorage;
import com.missilearsenal.item.MissileAmmoItem;
import com.missilearsenal.item.MissileType;

/**
 * Сердце мода: пусковая установка.
 * Требует боеприпас в слоте, энергию в сети и цель, выбранную на карте.
 */
public class LauncherBlockEntity extends MachineBlockEntity implements SidedInventory {
	public static final int COUNTDOWN_TICKS = 100;
	public static final int COOLDOWN_TICKS = 40;

	// статусы для GUI
	public static final int STATUS_READY = 0;
	public static final int STATUS_NO_AMMO = 1;
	public static final int STATUS_NO_ENERGY = 2;
	public static final int STATUS_NO_TARGET = 3;
	public static final int STATUS_BAD_RANGE = 4;
	public static final int STATUS_COOLDOWN = 5;

	private final SimpleInventory ammo = new SimpleInventory(1);
	private final SimpleEnergyStorage launcherEnergy = new SimpleEnergyStorage(10_000, 1_000, 1_000);

	@Nullable
	private BlockPos target;
	private int countdown;
	private int cooldown;
	private int status = STATUS_NO_AMMO;

	// кеш для GUI (обновляется в serverTick)
	private long networkEnergy;
	private long networkCapacity;
	private boolean needsRefresh = true;

	public LauncherBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state, 0, 0, 0);
		this.ammo.addListener(i -> {
			markDirty();
			needsRefresh = true;
		});
	}

	@Override
	public SimpleEnergyStorage getEnergy() {
		return launcherEnergy;
	}

	public SimpleInventory getAmmoInventory() {
		return ammo;
	}

	@Nullable
	public BlockPos getTarget() {
		return target;
	}

	public void setTarget(@Nullable BlockPos target) {
		this.target = target;
		needsRefresh = true;
		markDirty();
	}

	public int getCountdown() {
		return countdown;
	}

	public int getStatus() {
		if (countdown > 0) {
			return STATUS_READY;
		}
		if (cooldown > 0) {
			return STATUS_COOLDOWN;
		}
		return status;
	}

	public long getNetworkEnergy() {
		return networkEnergy;
	}

	public long getNetworkCapacity() {
		return networkCapacity;
	}

	private int computeStatus() {
		ItemStack missile = ammo.getStack(0);
		if (missile.isEmpty() || !(missile.getItem() instanceof MissileAmmoItem item)) {
			return STATUS_NO_AMMO;
		}
		if (target == null) {
			return STATUS_NO_TARGET;
		}
		MissileType type = item.getType();
		int distance = (int) Math.sqrt(target.getSquaredDistance(pos));
		if (distance > type.maxRange || distance < type.minRange) {
			return STATUS_BAD_RANGE;
		}
		if (networkEnergy < type.energyCost) {
			return STATUS_NO_ENERGY;
		}
		return STATUS_READY;
	}

	private void refresh() {
		long[] stats = EnergyNetworks.networkStats(world, pos);
		networkEnergy = stats[0];
		networkCapacity = stats[1];
		status = computeStatus();
		needsRefresh = false;
	}

	/** Запрос пуска из GUI. */
	public boolean beginLaunch() {
		if (countdown > 0 || cooldown > 0) {
			return false;
		}
		refresh();
		if (status != STATUS_READY) {
			markDirty();
			return false;
		}
		countdown = COUNTDOWN_TICKS;
		markDirty();
		return true;
	}

	@Override
	public void serverTick(World world, BlockPos pos, BlockState state) {
		// BlockState «заряжено» нужен клиентскому рендеру ракеты в установке
		boolean loadedNow = !ammo.getStack(0).isEmpty();
		if (state.get(LauncherBlock.LOADED) != loadedNow) {
			world.setBlockState(pos, state.with(LauncherBlock.LOADED, loadedNow), Block.NOTIFY_ALL);
		}

		if (cooldown > 0) {
			cooldown--;
		}

		// обновляем кеш сети/статуса для GUI (каждые 5 тиков или сразу после изменений)
		if (needsRefresh || world.getTime() % 5 == 0) {
			refresh();
		}

		if (countdown > 0) {
			countdown--;
			if (countdown % 20 == 0 && countdown > 0) {
				// писк обратного отсчёта
				world.playSound(null, pos, SoundEvents.BLOCK_NOTE_BLOCK_HAT.value(),
						SoundCategory.BLOCKS, 1.5f, 1.8f);
				if (world instanceof net.minecraft.server.world.ServerWorld serverWorld) {
					serverWorld.spawnParticles(ParticleTypes.CLOUD,
							pos.getX() + 0.5, pos.getY() + 2.2, pos.getZ() + 0.5,
							4, 0.4, 0.1, 0.4, 0.02);
				}
			}
			if (countdown == 0) {
				fire();
			}
		}
	}

	private void fire() {
		ItemStack missileStack = ammo.getStack(0);
		if (missileStack.isEmpty() || !(missileStack.getItem() instanceof MissileAmmoItem item)) {
			status = STATUS_NO_AMMO;
			return;
		}
		MissileType type = item.getType();
		if (target == null) {
			status = STATUS_NO_TARGET;
			return;
		}

		int distance = (int) Math.sqrt(target.getSquaredDistance(pos));
		if (distance > type.maxRange || distance < type.minRange) {
			status = STATUS_BAD_RANGE;
			return;
		}

		// тянем энергию из сети (если не хватает — ничего не списывается)
		long pulled = EnergyNetworks.collectEnergy(world, pos, type.energyCost);
		if (pulled < type.energyCost) {
			status = STATUS_NO_ENERGY;
			needsRefresh = true;
			return;
		}

		// греем все генераторы сети
		EnergyNetworks.forEachGenerator(world, pos, gen -> gen.addHeat(type.heatPerLaunch));

		// расходуем боеприпас
		missileStack.decrement(1);
		ammo.markDirty();

		// точка удара: высота поверхности цели
		int impactY = getSurfaceY(world, target);
		Vec3d impactPoint = new Vec3d(target.getX() + 0.5, impactY, target.getZ() + 0.5);
		Vec3d launchPoint = new Vec3d(pos.getX() + 0.5, pos.getY() + 1.6, pos.getZ() + 0.5);

		MissileEntity missile = new MissileEntity(world, launchPoint, impactPoint, type);
		world.spawnEntity(missile);

		// звук запуска
		world.playSound(null, pos, SoundEvents.ENTITY_FIREWORK_ROCKET_LAUNCH,
				SoundCategory.BLOCKS, 3f, 0.6f);
		world.playSound(null, pos, SoundEvents.ENTITY_GENERIC_EXPLODE.value(),
				SoundCategory.BLOCKS, 2f, 0.4f);

		// дымовая завеса от старта
		if (world instanceof net.minecraft.server.world.ServerWorld serverWorld) {
			for (int i = 0; i < 30; i++) {
				serverWorld.spawnParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE,
						pos.getX() + 0.5 + (world.random.nextDouble() - 0.5) * 2.5,
						pos.getY() + 1.8,
						pos.getZ() + 0.5 + (world.random.nextDouble() - 0.5) * 2.5,
						1, 0.1, 0.1, 0.1, 0.01);
			}
		}

		status = computeStatus();
		cooldown = COOLDOWN_TICKS;
		needsRefresh = true;
		markDirty();
	}

	public static int getSurfaceY(World world, BlockPos targetPos) {
		int cx = ChunkSectionPos.getSectionCoord(targetPos.getX());
		int cz = ChunkSectionPos.getSectionCoord(targetPos.getZ());
		var chunk = world.getChunk(cx, cz, ChunkStatus.FULL, true);
		int h = chunk.getHeightmap(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING_NO_LEAVES)
				.get(targetPos.getX() & 15, targetPos.getZ() & 15);
		return MathHelper.clamp(h, world.getBottomY() + 1, world.getTopY() - 1);
	}

	@Override
	protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		super.writeNbt(nbt, lookup);
		nbt.putLong("LauncherEnergy", launcherEnergy.getAmount());
		nbt.putLong("Target", target != null ? target.asLong() : Long.MAX_VALUE);
		nbt.putInt("Countdown", countdown);
		nbt.putInt("Cooldown", cooldown);
		if (!ammo.getStack(0).isEmpty()) {
			nbt.put("AmmoItem", ammo.getStack(0).encode(lookup));
		}
	}

	@Override
	protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		super.readNbt(nbt, lookup);
		launcherEnergy.setAmount(nbt.getLong("LauncherEnergy"));
		long t = nbt.getLong("Target");
		target = t == Long.MAX_VALUE ? null : BlockPos.fromLong(t);
		countdown = nbt.getInt("Countdown");
		cooldown = nbt.getInt("Cooldown");
		var ammoNbt = nbt.getCompound("AmmoItem");
		if (!ammoNbt.isEmpty()) {
			ammo.setStack(0, ItemStack.fromNbtOrEmpty(lookup, ammoNbt));
		} else {
			ammo.setStack(0, ItemStack.EMPTY);
		}
		needsRefresh = true;
	}

	// === Открытие GUI ===

	public net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory<BlockPos> createScreenHandlerFactory() {
		return new net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory<>() {
			@Override
			public BlockPos getScreenOpeningData(net.minecraft.server.network.ServerPlayerEntity player) {
				return getPos();
			}

			@Override
			public net.minecraft.text.Text getDisplayName() {
				return net.minecraft.text.Text.translatable("block.missile_arsenal.launcher");
			}

			@Override
			public net.minecraft.screen.ScreenHandler createMenu(int syncId, net.minecraft.entity.player.PlayerInventory inventory,
					net.minecraft.entity.player.PlayerEntity player) {
				return new com.missilearsenal.screen.LauncherScreenHandler(syncId, inventory, getPos(), LauncherBlockEntity.this);
			}
		};
	}

	// === SidedInventory: слот ракеты доступен воронкам ===

	@Override
	public int size() {
		return ammo.size();
	}

	@Override
	public boolean isEmpty() {
		return ammo.isEmpty();
	}

	@Override
	public ItemStack getStack(int slot) {
		return ammo.getStack(slot);
	}

	@Override
	public ItemStack removeStack(int slot, int amount) {
		return ammo.removeStack(slot, amount);
	}

	@Override
	public ItemStack removeStack(int slot) {
		return ammo.removeStack(slot);
	}

	@Override
	public void setStack(int slot, ItemStack stack) {
		ammo.setStack(slot, stack);
	}

	@Override
	public void clear() {
		ammo.clear();
	}

	@Override
	public boolean canPlayerUse(PlayerEntity player) {
		return ammo.canPlayerUse(player);
	}

	@Override
	public int[] getAvailableSlots(Direction side) {
		return new int[] { 0 };
	}

	@Override
	public boolean canInsert(int slot, ItemStack stack, @Nullable Direction dir) {
		return stack.getItem() instanceof MissileAmmoItem;
	}

	@Override
	public boolean canExtract(int slot, ItemStack stack, Direction dir) {
		return countdown <= 0;
	}
}
