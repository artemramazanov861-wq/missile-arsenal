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

import com.missilearsenal.blockentity.GeneratorBlockEntity;
import com.missilearsenal.registry.ModScreenHandlers;

/**
 * Контейнер GUI генератора: слот топлива + шкалы тепла и энергии.
 */
public class GeneratorScreenHandler extends ScreenHandler {
	private final GeneratorBlockEntity generator;

	// зеркала свойств для клиента
	private int heat;
	private int energy;
	private int capacity;
	private int burn;
	private int status;

	public static final int FUEL_SLOT_X = 80;
	public static final int FUEL_SLOT_Y = 30;

	public GeneratorScreenHandler(int syncId, PlayerInventory playerInventory, BlockPos pos, GeneratorBlockEntity generator) {
		super(ModScreenHandlers.GENERATOR, syncId);
		this.generator = generator;
		addProperties();
		addSlots(playerInventory);
	}

	public GeneratorScreenHandler(int syncId, PlayerInventory playerInventory, BlockPos pos) {
		super(ModScreenHandlers.GENERATOR, syncId);
		this.generator = null;
		addProperties();
		addSlots(playerInventory);
	}

	private void addProperties() {
		addProperty(new Property() { // тепло x10
			@Override
			public int get() {
				return generator != null ? (int) (generator.getHeat() * 10) : 0;
			}

			@Override
			public void set(int value) {
			}
		});
		addProperty(new Property() { // энергия сети / 100
			@Override
			public int get() {
				return generator != null ? (int) Math.min(32767, generator.getNetworkEnergy() / 100) : 0;
			}

			@Override
			public void set(int value) {
			}
		});
		addProperty(new Property() { // ёмкость сети / 100
			@Override
			public int get() {
				return generator != null ? (int) Math.min(32767, generator.getNetworkCapacity() / 100) : 0;
			}

			@Override
			public void set(int value) {
			}
		});
		addProperty(new Property() { // прогресс горения x100
			@Override
			public int get() {
				return generator != null ? (int) (generator.getBurnProgress() * 100) : 0;
			}

			@Override
			public void set(int value) {
			}
		});
		addProperty(new Property() { // статус: 0 покой, 1 горит, 2 горячий
			@Override
			public int get() {
				return generator != null ? generator.getStatusForGui() : 0;
			}

			@Override
			public void set(int value) {
			}
		});
	}

	@Override
	public void setProperty(int index, int value) {
		switch (index) {
			case PROP_HEAT -> heat = value;
			case PROP_ENERGY -> energy = value;
			case PROP_CAPACITY -> capacity = value;
			case PROP_BURN -> burn = value;
			case PROP_STATUS -> status = value;
		}
		super.setProperty(index, value);
	}

	public static final int PROP_HEAT = 0;
	public static final int PROP_ENERGY = 1;
	public static final int PROP_BURN = 2;
	public static final int PROP_STATUS = 3;
	public static final int PROP_CAPACITY = 4;

	public float getHeat() {
		return heat / 10f;
	}

	/** Энергия сети (в ваттах/единицах). */
	public long getEnergy() {
		return (long) energy * 100L;
	}

	/** Суммарная ёмкость сети. */
	public long getCapacity() {
		return (long) capacity * 100L;
	}

	public float getBurnProgress() {
		return burn / 100f;
	}

	public int getStatus() {
		return status;
	}

	private void addSlots(PlayerInventory playerInventory) {
		Inventory fuelInventory = generator != null ? generator.getFuelSlot() : new SimpleInventory(1);
		addSlot(new Slot(fuelInventory, 0, FUEL_SLOT_X, FUEL_SLOT_Y) {
			@Override
			public boolean canInsert(ItemStack stack) {
				return GeneratorBlockEntity.isValidFuel(stack);
			}
		});

		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				addSlot(new Slot(playerInventory, 9 + row * 9 + col, 8 + col * 18, 84 + row * 18));
			}
		}
		for (int col = 0; col < 9; col++) {
			addSlot(new Slot(playerInventory, col, 8 + col * 18, 142));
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
			if (!this.insertItem(stack, 1, slots.size(), true)) {
				return ItemStack.EMPTY;
			}
		} else {
			if (!GeneratorBlockEntity.isValidFuel(stack)) {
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
