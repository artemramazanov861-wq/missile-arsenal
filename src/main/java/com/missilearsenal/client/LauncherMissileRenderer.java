package com.missilearsenal.client;

import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;

import com.missilearsenal.MissileArsenal;
import com.missilearsenal.block.LauncherBlock;
import com.missilearsenal.blockentity.LauncherBlockEntity;

/**
 * Рисует ракету, стоящую в пусковой установке, пока в слоте есть боеприпас.
 */
public class LauncherMissileRenderer implements BlockEntityRenderer<LauncherBlockEntity> {
	private static final Identifier TEXTURE = Identifier.of(MissileArsenal.MOD_ID, "textures/entity/missile.png");
	// модель в пиксельных единицах (1 px = 1/16 блока); 0.07 блока на пиксель
	// даёт ракету высотой ~1.33 блока и шириной ~0.28 блока
	private static final float SCALE = 0.07f;
	private static final double TABLE_TOP = 11.0 / 16.0;
	private static final double TAIL_PIXELS = 8.0;

	private final MissileModel model;

	public LauncherMissileRenderer(BlockEntityRendererFactory.Context context) {
		this.model = new MissileModel(context.getLayerModelPart(ModModelLayers.MISSILE));
	}

	@Override
	public void render(LauncherBlockEntity entity, float tickDelta, MatrixStack matrices,
			VertexConsumerProvider vertexConsumers, int light, int overlay) {
		if (!entity.getCachedState().get(LauncherBlock.LOADED)) {
			return;
		}
		matrices.push();
		// модель ракеты лежит вдоль Z (-8..+11); ставим её вертикально на пусковой стол (y = 11/16)
		matrices.translate(0.5, TABLE_TOP + TAIL_PIXELS * SCALE, 0.5);
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-90f));
		matrices.scale(SCALE, SCALE, SCALE);
		VertexConsumer vertexConsumer = vertexConsumers.getBuffer(RenderLayer.getEntityCutoutNoCull(TEXTURE));
		model.render(matrices, vertexConsumer, light, overlay, 0xFFFFFFFF);
		matrices.pop();
	}
}
