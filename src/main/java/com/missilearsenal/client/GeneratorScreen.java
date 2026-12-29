package com.missilearsenal.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

import com.missilearsenal.MissileArsenal;
import com.missilearsenal.screen.GeneratorScreenHandler;

/**
 * Экран генератора: топливо, энергия и главное — шкала ТЕПЛА.
 * При 100% генератор взрывается!
 */
public class GeneratorScreen extends HandledScreen<GeneratorScreenHandler> {
	private static final Identifier GUI_TEXTURE = Identifier.of(MissileArsenal.MOD_ID, "textures/gui/generator.png");

	public GeneratorScreen(GeneratorScreenHandler handler, PlayerInventory inventory, Text title) {
		super(handler, inventory, title);
		this.backgroundWidth = 176;
		this.backgroundHeight = 166;
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		super.render(context, mouseX, mouseY, delta);
		drawBars(context);
	}

	@Override
	protected void drawBackground(DrawContext context, float delta, int mouseX, int mouseY) {
		context.drawTexture(GUI_TEXTURE, x, y, 0, 0, backgroundWidth, backgroundHeight, 176, 166);
	}

	private void drawBars(DrawContext context) {
		// энергия (синяя), горизонтальная
		long energy = handler.getEnergy();
		long capacity = handler.getCapacity();
		float energyRatio = capacity > 0 ? MathHelper.clamp((float) energy / capacity, 0f, 1f) : 0f;
		context.fill(x + 14, y + 58, x + 160, y + 64, 0xFF1A1E26);
		context.fill(x + 14, y + 58, x + 14 + (int) (146 * energyRatio), y + 64, 0xFF3AC6FF);
		context.drawTextWithShadow(textRenderer,
				Text.translatable("gui.missile_arsenal.energy", energy, capacity),
				x + 14, y + 48, 0xFFBFD8E8);

		// тепло (красная), горизонтальная — ЭТО ВАЖНО
		float heat = handler.getHeat(); // 0..100
		float heatRatio = MathHelper.clamp(heat / 100f, 0f, 1f);
		int heatColor = heat >= 90 ? 0xFFFF1010 : heat >= 70 ? 0xFFFF5A10 : 0xFFFFA010;
		context.fill(x + 14, y + 76, x + 160, y + 82, 0xFF1A1E26);
		context.fill(x + 14, y + 76, x + 14 + (int) (146 * heatRatio), y + 82, heatColor);
		String heatText = Text.translatable("gui.missile_arsenal.heat", (int) heat).getString();
		int blink = (int) heat >= 90 && (System.currentTimeMillis() / 500) % 2 == 0 ? 0xFFFF5050 : 0xFFE8D8B8;
		context.drawTextWithShadow(textRenderer, heatText, x + 14, y + 66, blink);

		// статус
		String statusKey = switch (handler.getStatus()) {
			case GeneratorBlockEntityStatuses.BURNING -> "gui.missile_arsenal.generator_burning";
			case GeneratorBlockEntityStatuses.HOT -> "gui.missile_arsenal.generator_hot";
			default -> "gui.missile_arsenal.generator_idle";
		};
		context.drawTextWithShadow(textRenderer, Text.translatable(statusKey), x + 14, y + 86, 0xFF888888);
	}

	/** Просто константы статусов генератора для switch выше. */
	private static final class GeneratorBlockEntityStatuses {
		private static final int BURNING = 1;
		private static final int HOT = 2;
	}
}
