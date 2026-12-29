package com.missilearsenal.screen;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.Property;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.util.math.BlockPos;

import com.missilearsenal.blockentity.LauncherBlockEntity;
import com.missilearsenal.item.MissileAmmoItem;
import com.missilearsenal.registry.ModScreenHandlers;

/**
 * Контейнер GUI пусковой установки.
 * Слот боеприпаса + свойства (энергия сети, отсчёт, цель, статус).
 */
public class LauncherScreenHandler extends ScreenHandler {
	private LauncherBlockEntity launcher; // null на клиенте
	private Inventory ammoInventory;
	public BlockPos launcherPos;

	// зеркала свойств (клиент получает их через setProperty)
	// свойства синхронизируются как short, поэтому энергия делится на 100,
	// а координаты цели передаются двумя половинами (старшая и младшая часть)
	private int countdown;
	private int status;
	private int networkEnergy;
	private int networkCapacity;
	private int targetXHigh;
	private int targetXLow;
	private int targetZHigh;
	private int targetZLow;
	private int hasTarget;
	private int ammoType = -1;

	// позиции слотов (совпадают с текстурой launcher.png 320x232)
	public static final int AMMO_SLOT_X = 16;
	public static final int AMMO_SLOT_Y = 32;

	public LauncherScreenHandler(int syncId, PlayerInventory playerInventory, BlockPos pos, LauncherBlockEntity launcher) {
		this(syncId, playerInventory);
		this.launcherPos = pos.toImmutable();
		this.launcher = launcher;
		this.ammoInventory = launcher.getAmmoInventory();
		addProperties();
		addSlots(playerInventory);
	}

	/** Клиентский конструктор: фиктивный инвентарь, данные через свойства. */
	public LauncherScreenHandler(int syncId, PlayerInventory playerInventory, BlockPos pos) {
		this(syncId, playerInventory);
		this.launcherPos = pos.toImmutable();
		this.launcher = null;
		this.ammoInventory = new SimpleInventory(1);
		addProperties();
		addSlots(playerInventory);
	}

	private LauncherScreenHandler(int syncId, PlayerInventory playerInventory) {
		super(ModScreenHandlers.LAUNCHER, syncId);
	}

	private void addProperties() {
		addProperty(new Property() {
			@Override
			public int get() {
				return launcher != null ? launcher.getCountdown() : 0;
			}

			@Override
			public void set(int value) {
			}
		});
		addProperty(new Property() {
			@Override
			public int get() {
				return launcher != null ? launcher.getStatus() : 0;
			}

			@Override
			public void set(int value) {
			}
		});
		addProperty(new Property() {
			@Override
			public int get() {
				return launcher != null ? (int) Math.min(32767, launcher.getNetworkEnergy() / 100) : 0;
			}

			@Override
			public void set(int value) {
			}
		});
		addProperty(new Property() {
			@Override
			public int get() {
				return launcher != null ? (int) Math.min(32767, launcher.getNetworkCapacity() / 100) : 0;
			}

			@Override
			public void set(int value) {
			}
		});
		addProperty(new Property() { // targetX старшая часть
			@Override
			public int get() {
				return launcher != null && launcher.getTarget() != null ? launcher.getTarget().getX() >> 16 : 0;
			}

			@Override
			public void set(int value) {
			}
		});
		addProperty(new Property() { // targetZ старшая часть
			@Override
			public int get() {
				return launcher != null && launcher.getTarget() != null ? launcher.getTarget().getZ() >> 16 : 0;
			}

			@Override
			public void set(int value) {
			}
		});
		addProperty(new Property() { // hasTarget
			@Override
			public int get() {
				return launcher != null && launcher.getTarget() != null ? 1 : 0;
			}

			@Override
			public void set(int value) {
			}
		});
		addProperty(new Property() { // тип боеприпаса (-1 пусто)
			@Override
			public int get() {
				if (launcher == null) {
					return -1;
				}
				ItemStack stack = launcher.getAmmoInventory().getStack(0);
				return stack.getItem() instanceof MissileAmmoItem ammo ? ammo.getType().ordinal() : -1;
			}

			@Override
			public void set(int value) {
			}
		});
		addProperty(new Property() { // targetX младшая часть
			@Override
			public int get() {
				return launcher != null && launcher.getTarget() != null ? launcher.getTarget().getX() & 0xFFFF : 0;
			}

			@Override
			public void set(int value) {
			}
		});
		addProperty(new Property() { // targetZ младшая часть
			@Override
			public int get() {
				return launcher != null && launcher.getTarget() != null ? launcher.getTarget().getZ() & 0xFFFF : 0;
			}

			@Override
			public void set(int value) {
			}
		});
	}

