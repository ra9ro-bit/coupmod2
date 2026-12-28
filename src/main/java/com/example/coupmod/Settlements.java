package com.example.coupmod;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/** Сёла, города и столицы: новые дома с жителями и выбор страны в начале. */
public class Settlements {
    public static String title(int level, boolean capital) {
        return capital ? "Столица" : level >= 4 ? "Город" : level == 3 ? "Городок" : "Село";
    }

    private static int ground(ServerLevel level, int x, int z) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
    }

    private static boolean soil(BlockState s) {
        return s.is(BlockTags.DIRT) || s.is(BlockTags.SAND) || s.is(BlockTags.BASE_STONE_OVERWORLD)
                || s.is(Blocks.SANDSTONE) || s.is(Blocks.GRAVEL) || s.is(Blocks.SNOW_BLOCK);
    }

    private static void set(ServerLevel level, BlockPos at, Block block) {
        level.setBlockAndUpdate(at, block.defaultBlockState());
    }

    /** Ищет ровный пустой участок и строит дом. Чужие постройки не трогает. */
    private static boolean house(ServerLevel level, Village v) {
        for (; v.plot < 96; v.plot++) {
            double angle = v.plot * 0.55;
            int radius = 20 + v.plot / 2;
            int cx = v.center.getX() + (int) (Math.cos(angle) * radius);
            int cz = v.center.getZ() + (int) (Math.sin(angle) * radius);
            if (!level.hasChunkAt(new BlockPos(cx - 3, 64, cz - 3)) || !level.hasChunkAt(new BlockPos(cx + 3, 64, cz + 3)))
                continue;
            int y = ground(level, cx, cz);
            boolean free = true;
            for (int x = -3; x <= 3 && free; x++)
                for (int z = -3; z <= 3 && free; z++) {
                    int h = ground(level, cx + x, cz + z);
                    free = Math.abs(h - y) <= 1 && soil(level.getBlockState(new BlockPos(cx + x, h - 1, cz + z)));
                }
            if (!free) continue;
            for (int x = -2; x <= 2; x++)
                for (int z = -2; z <= 2; z++) {
                    BlockPos floor = new BlockPos(cx + x, y - 1, cz + z);
                    set(level, floor, Blocks.COBBLESTONE);
                    boolean edge = Math.abs(x) == 2 || Math.abs(z) == 2;
                    boolean post = Math.abs(x) == 2 && Math.abs(z) == 2;
                    for (int h = 1; h <= 3; h++) {
                        boolean door = z == 2 && x == 0 && h < 3;
                        boolean window = !post && h == 2 && (x == 0 || z == 0);
                        set(level, floor.above(h), !edge || door ? Blocks.AIR : post ? Blocks.OAK_LOG
                                : window ? Blocks.GLASS : Blocks.OAK_PLANKS);
                    }
                    set(level, floor.above(4), v.level >= 4 ? Blocks.BRICKS : Blocks.SPRUCE_PLANKS);
                }
            set(level, new BlockPos(cx, y + 2, cz), Blocks.GLOWSTONE);
            road(level, cx, cz + 3, v.center);
            if (EntityType.VILLAGER.spawn(level, new BlockPos(cx, y, cz), MobSpawnType.EVENT) != null) v.population++;
            v.plot++;
            return true;
        }
        return false;
    }

    private static void road(ServerLevel level, int x, int z, BlockPos to) {
        for (int i = 0; i < 60 && (Math.abs(x - to.getX()) > 2 || Math.abs(z - to.getZ()) > 2); i++) {
            if (level.hasChunkAt(new BlockPos(x, 64, z))) {
                BlockPos at = new BlockPos(x, ground(level, x, z) - 1, z);
                if (level.getBlockState(at).is(BlockTags.DIRT)) set(level, at, Blocks.DIRT_PATH);
            }
            if (Math.abs(x - to.getX()) > Math.abs(z - to.getZ())) x += Integer.signum(to.getX() - x);
            else z += Integer.signum(to.getZ() - z);
        }
    }

    public static void grow(ServerLevel level, Village v) {
        if (v.pending > 0) {
            if (house(level, v)) v.pending--;
            else if (v.plot >= 96) v.pending = 0;
        }
    }

    /** 0..2 - играть за готовую страну, 3 - основать новую. */
    public static void start(ServerPlayer p, int choice, String name) {
        VillageData data = VillageData.get(p.server);
        PlayerInfo info = data.player(p.getUUID());
        if (info.chosen || choice < 0 || choice > 3) return;
        ServerLevel level = p.server.getLevel(Level.OVERWORLD);
        if (choice < 3) {
            var lands = data.villages.stream().filter(v -> v.nation == choice).toList();
            if (lands.isEmpty()) { War.say(p, "У этой страны не осталось земель."); return; }
            info.name = Nations.NAMES[choice];
            info.colors = Nations.FLAGS[choice].clone();
            info.pattern = choice == 1 ? 3 : 0;
            for (Village v : lands) {
                v.owner = p.getUUID();
                v.nation = -1;
                v.loyalty = 70;
                v.stock = new int[]{64, 64, 64, 16, 32, 20};
                v.jobs = new int[]{3, 2, 2};
            }
            Village capital = lands.get(0);
            info.capital = capital.id;
            capital.level = 3;
            capital.pending = 5;
            info.squad[0] += 10;
            level.getChunk(capital.center.getX() >> 4, capital.center.getZ() >> 4);
            capital.center = new BlockPos(capital.center.getX(),
                    ground(level, capital.center.getX(), capital.center.getZ()), capital.center.getZ());
            capital.settled = true;
            p.teleportTo(level, capital.center.getX() + 0.5, capital.center.getY() + 1, capital.center.getZ() + 0.5,
                    p.getYRot(), p.getXRot());
            War.muster(p);
        } else {
            if (!name.isBlank()) info.name = name.substring(0, Math.min(24, name.length()));
            info.squad[0] += 5;
            War.muster(p);
            War.say(p, "Новая страна основана. Поставь столбы границы и захвати первую деревню.");
        }
        info.chosen = true;
        var inv = p.getInventory();
        inv.placeItemBackInInventory(new net.minecraft.world.item.ItemStack(CoupMod.BORDER_POST.get()));
        if (choice < 3) inv.placeItemBackInInventory(new net.minecraft.world.item.ItemStack(CoupMod.RIFLE.get()));
        for (var item : new String[]{"coup_banner", "ruler_book"})
            inv.placeItemBackInInventory(new net.minecraft.world.item.ItemStack(
                    net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(
                            new net.minecraft.resources.ResourceLocation(CoupMod.MODID, item))));
        data.setDirty();
    }
}
