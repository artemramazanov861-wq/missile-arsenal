package com.missilearsenal.client;

import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;

import com.missilearsenal.entity.MissileEntity;

/**
 * Модель ракеты: корпус, нос, стабилизаторы. Нос направлен в +Z.
 */
public class MissileModel extends EntityModel<MissileEntity> {
	private final ModelPart root;

	public MissileModel(ModelPart root) {
		this.root = root;
	}

	public static TexturedModelData getTexturedModelData() {
		ModelData modelData = new ModelData();
		ModelPartData rootData = modelData.getRoot();

		// корпус 4x4x16 вдоль Z (от -8 до +8)
		rootData.addChild("body",
				ModelPartBuilder.create().uv(0, 0).mirrored(false)
						.cuboid(-2f, -2f, -8f, 4f, 4f, 16f),
				ModelTransform.pivot(0f, 0f, 0f));

		// носовой конус (от +8 до +11)
		rootData.addChild("nose",
				ModelPartBuilder.create().uv(0, 20)
						.cuboid(-1.5f, -1.5f, 8f, 3f, 3f, 3f),
				ModelTransform.pivot(0f, 0f, 0f));

		// стабилизаторы
		rootData.addChild("fin_bottom",
				ModelPartBuilder.create().uv(24, 0)
						.cuboid(-0.5f, 2f, -8f, 1f, 4f, 4f),
				ModelTransform.pivot(0f, 0f, 0f));
		rootData.addChild("fin_top",
				ModelPartBuilder.create().uv(24, 0)
						.cuboid(-0.5f, -6f, -8f, 1f, 4f, 4f),
				ModelTransform.pivot(0f, 0f, 0f));
		rootData.addChild("fin_left",
				ModelPartBuilder.create().uv(24, 0)
						.cuboid(-6f, -0.5f, -8f, 4f, 1f, 4f),
				ModelTransform.pivot(0f, 0f, 0f));
		rootData.addChild("fin_right",
				ModelPartBuilder.create().uv(24, 0)
						.cuboid(2f, -0.5f, -8f, 4f, 1f, 4f),
				ModelTransform.pivot(0f, 0f, 0f));

		return TexturedModelData.of(modelData, 64, 32);
	}

	@Override
	public void setAngles(MissileEntity entity, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
		// статичная модель
	}

	@Override
	public void render(net.minecraft.client.util.math.MatrixStack matrices, net.minecraft.client.render.VertexConsumer vertices,
			int light, int overlay, int color) {
		root.render(matrices, vertices, light, overlay, color);
	}
}