	@Override
	public void setProperty(int index, int value) {
		switch (index) {
			case PROP_COUNTDOWN -> countdown = value;
			case PROP_STATUS -> status = value;
			case PROP_NETWORK_ENERGY -> networkEnergy = value;
			case PROP_NETWORK_CAPACITY -> networkCapacity = value;
			case PROP_TARGET_X -> targetXHigh = value;
			case PROP_TARGET_Z -> targetZHigh = value;
			case PROP_TARGET_X_LOW -> targetXLow = value;
			case PROP_TARGET_Z_LOW -> targetZLow = value;
			case PROP_HAS_TARGET -> hasTarget = value;
			case PROP_AMMO_TYPE -> ammoType = value;
		}
		super.setProperty(index, value);
	}

	// индексы свойств
	public static final int PROP_COUNTDOWN = 0;
	public static final int PROP_STATUS = 1;
	public static final int PROP_NETWORK_ENERGY = 2;
	public static final int PROP_NETWORK_CAPACITY = 3;
	public static final int PROP_TARGET_X = 4;
	public static final int PROP_TARGET_Z = 5;
	public static final int PROP_HAS_TARGET = 6;
	public static final int PROP_AMMO_TYPE = 7;
	public static final int PROP_TARGET_X_LOW = 8;
	public static final int PROP_TARGET_Z_LOW = 9;

	public int getCountdown() {
		return countdown;
	}

	public int getStatus() {
		return status;
	}

	/** Энергия сети в единицах по 100 (точно передаётся в GUI). */
	public long getNetworkEnergy() {
		return (long) networkEnergy * 100;
	}

	/** Ёмкость сети в единицах по 100. */
	public long getNetworkCapacity() {
		return (long) networkCapacity * 100;
	}

	public boolean hasTarget() {
		return hasTarget == 1;
	}

	public int getTargetX() {
		return (targetXHigh << 16) | (targetXLow & 0xFFFF);
	}

	public int getTargetZ() {
		return (targetZHigh << 16) | (targetZLow & 0xFFFF);
	}

	public int getAmmoTypeOrdinal() {
		return ammoType;
	}

	private void addSlots(PlayerInventory playerInventory) {
		// слот боеприпаса (только ракеты)
		addSlot(new Slot(ammoInventory, 0, AMMO_SLOT_X, AMMO_SLOT_Y) {
			@Override
			public boolean canInsert(ItemStack stack) {
				return stack.getItem() instanceof MissileAmmoItem;
			}
		});

		// инвентарь игрока
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				addSlot(new Slot(playerInventory, 9 + row * 9 + col, 79 + col * 18, 152 + row * 18));
			}
		}
		// хотбар
		for (int col = 0; col < 9; col++) {
			addSlot(new Slot(playerInventory, col, 79 + col * 18, 210));
		}
	}

	@Override
	public ItemStack quickMove(PlayerEntity player, int slotIndex) {
		var slots = this.slots;
		Slot slot = slots.get(slotIndex);
		if (slot == null || !slot.hasStack()) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = slot.getStack();
		ItemStack original = stack.copy();

		if (slotIndex == 0) {
			// из слота ракеты в инвентарь игрока
			if (!this.insertItem(stack, 1, slots.size(), true)) {
				return ItemStack.EMPTY;
			}
		} else {
			// из инвентаря игрока в слот ракеты, если это ракета
			if (!(stack.getItem() instanceof MissileAmmoItem)) {
				return ItemStack.EMPTY;
			}
			if (!this.insertItem(stack, 0, 1, false)) {
				return ItemStack.EMPTY;
			}
		}

		if (stack.isEmpty()) {
			slot.setStack(ItemStack.EMPTY);
		} else {
			slot.markDirty();
		}
		return original;
	}

	@Override
	public boolean canUse(PlayerEntity player) {
		return true;
	}
}
