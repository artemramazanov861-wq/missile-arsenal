package com.missilearsenal.network;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;

import com.missilearsenal.MissileArsenal;
import com.missilearsenal.blockentity.LauncherBlockEntity;

/**
 * Сетевые пакеты мода:
 * C2S — выбор цели на карте и кнопка ПУСК,
 * S2C — вспышка экрана при ядерном взрыве.
 */
public final class ModPayloads {
	// ===== C2S =====

	public record SetTargetPayload(BlockPos launcher, BlockPos target) implements CustomPayload {
		public static final Id<SetTargetPayload> ID = new Id<>(MissileArsenal.id("set_target"));
		public static final PacketCodec<RegistryByteBuf, SetTargetPayload> CODEC = PacketCodec.tuple(
				BlockPos.PACKET_CODEC, SetTargetPayload::launcher,
				BlockPos.PACKET_CODEC, SetTargetPayload::target,
				SetTargetPayload::new);

		@Override
		public Id<? extends CustomPayload> getId() {
			return ID;
		}
	}

	public record LaunchPayload(BlockPos launcher) implements CustomPayload {
		public static final Id<LaunchPayload> ID = new Id<>(MissileArsenal.id("launch"));
		public static final PacketCodec<RegistryByteBuf, LaunchPayload> CODEC = PacketCodec.tuple(
				BlockPos.PACKET_CODEC, LaunchPayload::launcher,
				LaunchPayload::new);

		@Override
		public Id<? extends CustomPayload> getId() {
			return ID;
		}
	}

	// ===== S2C =====

	public record FlashPayload(float alpha, int durationTicks) implements CustomPayload {
		public static final Id<FlashPayload> ID = new Id<>(MissileArsenal.id("screen_flash"));
		public static final PacketCodec<RegistryByteBuf, FlashPayload> CODEC = PacketCodec.tuple(
				PacketCodecs.FLOAT, FlashPayload::alpha,
				PacketCodecs.VAR_INT, FlashPayload::durationTicks,
				FlashPayload::new);

		@Override
		public Id<? extends CustomPayload> getId() {
			return ID;
		}
	}

	public static void sendFlash(ServerPlayerEntity player, float alpha, int durationTicks) {
		ServerPlayNetworking.send(player, new FlashPayload(alpha, durationTicks));
	}

	// ===== РЕГИСТРАЦИЯ =====

	public static void init() {
		PayloadTypeRegistry.playC2S().register(SetTargetPayload.ID, SetTargetPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(LaunchPayload.ID, LaunchPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(FlashPayload.ID, FlashPayload.CODEC);

		ServerPlayNetworking.registerGlobalReceiver(SetTargetPayload.ID, (payload, context) -> {
			ServerPlayerEntity player = context.player();
			BlockEntity be = player.getServerWorld().getBlockEntity(payload.launcher());
			if (be instanceof LauncherBlockEntity launcher
					&& player.getBlockPos().getSquaredDistance(payload.launcher()) < 64) {
				// цель может быть любой в пределах максимальной дальности;
				// слишком близкая/далёкая для конкретной ракеты цель отсеется при пуске
				BlockPos target = payload.target().toImmutable();
				int distance = (int) Math.sqrt(target.getSquaredDistance(payload.launcher()));
				if (distance <= com.missilearsenal.item.MissileType.THERMONUCLEAR.maxRange) {
					launcher.setTarget(target);
				}
			}
		});

		ServerPlayNetworking.registerGlobalReceiver(LaunchPayload.ID, (payload, context) -> {
			ServerPlayerEntity player = context.player();
			BlockEntity be = player.getServerWorld().getBlockEntity(payload.launcher());
			if (be instanceof LauncherBlockEntity launcher
					&& player.getBlockPos().getSquaredDistance(payload.launcher()) < 64) {
				launcher.beginLaunch();
			}
		});
	}
}
