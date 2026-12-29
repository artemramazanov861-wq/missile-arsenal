package com.missilearsenal.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;

import com.missilearsenal.MissileArsenal;
import com.missilearsenal.blockentity.LauncherBlockEntity;
import com.missilearsenal.item.MissileType;
import com.missilearsenal.network.ModPayloads;
import com.missilearsenal.screen.LauncherScreenHandler;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/**
 * Экран пусковой установки в духе Far Cry 6:
 * слева — боеприпас, энергия, статус и кнопка ПУСК,
 * справа — живая карта мира, кликом ставим цель.
 */
public class LauncherScreen extends HandledScreen<LauncherScreenHandler> {
	private static final Identifier GUI_TEXTURE = Identifier.of(MissileArsenal.MOD_ID, "textures/gui/launcher.png");

	// геометрия экрана
	public static final int MAP_X = 148;
	public static final int MAP_Y = 8;
	public static final int MAP_SIZE = 160; // на экране
	// блоков на тексель: от самого детального к самому общему (последний покрывает ±2304 — всю дальность термоядерной)
	private static final int[] ZOOM_LEVELS = { 1, 2, 4, 8, 16, 24 };
	private static final int DEFAULT_ZOOM = 1;

	private final MapCanvas canvas = MapCanvas.getInstance();
	private final BlockPos launcherPos;
	private int zoomIndex = DEFAULT_ZOOM;
	private int rebuildTimer;
	private ButtonWidget launchButton;

	public LauncherScreen(LauncherScreenHandler handler, PlayerInventory inventory, Text title) {
		super(handler, inventory, title);
		this.launcherPos = handler.launcherPos;
		this.backgroundWidth = 320;
		this.backgroundHeight = 264;
	}

	@Override
	public void init() {
		super.init();
		rebuildTimer = 0;

		launchButton = ButtonWidget.builder(Text.translatable("gui.missile_arsenal.launch"), button -> {
			ClientPlayNetworking.send(new ModPayloads.LaunchPayload(launcherPos));
		}).dimensions(x + 10, y + 52, 84, 20).build();
		addDrawableChild(launchButton);

		canvas.rebuild(client.world, launcherPos, ZOOM_LEVELS[zoomIndex]);
	}

	@Override
	protected void handledScreenTick() {
		super.handledScreenTick();
		if (--rebuildTimer <= 0) {
			canvas.rebuild(client.world, launcherPos, ZOOM_LEVELS[zoomIndex]);
			rebuildTimer = 60;
		}
		// кнопка активна, только когда сервер реально готов к пуску
		launchButton.active = handler.getCountdown() <= 0
				&& handler.getStatus() == LauncherBlockEntity.STATUS_READY;
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		// super.render сам рисует фон и виджеты
		super.render(context, mouseX, mouseY, delta);
		drawMap(context);
		drawInfo(context);
		drawCountdown(context);
		drawMouse(context, mouseX, mouseY);
	}

	@Override
	protected void drawBackground(DrawContext context, float delta, int mouseX, int mouseY) {
		context.drawTexture(GUI_TEXTURE, x, y, 0, 0, backgroundWidth, backgroundHeight, 320, 264);
	}

