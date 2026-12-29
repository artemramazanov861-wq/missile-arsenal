package com.missilearsenal.client;

import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.util.Identifier;

import com.missilearsenal.MissileArsenal;

/**
 * Слои моделей на клиенте.
 */
public class ModModelLayers {
	public static final EntityModelLayer MISSILE = new EntityModelLayer(
			Identifier.of(MissileArsenal.MOD_ID, "missile"), "main");
}
