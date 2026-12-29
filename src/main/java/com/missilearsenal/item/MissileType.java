package com.missilearsenal.item;

/**
 * Тип боеголовки ракеты. Все игровые характеристики ракет собраны здесь.
 */
public enum MissileType {
	// energyCost - сколько единиц энергии съедает запуск
	// heatPerLaunch - сколько тепла получает каждый генератор в сети
	// craterRadius - радиус кратера (блоки)
	// fireRadius - радиус кольца огня вокруг кратера
	// damageRadius - радиус поражения существ
	// maxRange - максимальная дальность пуска (блоки)
	// minRange - минимальная дальность (иначе бабахнет у себя)
	// flightSpeed - блоков за тик в горизонтальном полёте
	BALLISTIC("ballistic", 1_000, 10, 7, 0, 18, 512, 24, 6.0),
	NUCLEAR("nuclear", 5_000, 25, 25, 12, 45, 1024, 32, 3.0),
	THERMONUCLEAR("thermonuclear", 20_000, 50, 55, 16, 80, 2048, 48, 2.5);

	public final String name_;
	public final int energyCost;
	public final float heatPerLaunch;
	public final int craterRadius;
	public final int fireRadius;
	public final int damageRadius;
	public final int maxRange;
	public final int minRange;
	public final double flightSpeed;

	MissileType(String name, int energyCost, float heatPerLaunch, int craterRadius, int fireRadius,
			int damageRadius, int maxRange, int minRange, double flightSpeed) {
		this.name_ = name;
		this.energyCost = energyCost;
		this.heatPerLaunch = heatPerLaunch;
		this.craterRadius = craterRadius;
		this.fireRadius = fireRadius;
		this.damageRadius = damageRadius;
		this.maxRange = maxRange;
		this.minRange = minRange;
		this.flightSpeed = flightSpeed;
	}

	public String translationKey() {
		return "item.missile_arsenal.missile_" + name_;
	}
}