	private void drawMap(DrawContext context) {
		int mx = x + MAP_X;
		int my = y + MAP_Y;

		// сама карта (192 текселя -> 160 экранных пикселей)
		context.drawTexture(canvas.getTextureId(), mx, my, MAP_SIZE, MAP_SIZE,
				0.0f, 0.0f, MapCanvas.SIZE, MapCanvas.SIZE, MapCanvas.SIZE, MapCanvas.SIZE);

		// рамка
		int border = 0xFF3A4454;
		context.fill(mx - 1, my - 1, mx + MAP_SIZE + 1, my, border);
		context.fill(mx - 1, my + MAP_SIZE, mx + MAP_SIZE + 1, my + MAP_SIZE + 1, border);
		context.fill(mx - 1, my, mx, my + MAP_SIZE, border);
		context.fill(mx + MAP_SIZE, my, mx + MAP_SIZE + 1, my + MAP_SIZE, border);

		// маркер установки (центр карты) — зелёный ромб
		int cx = mx + MAP_SIZE / 2;
		int cy = my + MAP_SIZE / 2;
		context.fill(cx - 3, cy - 3, cx + 3, cy + 3, 0xFF54FF54);
		context.fill(cx - 1, cy - 1, cx + 1, cy + 1, 0xFF0A3A0A);

		// радиусы текущего боеприпаса
		int ammoType = handler.getAmmoTypeOrdinal();
		if (ammoType >= 0 && ammoType < MissileType.values().length) {
			MissileType type = MissileType.values()[ammoType];
			drawRangeCircle(context, mx, my, type.maxRange, 0xFFFF5A5A);
			drawRangeCircle(context, mx, my, type.minRange, 0xFFFFD24A);
		}

		// маркер цели — красный крест (у края карты, если цель за пределами обзора)
		if (handler.hasTarget()) {
			int tx = MathHelper.clamp(canvas.texelX(handler.getTargetX()), 4, MapCanvas.SIZE - 5);
			int ty = MathHelper.clamp(canvas.texelY(handler.getTargetZ()), 4, MapCanvas.SIZE - 5);
			int sx = mx + tx * MAP_SIZE / MapCanvas.SIZE;
			int sy = my + ty * MAP_SIZE / MapCanvas.SIZE;
			context.fill(sx - 5, sy - 1, sx + 5, sy + 2, 0xFFFF2A2A);
			context.fill(sx - 1, sy - 5, sx + 2, sy + 5, 0xFFFF2A2A);
			context.fill(sx - 6, sy - 6, sx - 4, sy - 4, 0xFFFFFFFF);
			context.fill(sx + 5, sy - 6, sx + 7, sy - 4, 0xFFFFFFFF);
			context.fill(sx - 6, sy + 5, sx - 4, sy + 7, 0xFFFFFFFF);
			context.fill(sx + 5, sy + 5, sx + 7, sy + 7, 0xFFFFFFFF);
		}

		// подпись масштаба
		int halfExtent = (MapCanvas.SIZE / 2) * canvas.blocksPerTexel;
		context.drawTextWithShadow(textRenderer,
				Text.translatable("gui.missile_arsenal.map_view", halfExtent),
				mx + 4, my + MAP_SIZE - 12, 0xFFC8D4E6);
	}

	private void drawRangeCircle(DrawContext context, int mx, int my, int rangeBlocks, int color) {
		double texelRadius = (double) rangeBlocks / canvas.blocksPerTexel;
		double screenRadius = texelRadius * MAP_SIZE / MapCanvas.SIZE;
		if (screenRadius < 4) {
			return; // слишком маленький
		}
		// большой радиус не пропускаем: точки вне карты просто не рисуются,
		// поэтому у краёв карты видно дугу окружности
		double cx = mx + MAP_SIZE / 2.0;
		double cy = my + MAP_SIZE / 2.0;
		int step = screenRadius > 20 ? 1 : 2;
		for (int a = 0; a < 360; a += step) {
			double rad = Math.toRadians(a);
			int px = (int) Math.round(cx + Math.cos(rad) * screenRadius);
			int py = (int) Math.round(cy + Math.sin(rad) * screenRadius);
			if (px >= mx && px < mx + MAP_SIZE && py >= my && py < my + MAP_SIZE) {
				context.fill(px, py, px + 1, py + 1, color);
			}
		}
	}

