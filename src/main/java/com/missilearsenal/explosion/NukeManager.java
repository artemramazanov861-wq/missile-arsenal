package com.missilearsenal.explosion;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

import com.missilearsenal.item.MissileType;
import com.missilearsenal.network.ModPayloads;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.network.packet.s2c.play.ParticleS2CPacket;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;

/**
 * Все взрывы мода. Ядерные/термоядерные — поэтапные: кратер удаляется слоями
 * за несколько тиков (чтобы не фризило), параллельно идёт визуальный гриб.
 */
public final class NukeManager {
	private static final Deque<Task> tasks = new ArrayDeque<>();
	private static final int MAX_BLOCKS_PER_TICK = 30_000;
	private static final int MAX_TASKS_PER_TICK = 8;

	private NukeManager() {
	}

	public static void init() {
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (int i = 0; i < MAX_TASKS_PER_TICK && !tasks.isEmpty(); i++) {
				Task task = tasks.poll();
				if (!task.tick()) {
					tasks.addLast(task);
				}
			}
		});
	}

	private interface Task {
		/** @return true если задача завершена */
		boolean tick();

		ServerWorld world();
	}

	// ================= ПУБЛИЧНЫЕ ВЗРЫВЫ =================

	public static void explode(ServerWorld world, Vec3d center, MissileType type) {
		switch (type) {
			case BALLISTIC -> explodeBallistic(world, center);
			case NUCLEAR, THERMONUCLEAR -> explodeNuke(world, center, type);
		}
	}

	/** Баллистическая: обычный мощный ванильный взрыв + дымовая завеса. */
	private static void explodeBallistic(ServerWorld world, Vec3d center) {
		world.createExplosion(null, center.x, center.y, center.z, 8.0f, false,
				World.ExplosionSourceType.MOB);

		// дымовое облако
		emit(world, ParticleTypes.EXPLOSION_EMITTER, center.x, center.y, center.z, 2, 0, 0, 0, 0, 256);
		for (int i = 0; i < 25; i++) {
			emit(world, ParticleTypes.LARGE_SMOKE,
					center.x, center.y + 1, center.z, 2,
					3.0, 2.0, 3.0, 0.05, 256);
		}
		world.playSound(null, center.x, center.y, center.z, SoundEvents.ENTITY_GENERIC_EXPLODE.value(),
				SoundCategory.BLOCKS, 4f, 0.8f);
	}

	/** Ядерная / термоядерная: кратер, огонь, гриб, вспышка, эффекты. */
	private static void explodeNuke(ServerWorld world, Vec3d center, MissileType type) {
		int craterR = type.craterRadius;
		int fireR = type.fireRadius;

		// 1. ГРОМКИЙ ЗВУК
		world.playSound(null, center.x, center.y, center.z, SoundEvents.ENTITY_GENERIC_EXPLODE.value(),
				SoundCategory.BLOCKS, type == MissileType.THERMONUCLEAR ? 10f : 6f, 0.35f);
		world.playSound(null, center.x, center.y, center.z, SoundEvents.ENTITY_GENERIC_EXPLODE.value(),
				SoundCategory.BLOCKS, 6f, 0.7f);

		// 2. УРОН И ЭФФЕКТЫ СУЩЕСТВАМ
		damageEntities(world, center, type);

		// 3. ВСЫПАЕМ ВСПЫШКУ ЭКРАНА ИГРОКАМ РЯДОМ
		float flashAlpha = type == MissileType.THERMONUCLEAR ? 0.95f : 0.45f;
		int flashTicks = type == MissileType.THERMONUCLEAR ? 120 : 50;
		double flashDist = type == MissileType.THERMONUCLEAR ? 768 : 384;
		for (ServerPlayerEntity player : world.getPlayers()) {
			if (player.getPos().distanceTo(center) <= flashDist) {
				ModPayloads.sendFlash(player, flashAlpha, flashTicks);
			}
		}

		// 4. КРАТЕР — порционная задача по слоям
		List<BlockPos> blocks = collectCraterBlocks(world, center, craterR);
		tasks.add(new CraterTask(world, blocks));

		// 5. КОЛЬЦО ОГНЯ
		if (fireR > 0) {
			spawnFireRing(world, center, craterR, fireR);
		}

		// 6. ГРИБ ИЗ ЧАСТИЦ
		tasks.add(new MushroomTask(world, center, craterR));

		// 7. РАДИАЦИОННАЯ ПЫЛЬ ПОСЛЕ ВЗРЫВА
		tasks.add(new RadiationTask(world, center, craterR * 2.0, 300));
	}

	// ================= СОСТАВЛЯЮЩИЕ =================

	private static List<BlockPos> collectCraterBlocks(ServerWorld world, Vec3d center, int radius) {
		List<BlockPos> blocks = new ArrayList<>();
		int cx = MathHelper.floor(center.x);
		int cy = MathHelper.floor(center.y);
		int cz = MathHelper.floor(center.z);

		// итерируем слоями сверху вниз (кратер "проваливается")
		for (int dy = radius; dy >= -radius; dy--) {
			int rSq = radius * radius;
			for (int dx = -radius; dx <= radius; dx++) {
				for (int dz = -radius; dz <= radius; dz++) {
					int distSq = dx * dx + dy * dy + dz * dz;
					if (distSq > rSq) {
						continue;
					}
					// рваный край кратера
					double edgeNoise = 0.93 + world.getRandom().nextDouble() * 0.07;
					if (distSq > rSq * edgeNoise * edgeNoise) {
						continue;
					}
					BlockPos pos = new BlockPos(cx + dx, cy + dy, cz + dz);
					BlockState state = world.getBlockState(pos);
					if (state.isAir() || state.isOf(Blocks.BEDROCK)) {
						continue;
					}
					if (state.getHardness(world, pos) < 0) {
						continue;
					}
					blocks.add(pos);
				}
			}
		}
		return blocks;
	}

	private static void spawnFireRing(ServerWorld world, Vec3d center, int craterR, int fireR) {
		int cx = MathHelper.floor(center.x);
		int cz = MathHelper.floor(center.z);
		int count = (int) ((craterR + fireR) * 8);
		for (int i = 0; i < count; i++) {
			double angle = world.getRandom().nextDouble() * Math.PI * 2;
			double dist = craterR + world.getRandom().nextDouble() * fireR;
			int x = cx + (int) (Math.cos(angle) * dist);
			int z = cz + (int) (Math.sin(angle) * dist);
			int h = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);
			BlockPos surface = new BlockPos(x, h, z);
			BlockState below = world.getBlockState(surface.down());
			if (below.isAir() || below.isLiquid() || below.isOf(Blocks.FIRE)) {
				continue;
			}
			if (world.getRandom().nextInt(3) != 0) {
				world.setBlockState(surface, Blocks.FIRE.getDefaultState(), 3);
			}
		}
	}

	private static void damageEntities(ServerWorld world, Vec3d center, MissileType type) {
		double damageR = type.damageRadius;
		var damageSource = world.getDamageSources().explosion(null);
		Box box = new Box(center.add(-damageR, -damageR, -damageR), center.add(damageR, damageR, damageR));

		for (Entity entity : world.getOtherEntities(null, box)) {
			double dist = entity.getPos().distanceTo(center);
			if (dist > damageR) {
				continue;
			}
			double falloff = 1.0 - (dist / damageR);
			float damage = (float) (falloff * falloff * (type == MissileType.THERMONUCLEAR ? 500 : 120));
			entity.damage(damageSource, damage);

			// отбрасывание
			Vec3d knockDir = entity.getPos().subtract(center).normalize();
			entity.setVelocity(entity.getVelocity().add(knockDir.multiply(falloff * 4.0)));

			// поджиг
			if (dist < damageR * 0.6) {
				entity.setOnFireFor(type == MissileType.THERMONUCLEAR ? 20 : 10);
			}

			// эффекты излучения
			if (entity instanceof LivingEntity living) {
				if (type == MissileType.THERMONUCLEAR) {
					living.addStatusEffect(new StatusEffectInstance(StatusEffects.WITHER, 400, 1));
				} else if (type == MissileType.NUCLEAR) {
					living.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON, 300, 1));
				}
			}
		}
	}

	/**
	 * Своя рассылка частиц: ванильный spawnParticles обрезает дальность,
	 * а гриб надо видеть издалека.
	 */
	private static void emit(ServerWorld world, ParticleEffect effect, double x, double y, double z,
			int count, double dx, double dy, double dz, double speed, double maxDist) {
		ParticleS2CPacket packet = new ParticleS2CPacket(effect, true,
				x, y, z, (float) dx, (float) dy, (float) dz, (float) speed, count);
		for (ServerPlayerEntity player : world.getPlayers()) {
			if (player.squaredDistanceTo(x, y, z) <= maxDist * maxDist) {
				player.networkHandler.sendPacket(packet);
			}
		}
	}

	// ================= ЗАДАЧИ =================

	/** Порционное удаление блоков кратера. */
	private static class CraterTask implements Task {
		private final ServerWorld world;
		private final List<BlockPos> blocks;
		private int index;

		CraterTask(ServerWorld world, List<BlockPos> blocks) {
			this.world = world;
			this.blocks = blocks;
		}

		@Override
		public ServerWorld world() {
			return world;
		}

		@Override
		public boolean tick() {
			int end = Math.min(index + MAX_BLOCKS_PER_TICK, blocks.size());
			for (; index < end; index++) {
				BlockPos pos = blocks.get(index);
				// NOTIFY_LISTENERS без уведомления соседей — без каскадных обновлений
				world.setBlockState(pos, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
			}
			if (index >= blocks.size()) {
				// последняя зачистка: даем жидкости/песку на краю обрушиться
				int size = blocks.size();
				for (int i = 0; i < Math.min(400, size); i++) {
					BlockPos pos = blocks.get(size - 1 - i);
					world.updateNeighborsAlways(pos, Blocks.AIR);
				}
				return true;
			}
			return false;
		}
	}

	/** Анимация гриба: стебель + шляпка из частиц. */
	private static class MushroomTask implements Task {
		private final ServerWorld world;
		private final Vec3d center;
		private final int craterR;
		private int age;

		MushroomTask(ServerWorld world, Vec3d center, int craterR) {
			this.world = world;
			this.center = center;
			this.craterR = craterR;
		}

		@Override
		public ServerWorld world() {
			return world;
		}

		@Override
		public boolean tick() {
			age++;
			var random = world.getRandom();
			double viewDist = craterR >= 40 ? 768 : 512;

			// стемб: колонна облака из центра
			if (age <= 100) {
				double stemH = Math.min(age * 1.0, 80);
				for (int i = 0; i < 8; i++) {
					double y = random.nextDouble() * stemH;
					double rx = (random.nextDouble() - 0.5) * 4;
					double rz = (random.nextDouble() - 0.5) * 4;
					emit(world, ParticleTypes.CLOUD,
							center.x + rx, center.y + y, center.z + rz, 1,
							0.5, 0.3, 0.5, 0.01, viewDist);
				}
				if (age == 1) {
					emit(world, ParticleTypes.FLASH, center.x, center.y + 2, center.z, 1, 0, 0, 0, 0, viewDist);
				}
			}

			// шляпка: расширяющееся кольцо на высоте
			if (age >= 60 && age <= 220) {
				double capProgress = (age - 60) / 160.0;
				double capRadius = 8 + capProgress * (craterR * 1.4);
				double capY = center.y + 60 + capProgress * 18;
				for (int i = 0; i < 6; i++) {
					double angle = random.nextDouble() * Math.PI * 2;
					double r = capRadius * (0.8 + random.nextDouble() * 0.4);
					double x = center.x + Math.cos(angle) * r;
					double z = center.z + Math.sin(angle) * r;
					emit(world, ParticleTypes.LARGE_SMOKE, x, capY, z, 1, 1.5, 0.5, 1.5, 0.01, viewDist);
					if (random.nextInt(3) == 0) {
						emit(world, ParticleTypes.CLOUD, x, capY + 2, z, 1, 1.0, 0.5, 1.0, 0.01, viewDist);
					}
				}
			}

			// первичная ударная волна по земле
			if (age <= 25) {
				double waveR = (age / 25.0) * craterR * 1.6;
				for (int i = 0; i < 10; i++) {
					double angle = random.nextDouble() * Math.PI * 2;
					emit(world, ParticleTypes.CLOUD,
							center.x + Math.cos(angle) * waveR, center.y + 1,
							center.z + Math.sin(angle) * waveR, 1, 0.3, 0.1, 0.3, 0.02, viewDist);
				}
			}

			return age > 220;
		}
	}

	/** Радиационная пыль, висящая над кратером. */
	private static class RadiationTask implements Task {
		private final ServerWorld world;
		private final Vec3d center;
		private final double radius;
		private int age;
		private final int duration;

		RadiationTask(ServerWorld world, Vec3d center, double radius, int duration) {
			this.world = world;
			this.center = center;
			this.radius = radius;
			this.duration = duration;
		}

		@Override
		public ServerWorld world() {
			return world;
		}

		@Override
		public boolean tick() {
			age++;
			var random = world.getRandom();
			if (random.nextInt(3) == 0) {
				double angle = random.nextDouble() * Math.PI * 2;
				double dist = random.nextDouble() * radius;
				emit(world, ParticleTypes.ASH,
						center.x + Math.cos(angle) * dist,
						center.y + 5 + random.nextDouble() * 10,
						center.z + Math.sin(angle) * dist,
						3, 2.0, 3.0, 2.0, 0.01, 256);
			}
			return age > duration;
		}
	}
}
