package com.missilearsenal.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;

/**
 * Белая вспышка экрана при ядерном/термоядерном взрыве.
 */
public final class HudFlash {
	private static float alpha;
	private static int ticksLeft;
	private static int duration;

	private HudFlash() {
	}

	public static void trigger(float a, int ticks) {
		alpha = a;
		ticksLeft = ticks;
		duration = Math.max(1, ticks);
	}

	public static void render(DrawContext context, RenderTickCounter tickCounter) {
		if (ticksLeft > 0) {
			ticksLeft--;
			float fade = (float) ticksLeft / (float) duration;
			int a = (int) (alpha * fade * 255.0f);
			if (a > 0) {
				int width = context.getScaledWindowWidth();
				int height = context.getScaledWindowHeight();
				context.fill(0, 0, width, height, (a << 24) | 0x00FFFFFF);
			}
		}
	}
}
