package com.missilearsenal.client;

import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

import com.missilearsenal.MissileArsenal;
import com.missilearsenal.entity.MissileEntity;

/**
 * Рендер ракеты с ориентацией по скорости полёта.
 */
public class MissileEntityRenderer extends EntityRenderer<MissileEntity> {
	private static final Identifier TEXTURE = Identifier.of(MissileArsenal.MOD_ID, "textures/entity/missile.png");
	private final MissileModel model;

	public MissileEntityRenderer(EntityRendererFactory.Context context) {
		super(context);
		this.model = new MissileModel(context.getPart(ModModelLayers.MISSILE));
	}

	@Override
	public void render(MissileEntity entity, float yaw, float tickDelta, MatrixStack matrices,
			VertexConsumerProvider vertexConsumers, int light) {
		matrices.push();

		float lerpedYaw = MathHelper.lerpAngleDegrees(tickDelta, entity.prevYaw, entity.getYaw());
		float lerpedPitch = MathHelper.lerp(tickDelta, entity.prevPitch, entity.getPitch());

		// модель смотрит в +Z: выравниваем по направлению полёта
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(lerpedYaw + 90.0f));
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(lerpedPitch));

		VertexConsumer vertexConsumer = vertexConsumers.getBuffer(RenderLayer.getEntityCutoutNoCull(TEXTURE));
		model.render(matrices, vertexConsumer, light, OverlayTexture.DEFAULT_UV, 0xFFFFFFFF);

		matrices.pop();
		super.render(entity, yaw, tickDelta, matrices, vertexConsumers, light);
	}

	@Override
	public Identifier getTexture(MissileEntity entity) {
		return TEXTURE;
	}
}
