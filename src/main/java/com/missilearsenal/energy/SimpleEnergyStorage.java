package com.missilearsenal.energy;

/**
 * Простая внутренняя энергия мода (без внешних API).
 * Хранится в каждом BlockEntity, передаётся при стоянии блоков вплотную.
 */
public class SimpleEnergyStorage {
	private final long capacity;
	private final long maxInsert;
	private final long maxExtract;
	protected long amount;

	public SimpleEnergyStorage(long capacity, long maxInsert, long maxExtract) {
		this.capacity = capacity;
		this.maxInsert = maxInsert;
		this.maxExtract = maxExtract;
	}

	public long getAmount() {
		return amount;
	}

	public long getCapacity() {
		return capacity;
	}

	public long insert(long maxAmount, boolean simulate) {
		if (maxInsert == 0 || maxAmount <= 0) {
			return 0;
		}
		long inserted = Math.min(maxAmount, Math.min(maxInsert, capacity - amount));
		if (!simulate && inserted > 0) {
			amount += inserted;
		}
		return inserted;
	}

	public long extract(long maxAmount, boolean simulate) {
		if (maxExtract == 0 || maxAmount <= 0) {
			return 0;
		}
		long extracted = Math.min(maxAmount, Math.min(maxExtract, amount));
		if (!simulate && extracted > 0) {
			amount -= extracted;
		}
		return extracted;
	}

	public boolean isFull() {
		return amount >= capacity;
	}

	/**
	 * Внутренняя выработка: добавляет энергию напрямую, игнорируя лимит maxInsert.
	 */
	public long addInternal(long amount) {
		if (amount <= 0) {
			return 0;
		}
		long added = Math.min(amount, capacity - this.amount);
		if (added > 0) {
			this.amount += added;
		}
		return added;
	}

	/**
	 * Внутреннее списание (передача по сети, пуск): игнорирует лимит maxExtract.
	 */
	public long extractInternal(long maxAmount) {
		if (maxAmount <= 0) {
			return 0;
		}
		long extracted = Math.min(maxAmount, amount);
		if (extracted > 0) {
			amount -= extracted;
		}
		return extracted;
	}

	public boolean isEmpty() {
		return amount <= 0;
	}

	public void setAmount(long value) {
		this.amount = Math.min(Math.max(0, value), capacity);
	}
}
