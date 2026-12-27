package com.example.coupmod.client;

import java.io.*;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;

/** Разведанная местность: картинки 256x256 блоков, сохраняются на диск. */
public class MapData {
    public static class Region {
        public DynamicTexture texture;
        public ResourceLocation id;
        public int rx, rz;
        boolean changed, unsaved;
    }

    public static final Map<Long, Region> REGIONS = new HashMap<>();
    private static String world = "";
    private static int cursor;

    private static File folder() {
        Minecraft mc = Minecraft.getInstance();
        return new File(mc.gameDirectory, "coupmap/" + world);
    }

    private static String worldKey(Minecraft mc) {
        String name = mc.getSingleplayerServer() != null
                ? mc.getSingleplayerServer().getWorldData().getLevelName()
                : mc.getCurrentServer() != null ? mc.getCurrentServer().ip : "server";
        return (name + "_" + mc.level.dimension().location()).replaceAll("[^\\p{L}\\p{N}_-]", "_");
    }

    private static Region region(int rx, int rz) {
        long key = ((long) rx << 32) ^ (rz & 0xffffffffL);
        Region r = REGIONS.get(key);
        if (r != null) return r;
        r = new Region();
        r.rx = rx;
        r.rz = rz;
        r.texture = new DynamicTexture(256, 256, true);
        File file = new File(folder(), rx + "_" + rz + ".bin");
        if (file.isFile()) {
            try (DataInputStream in = new DataInputStream(new BufferedInputStream(new FileInputStream(file)))) {
                for (int y = 0; y < 256; y++)
                    for (int x = 0; x < 256; x++) r.texture.getPixels().setPixelRGBA(x, y, in.readInt());
            } catch (IOException ignored) { }
        }
        r.changed = true;
        r.id = Minecraft.getInstance().getTextureManager().register("coupmap", r.texture);
        REGIONS.put(key, r);
        return r;
    }

    public static void upload() {
        for (Region r : REGIONS.values())
            if (r.changed) { r.texture.upload(); r.changed = false; }
    }

    public static void save() {
        if (world.isEmpty()) return;
        folder().mkdirs();
        for (Region r : REGIONS.values()) {
            if (!r.unsaved) continue;
            File file = new File(folder(), r.rx + "_" + r.rz + ".bin");
            try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(file)))) {
                for (int y = 0; y < 256; y++)
                    for (int x = 0; x < 256; x++) out.writeInt(r.texture.getPixels().getPixelRGBA(x, y));
                r.unsaved = false;
            } catch (IOException ignored) { }
        }
    }

    /** Каждый тик рисует пару чанков вокруг игрока. */
    public static void scan() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) return;
        String key = worldKey(mc);
        if (!key.equals(world)) {
            save();
            REGIONS.values().forEach(r -> mc.getTextureManager().release(r.id));
            REGIONS.clear();
            world = key;
        }
        int radius = 8, side = radius * 2 + 1;
        for (int n = 0; n < 3; n++) {
            cursor = (cursor + 1) % (side * side);
            int cx = mc.player.chunkPosition().x + cursor % side - radius;
            int cz = mc.player.chunkPosition().z + cursor / side - radius;
            if (level.getChunkSource().hasChunk(cx, cz)) draw(level, level.getChunk(cx, cz), cx, cz);
        }
    }

    private static void draw(ClientLevel level, LevelChunk chunk, int cx, int cz) {
        Region r = region(cx >> 4, cz >> 4);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = 0; x < 16; x++) {
            int before = Integer.MIN_VALUE;
            for (int z = 0; z < 16; z++) {
                int y = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                MapColor color = MapColor.NONE;
                while (y > level.getMinBuildHeight()) {
                    pos.set((cx << 4) + x, y, (cz << 4) + z);
                    color = chunk.getBlockState(pos).getMapColor(level, pos);
                    if (color != MapColor.NONE) break;
                    y--;
                }
                double light = before == Integer.MIN_VALUE || y == before ? 1.0 : y > before ? 1.18 : 0.8;
                before = y;
                int red = Math.min(255, (int) ((color.col >> 16 & 255) * light));
                int green = Math.min(255, (int) ((color.col >> 8 & 255) * light));
                int blue = Math.min(255, (int) ((color.col & 255) * light));
                r.texture.getPixels().setPixelRGBA(((cx & 15) << 4) + x, ((cz & 15) << 4) + z,
                        0xFF000000 | blue << 16 | green << 8 | red);
            }
        }
        r.changed = true;
        r.unsaved = true;
    }
}
