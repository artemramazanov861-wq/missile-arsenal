package com.missilearsenal.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import com.missilearsenal.explosion.NukeManager;
import com.missilearsenal.item.MissileType;
import com.missilearsenal.registry.ModEntities;

/**
 * Ракета: вертикальный старт, дуга (квадратичная Безье), пикирование на цель.
 */
public class MissileEntity extends Entity {
	private static final TrackedData<Byte> TYPE = DataTracker.registerData(MissileEntity.class, TrackedDataHandlerRegistry.BYTE);

	private MissileType missileType = MissileType.BALLISTIC;
	private Vec3d start = Vec3d.ZERO;
	private Vec3d target = Vec3d.ZERO;
	private Vec3d control = Vec3d.ZERO;
	private int progress;
	private int totalTicks = 60;
	// чанки, которые ракета временно держит загруженными на сервере
	private final java.util.Set<Long> forcedChunks = new java.util.HashSet<>();

	public MissileEntity(EntityType<?> type, World world) {
		super(type, world);
		setNoGravity(true);
		setInvulnerable(true);
	}

	public MissileEntity(World world, Vec3d launchPoint, Vec3d targetPoint, MissileType type) {
		this(ModEntities.MISSILE, world);
		this.missileType = type;
		this.start = launchPoint;
		this.target = targetPoint;
		setPosition(launchPoint);
		computeTrajectory();
		dataTracker.set(TYPE, (byte) type.ordinal());
	}

	public MissileType getMissileType() {
		return MissileType.values()[MathHelper.clamp(dataTracker.get(TYPE), 0, MissileType.values().length - 1)];
	}

	private void computeTrajectory() {
		double dx = target.x - start.x;
		double dz = target.z - start.z;
		double horiz = Math.sqrt(dx * dx + dz * dz);
		double apex = Math.max(start.y, target.y) + (missileType == MissileType.BALLISTIC ? 60 : 120);
		control = new Vec3d(start.x + dx * 0.35, apex, start.z + dz * 0.35);
		totalTicks = (int) MathHelper.clamp(horiz / missileType.flightSpeed, 40, 1600);
		// гарантируем время на набор высоты
		int climbTicks = (int) ((apex - start.y) / 1.2);
		totalTicks = Math.max(totalTicks, climbTicks * 2);
	}

	@Override
	protected void initDataTracker(DataTracker.Builder builder) {
		builder.add(TYPE, (byte) MissileType.BALLISTIC.ordinal());
	}

	@Override
	public void tick() {
		super.tick();

		if (getWorld().isClient) {
			spawnTrail();
			return;
		}

		progress++;
		double t = (double) progress / (double) totalTicks;
		double u = 1.0 - t;

		if (progress > totalTicks || progress > 1600) {
			impact();
			return;
		}

		// квадратичная Безье: B(t) = (1-t)^2*P0 + 2(1-t)t*P1 + t^2*P2
		Vec3d newPos = bezier(t);

		// Держим чанк ракеты и чанк «впереди» загруженными, иначе в незагруженных
		// чанках ракета замирает и никогда не долетает до дальней цели.
		if (getWorld() instanceof ServerWorld serverWorld) {
			double tAhead = Math.min(1.0, (progress + 25.0) / totalTicks);
			updateChunkLoading(serverWorld, newPos, bezier(tAhead));
		}

		// столкновение с горой на полпути
		if (progress > 20 && t < 0.97) {
			var state = getWorld().getBlockState(BlockPos.ofFloored(newPos));
			if (!state.isAir() && !state.isLiquid()) {
				impact();
				return;
			}
		}

		// ориентация по производной кривой
		Vec3d tangent = new Vec3d(
				2 * u * (control.x - start.x) + 2 * t * (target.x - control.x),
				2 * u * (control.y - start.y) + 2 * t * (target.y - control.y),
				2 * u * (control.z - start.z) + 2 * t * (target.z - control.z));
		if (tangent.lengthSquared() > 1.0e-6) {
			tangent = tangent.normalize();
			setYaw((float) (MathHelper.atan2(tangent.x, tangent.z) * (180.0 / Math.PI)) - 90.0f);
			setPitch((float) (-(MathHelper.atan2(tangent.y, Math.sqrt(tangent.x * tangent.x + tangent.z * tangent.z)) * (180.0 / Math.PI))));
		}

		// запоминаем прошлую позицию для плавной интерполяции рендера
		this.prevX = getX();
		this.prevY = getY();
		this.prevZ = getZ();
		this.prevYaw = getYaw();
		this.prevPitch = getPitch();
		this.lastRenderX = getX();
		this.lastRenderY = getY();
		this.lastRenderZ = getZ();

		setPosition(newPos);
		setVelocity(tangent);
	}

