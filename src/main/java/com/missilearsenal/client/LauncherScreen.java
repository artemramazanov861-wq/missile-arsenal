package com.missilearsenal.client;

import net.minecraft.client.font.TextRenderer;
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
 *
 * Размер окна 320x232 — помещается даже на 1080p при GUI-масштабе 4
 * и на 768p при масштабе 3, ничего не обрезается.
 */
public class LauncherScreen extends HandledScreen<LauncherScreenHandler> {
	private static final Identifier GUI_TEXTURE = Identifier.of(MissileArsenal.MOD_ID, "textures/gui/launcher.png");

	// геометрия экрана
	public static final int MAP_X = 164;
	public static final int MAP_Y = 4;
	public static final int MAP_SIZE = 144; // на экране
	private static final int PANEL_TEXT_X = 16;
	private static final int PANEL_TEXT_WIDTH = 123; // от x+16 до внутреннего края левой панели (x+139)
	private static final int ENERGY_BAR_WIDTH = 116;

	// блоков на тексель: от самого детального к самому общему (последний покрывает ±2304 — всю дальность термоядерной)
	private static final int[] ZOOM_LEVELS = { 1, 2, 4, 8, 16, 24 };
	private static final int DEFAULT_ZOOM = 0;

	private final MapCanvas canvas = MapCanvas.getInstance();
	private final BlockPos launcherPos;
	private int zoomIndex = DEFAULT_ZOOM;
	private int rebuildTimer;
	private ButtonWidget launchButton;

	public LauncherScreen(LauncherScreenHandler handler, PlayerInventory inventory, Text title) {
		super(handler, inventory, title);
		this.launcherPos = handler.launcherPos;
		this.backgroundWidth = 320;
		this.backgroundHeight = 232;
	}

	@Override
	public void init() {
		super.init();
		rebuildTimer = 0;

		launchButton = ButtonWidget.builder(Text.translatable("gui.missile_arsenal.launch"), button -> {
			ClientPlayNetworking.send(new ModPayloads.LaunchPayload(launcherPos));
		}).dimensions(x + 16, y + 52, 116, 20).build();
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
		// super.render сам рисует фон, слоты, кнопку и вызывает drawForeground с заголовком
		super.render(context, mouseX, mouseY, delta);
		drawMap(context);
		drawInfo(context);
		drawCountdown(context);
		drawMouse(context, mouseX, mouseY);
	}

	@Override
	protected void drawForeground(DrawContext context, int mouseX, int mouseY) {
		// только заголовок; стандартную надпись «Inventory» не показываем — она не нужна
		context.drawTextWithShadow(textRenderer, title, 10, 8, 0xFFE6F2FA);
	}

	@Override
	protected void drawBackground(DrawContext context, float delta, int mouseX, int mouseY) {
		context.drawTexture(GUI_TEXTURE, x, y, 0, 0, backgroundWidth, backgroundHeight, 320, 232);
	}

	private void drawMap(DrawContext context) {
		int mx = x + MAP_X;
		int my = y + MAP_Y;

		// сама карта (192 текселя -> 144 экранных пикселя)
		context.drawTexture(canvas.getTextureId(), mx, my, MAP_SIZE, MAP_SIZE,
				0.0f, 0.0f, MapCanvas.SIZE, MapCanvas.SIZE, MapCanvas.SIZE, MapCanvas.SIZE);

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

	private static String trim(TextRenderer tr, String text, int maxWidth) {
		if (tr.getWidth(text) <= maxWidth) {
			return text;
		}
		String t = text;
		while (!t.isEmpty() && tr.getWidth(t + "..") > maxWidth) {
			t = t.substring(0, t.length() - 1);
		}
		return t + "..";
	}

	private void drawInfo(DrawContext context) {
		int tx = x + PANEL_TEXT_X;
		int maxW = PANEL_TEXT_WIDTH;
		TextRenderer tr = this.textRenderer;

		// название заряженной ракеты рядом со слотом
		int ammoType = handler.getAmmoTypeOrdinal();
		if (ammoType >= 0 && ammoType < MissileType.values().length) {
			String name = Text.translatable(MissileType.values()[ammoType].translationKey()).getString();
			context.drawTextWithShadow(tr, trim(tr, name, maxW - 22), x + 38, y + 36, 0xFFE8D8B8);
		} else {
			context.drawTextWithShadow(tr, trim(tr, Text.translatable("gui.missile_arsenal.no_missile").getString(), maxW - 22),
					x + 38, y + 36, 0xFF8892A0);
		}

		// энергия сети: подпись, полоса и значение прямо на полосе
		long energy = handler.getNetworkEnergy();
		long capacity = handler.getNetworkCapacity();
		float energyRatio = capacity > 0 ? MathHelper.clamp((float) energy / capacity, 0f, 1f) : 0f;

		context.drawTextWithShadow(tr, Text.translatable("gui.missile_arsenal.energy_label"), tx, y + 79, 0xFFBFD8E8);
		context.fill(tx, y + 89, tx + ENERGY_BAR_WIDTH, y + 99, 0xFF10141B);
		context.fill(tx, y + 89, tx + (int) (ENERGY_BAR_WIDTH * energyRatio), y + 99, 0xFF2E9AD4);
		String value = energy + " / " + capacity;
		context.drawTextWithShadow(tr, value, tx + (ENERGY_BAR_WIDTH - tr.getWidth(value)) / 2, y + 90, 0xFFF2F8FF);

		// статус
		int status = handler.getStatus();
		int statusColor = status == LauncherBlockEntity.STATUS_READY ? 0xFF7CFF7C
				: status == LauncherBlockEntity.STATUS_COOLDOWN ? 0xFFFFC24A : 0xFFFF6A6A;
		context.drawTextWithShadow(tr, trim(tr, Text.translatable("gui.missile_arsenal.status." + status).getString(), maxW),
				tx, y + 105, statusColor);

		// дистанция до цели
		int distance = handler.hasTarget()
				? (int) Math.sqrt(Math.pow(handler.getTargetX() - launcherPos.getX(), 2)
						+ Math.pow(handler.getTargetZ() - launcherPos.getZ(), 2))
				: 0;
		context.drawTextWithShadow(tr, trim(tr, Text.translatable("gui.missile_arsenal.distance", distance).getString(), maxW),
				tx, y + 116, 0xFFBFD8E8);

		// цель
		if (handler.hasTarget()) {
			context.drawTextWithShadow(tr,
					trim(tr, Text.translatable("gui.missile_arsenal.target", handler.getTargetX(), handler.getTargetZ()).getString(), maxW),
					tx, y + 127, 0xFFFFB0B0);
		} else {
			context.drawTextWithShadow(tr, trim(tr, Text.translatable("gui.missile_arsenal.target_none").getString(), maxW),
					tx, y + 127, 0xFF8892A0);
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
					mx + MAP_SIZE / 2 - width / 2, y + MAP_Y + 8, blink);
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