	private void drawInfo(DrawContext context) {
		int tx = x + 14;
		var textRenderer = this.textRenderer;

		// энергия сети
		long energy = handler.getNetworkEnergy();
		long capacity = handler.getNetworkCapacity();
		float energyRatio = capacity > 0 ? (float) energy / capacity : 0f;

		context.drawTextWithShadow(textRenderer,
				Text.translatable("gui.missile_arsenal.energy_label"), tx, y + 76, 0xFFBFD8E8);
		context.fill(x + 14, y + 87, x + 98, y + 94, 0xFF1A1E26);
		context.fill(x + 14, y + 87, x + 14 + (int) (84 * MathHelper.clamp(energyRatio, 0f, 1f)), y + 94, 0xFF3AC6FF);
		context.drawTextWithShadow(textRenderer, energy + " / " + capacity, tx, y + 96, 0xFFE6F2FA);

		// статус
		int status = handler.getStatus();
		int statusColor = status == LauncherBlockEntity.STATUS_READY ? 0xFF7CFF7C
				: status == LauncherBlockEntity.STATUS_COOLDOWN ? 0xFFFFC24A : 0xFFFF6A6A;
		context.drawTextWithShadow(textRenderer,
				Text.translatable("gui.missile_arsenal.status." + status),
				tx, y + 110, statusColor);

		// боеприпас
		int ammoType = handler.getAmmoTypeOrdinal();
		if (ammoType >= 0 && ammoType < MissileType.values().length) {
			MissileType type = MissileType.values()[ammoType];
			context.drawTextWithShadow(textRenderer,
					Text.translatable("gui.missile_arsenal.loaded", Text.translatable(type.translationKey())),
					tx, y + 122, 0xFFE8D8B8);
			int distance = handler.hasTarget()
					? (int) Math.sqrt(Math.pow(handler.getTargetX() - launcherPos.getX(), 2)
							+ Math.pow(handler.getTargetZ() - launcherPos.getZ(), 2))
					: 0;
			context.drawTextWithShadow(textRenderer,
					Text.translatable("gui.missile_arsenal.distance", distance),
					tx, y + 134, 0xFFBFD8E8);
		} else {
			context.drawTextWithShadow(textRenderer,
					Text.translatable("gui.missile_arsenal.insert_ammo"),
					tx, y + 122, 0xFF888888);
		}

		// цель
		if (handler.hasTarget()) {
			context.drawTextWithShadow(textRenderer,
					Text.translatable("gui.missile_arsenal.target", handler.getTargetX(), handler.getTargetZ()),
					tx, y + 147, 0xFFFFB0B0);
		} else {
			context.drawTextWithShadow(textRenderer,
					Text.translatable("gui.missile_arsenal.target_none"),
					tx, y + 147, 0xFF888888);
		}
	}

	private void drawCountdown(DrawContext context) {
		int countdown = handler.getCountdown();
		if (countdown > 0) {
			int seconds = (countdown + 19) / 20;
			String text = Text.translatable("gui.missile_arsenal.countdown", seconds).getString();
			int mx = x + MAP_X;
			int width = textRenderer.getWidth(text);
			int blink = (countdown % 20 < 10) ? 0xFFFF2A2A : 0xFFA00000;
			context.drawTextWithShadow(textRenderer, text,
					mx + MAP_SIZE / 2 - width / 2, y + MAP_Y + 24, blink);
		}
	}

	private void drawMouse(DrawContext context, double mouseX, double mouseY) {
		// подсказка под курсором на карте
		int mx = x + MAP_X;
		int my = y + MAP_Y;
		if (mouseX >= mx && mouseX < mx + MAP_SIZE && mouseY >= my && mouseY < my + MAP_SIZE) {
			double texelX = (mouseX - mx) * (double) MapCanvas.SIZE / MAP_SIZE;
			double texelY = (mouseY - my) * (double) MapCanvas.SIZE / MAP_SIZE;
			int wx = canvas.worldXAt(texelX);
			int wz = canvas.worldZAt(texelY);
			String hint = wx + ", " + wz;
			context.drawTextWithShadow(textRenderer, hint, (int) mouseX + 8, (int) mouseY - 8, 0xFFFFF0C0);
		}
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		int mx = x + MAP_X;
		int my = y + MAP_Y;
		if (button == 0 && mouseX >= mx && mouseX < mx + MAP_SIZE && mouseY >= my && mouseY < my + MAP_SIZE) {
			double texelX = (mouseX - mx) * (double) MapCanvas.SIZE / MAP_SIZE;
			double texelY = (mouseY - my) * (double) MapCanvas.SIZE / MAP_SIZE;
			int wx = canvas.worldXAt(texelX);
			int wz = canvas.worldZAt(texelY);
			BlockPos target = new BlockPos(wx, launcherPos.getY(), wz);
			ClientPlayNetworking.send(new ModPayloads.SetTargetPayload(launcherPos, target));
			return true;
		}
		return super.mouseClicked(mouseX, mouseY, button);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
		int mx = x + MAP_X;
		int my = y + MAP_Y;
		if (mouseX >= mx && mouseX < mx + MAP_SIZE && mouseY >= my && mouseY < my + MAP_SIZE) {
			// колесо вверх — приблизить, вниз — отдалить
			int next = MathHelper.clamp(zoomIndex + (verticalAmount > 0 ? -1 : 1), 0, ZOOM_LEVELS.length - 1);
			if (next != zoomIndex) {
				zoomIndex = next;
				canvas.rebuild(client.world, launcherPos, ZOOM_LEVELS[zoomIndex]);
				rebuildTimer = 60;
			}
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
	}
}