	private Vec3d bezier(double t) {
		double u = 1.0 - t;
		double bx = u * u * start.x + 2 * u * t * control.x + t * t * target.x;
		double by = u * u * start.y + 2 * u * t * control.y + t * t * target.y;
		double bz = u * u * start.z + 2 * u * t * control.z + t * t * target.z;
		return new Vec3d(bx, by, bz);
	}

	private void updateChunkLoading(ServerWorld world, Vec3d current, Vec3d ahead) {
		java.util.Set<Long> desired = new java.util.HashSet<>();
		desired.add(chunkKey(current.x, current.z));
		desired.add(chunkKey(ahead.x, ahead.z));

		var it = forcedChunks.iterator();
		while (it.hasNext()) {
			long key = it.next();
			if (!desired.contains(key)) {
				world.setChunkForced(net.minecraft.util.math.ChunkPos.getPackedX(key),
						net.minecraft.util.math.ChunkPos.getPackedZ(key), false);
				it.remove();
			}
		}
		for (long key : desired) {
			if (forcedChunks.add(key)) {
				world.setChunkForced(net.minecraft.util.math.ChunkPos.getPackedX(key),
						net.minecraft.util.math.ChunkPos.getPackedZ(key), true);
			}
		}
	}

	private static long chunkKey(double x, double z) {
		return net.minecraft.util.math.ChunkPos.toLong(
				MathHelper.floor(x) >> 4, MathHelper.floor(z) >> 4);
	}

	private void releaseForcedChunks() {
		if (forcedChunks.isEmpty()) {
			return;
		}
		if (getWorld() instanceof ServerWorld serverWorld) {
			for (long key : forcedChunks) {
				serverWorld.setChunkForced(net.minecraft.util.math.ChunkPos.getPackedX(key),
						net.minecraft.util.math.ChunkPos.getPackedZ(key), false);
			}
		}
		forcedChunks.clear();
	}

	@Override
	public void remove(RemovalReason reason) {
		releaseForcedChunks();
		super.remove(reason);
	}

	private void impact() {
		if (getWorld() instanceof ServerWorld serverWorld) {
			NukeManager.explode(serverWorld, getPos(), getMissileType());
		}
		discard();
	}

	private void spawnTrail() {
		Vec3d pos = getLerpedPos(1.0f);
		var world = getWorld();
		MissileType type = getMissileType();
		int flameCount = type == MissileType.BALLISTIC ? 2 : 4;

		for (int i = 0; i < flameCount; i++) {
			world.addParticle(ParticleTypes.FLAME,
					pos.x + (world.getRandom().nextDouble() - 0.5) * 0.3,
					pos.y + (world.getRandom().nextDouble() - 0.5) * 0.3,
					pos.z + (world.getRandom().nextDouble() - 0.5) * 0.3,
					-world.getRandom().nextDouble() * 0.1,
					-world.getRandom().nextDouble() * 0.1,
					-world.getRandom().nextDouble() * 0.1);
		}
		world.addParticle(ParticleTypes.LARGE_SMOKE,
				pos.x, pos.y, pos.z, 0, -0.05, 0);
		if (type != MissileType.BALLISTIC && world.getRandom().nextInt(2) == 0) {
			world.addParticle(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE,
					pos.x, pos.y - 0.5, pos.z, 0, 0.02, 0);
		}
	}

	@Override
	public boolean isFireImmune() {
		return true;
	}

	@Override
	public boolean canHit() {
		return false;
	}

	@Override
	protected void readCustomDataFromNbt(NbtCompound nbt) {
		progress = nbt.getInt("Progress");
		start = new Vec3d(nbt.getDouble("StartX"), nbt.getDouble("StartY"), nbt.getDouble("StartZ"));
		target = new Vec3d(nbt.getDouble("TargetX"), nbt.getDouble("TargetY"), nbt.getDouble("TargetZ"));
		int typeOrdinal = MathHelper.clamp(nbt.getInt("MissileType"), 0, MissileType.values().length - 1);
		missileType = MissileType.values()[typeOrdinal];
		dataTracker.set(TYPE, (byte) typeOrdinal);
		computeTrajectory();
	}

	@Override
	protected void writeCustomDataToNbt(NbtCompound nbt) {
		nbt.putInt("Progress", progress);
		nbt.putInt("MissileType", missileType.ordinal());
		nbt.putDouble("StartX", start.x);
		nbt.putDouble("StartY", start.y);
		nbt.putDouble("StartZ", start.z);
		nbt.putDouble("TargetX", target.x);
		nbt.putDouble("TargetY", target.y);
		nbt.putDouble("TargetZ", target.z);
	}
}
