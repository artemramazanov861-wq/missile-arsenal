package com.missilearsenal.client;

import net.minecraft.block.BlockState;
import net.minecraft.block.MapColor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.chunk.WorldChunk;

import com.missilearsenal.MissileArsenal;

/**
 * Живая верхняя проекция мира вокруг установки (как карта Far Cry).
 * Рендерится на клиенте из загруженных чанков: реальные цвета блоков,
 * рельефная подсветка склонов, тёмная сетка для незагруженных областей.
 */
public final class MapCanvas {
	public static final int SIZE = 192; // текселей по стороне
	private static final Identifier TEXTURE_ID = Identifier.of(MissileArsenal.MOD_ID, "textures/gui/map_canvas_dynamic");

	// цвета в формате ABGR (так их ждёт NativeImage.setColor)
	private static final int UNKNOWN_A = 0xFF221812;
	private static final int UNKNOWN_B = 0xFF1B140F;
	// лёгкая «зернистость» карты (4x4), чтобы ровная трава не выглядела заливкой
	private static final float[] GRAIN = {
			0.965f, 1.030f, 0.990f, 1.015f,
			0.985f, 1.010f, 0.950f, 1.020f,
			0.995f, 1.005f, 0.975f, 1.035f,
			1.000f, 0.980f, 1.020f, 0.960f };

	private static MapCanvas instance;

	private final NativeImage image;
	private final NativeImageBackedTexture texture;

	public int centerX;
	public int centerZ;
	public int blocksPerTexel = 2;

	// scratch-буферы для двухпроходного рендера
	private final int[] heights = new int[SIZE * SIZE];
	private final int[] colors = new int[SIZE * SIZE];

	private MapCanvas() {
		this.image = new NativeImage(SIZE, SIZE, false);
		for (int y = 0; y < SIZE; y++) {
			for (int x = 0; x < SIZE; x++) {
				image.setColor(x, y, unknownAt(x, y));
			}
		}
		this.texture = new NativeImageBackedTexture(image);
		MinecraftClient.getInstance().getTextureManager().registerTexture(TEXTURE_ID, texture);
		texture.upload();
	}

	public static MapCanvas getInstance() {
		if (instance == null) {
			instance = new MapCanvas();
		}
		return instance;
	}

	public Identifier getTextureId() {
		return TEXTURE_ID;
	}

	private static int unknownAt(int tx, int ty) {
		return (((tx >> 2) + (ty >> 2)) & 1) == 0 ? UNKNOWN_A : UNKNOWN_B;
	}

	/** ARGB (0xAARRGGBB) -> ABGR (0xAABBGGRR). */
	private static int argbToAbgr(int c) {
		return (c & 0xFF00FF00) | ((c & 0xFF) << 16) | ((c >> 16) & 0xFF);
	}

	/**
	 * Перестроить карту вокруг позиции установки.
	 */
	public void rebuild(ClientWorld world, BlockPos launcherPos, int blocksPerTexel) {
		this.blocksPerTexel = blocksPerTexel;
		this.centerX = launcherPos.getX();
		this.centerZ = launcherPos.getZ();

		int half = SIZE / 2;
		int bottomY = world.getBottomY();

		// проход 1: высоты и базовые цвета из карты высот загруженных чанков
		for (int ty = 0; ty < SIZE; ty++) {
			int worldZ = centerZ + (ty - half) * blocksPerTexel;
			int chunkZ = worldZ >> 4;
			int localZ = worldZ & 15;
			for (int tx = 0; tx < SIZE; tx++) {
				int idx = ty * SIZE + tx;
				heights[idx] = Integer.MIN_VALUE;
				colors[idx] = 0;

				int worldX = centerX + (tx - half) * blocksPerTexel;
				int chunkX = worldX >> 4;
				if (!world.isChunkLoaded(chunkX, chunkZ)) {
					continue;
				}
				WorldChunk chunk = world.getChunk(chunkX, chunkZ);
				// WORLD_SURFACE — единственная (вместе с MOTION_BLOCKING) карта высот,
				// которую сервер реально присылает клиенту; NO_LEAVES на клиенте пустая.
				int h = chunk.getHeightmap(Heightmap.Type.WORLD_SURFACE).get(worldX & 15, localZ);
				if (h <= bottomY) {
					continue;
				}
				BlockState state = chunk.getBlockState(new BlockPos(worldX & 15, h - 1, localZ));
				if (state.isAir()) {
					continue;
				}
				MapColor mapColor = state.getMapColor(world, new BlockPos(worldX, h - 1, worldZ));
				if (mapColor == MapColor.CLEAR) {
					continue;
				}
				heights[idx] = h;
				colors[idx] = mapColor.getRenderColor(MapColor.Brightness.NORMAL);
			}
		}

		// проход 2: рельефная подсветка (свет с северо-запада) и запись пикселей
		for (int ty = 0; ty < SIZE; ty++) {
			for (int tx = 0; tx < SIZE; tx++) {
				int idx = ty * SIZE + tx;
				int argb = colors[idx];
				if (argb == 0) {
					image.setColor(tx, ty, unknownAt(tx, ty));
					continue;
				}
				int h = heights[idx];
				int hw = tx > 0 ? heights[idx - 1] : Integer.MIN_VALUE;
				int hn = ty > 0 ? heights[idx - SIZE] : Integer.MIN_VALUE;
				int color;
				if (hw == Integer.MIN_VALUE || hn == Integer.MIN_VALUE) {
					color = argb;
				} else {
					int dh = (h - hw) + (h - hn);
					MapColor.Brightness brightness;
					if (dh >= 2) {
						brightness = MapColor.Brightness.HIGH;
					} else if (dh <= -2) {
						brightness = MapColor.Brightness.LOW;
					} else {
						brightness = MapColor.Brightness.NORMAL;
					}
					// берём цвет с учётом яркости (MapColor.getRenderColor уже умеет Brightness)
					color = argb;
					if (brightness == MapColor.Brightness.HIGH) {
						color = brighten(argb, 1.14f);
					} else if (brightness == MapColor.Brightness.LOW) {
						color = brighten(argb, 0.82f);
					}
				}
				color = brighten(color, GRAIN[((ty & 3) << 2) | (tx & 3)]);
				image.setColor(tx, ty, argbToAbgr(color));
			}
		}
		texture.upload();
	}

	private static int brighten(int argb, float factor) {
		int r = Math.min(255, (int) (((argb >> 16) & 0xFF) * factor));
		int g = Math.min(255, (int) (((argb >> 8) & 0xFF) * factor));
		int b = Math.min(255, (int) ((argb & 0xFF) * factor));
		return 0xFF000000 | (r << 16) | (g << 8) | b;
	}

	/** Экранный тексель -> мировые координаты X/Z. */
	public int worldXAt(double texelX) {
		return centerX + (int) Math.round(texelX - SIZE / 2.0) * blocksPerTexel;
	}

	public int worldZAt(double texelY) {
		return centerZ + (int) Math.round(texelY - SIZE / 2.0) * blocksPerTexel;
	}

	/** Мировая координата -> тексель. */
	public int texelX(int worldX) {
		return (worldX - centerX) / blocksPerTexel + SIZE / 2;
	}

	public int texelY(int worldZ) {
		return (worldZ - centerZ) / blocksPerTexel + SIZE / 2;
	}
}
