package com.example.coupmod;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

public class Builder {
    // брёвна, камень, железо
    private static final int[][] COST = {{96, 64, 16}, {48, 96, 16}, {64, 384, 16}};

    public static void build(ServerPlayer p, Village v, int what) {
        if (what < 0 || what > 2) return;
        ServerLevel level = War.levelOf(p.server, v);
        int[] c = COST[what];
        if ((v.buildings & 1 << what) != 0) War.say(p, "Уже построено.");
        else if (p.serverLevel() != level || War.flat(v.center, p.blockPosition()) > 64 * 64)
            War.say(p, "Строить можно только находясь в деревне.");
        else if (v.stock[1] < c[0] || v.stock[2] < c[1] || v.stock[4] < c[2])
            War.say(p, "Нужно: брёвна " + c[0] + ", камень " + c[1] + ", железо " + c[2]);
        else {
            v.stock[1] -= c[0];
            v.stock[2] -= c[1];
            v.stock[4] -= c[2];
            v.buildings |= 1 << what;
            if (what == 0) barracks(level, v.center.offset(-20, 0, -20));
            else if (what == 1) tower(level, War.towerTop(level, v));
            else walls(level, v.center);
            War.say(p, "Построено!");
        }
    }

    private static int ground(ServerLevel level, int x, int z) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
    }

    /** Ставит блок, не ломая чужие постройки. */
    private static void put(ServerLevel level, BlockPos at, BlockState state) {
        BlockState old = level.getBlockState(at);
        if (old.canBeReplaced() || old.is(BlockTags.LEAVES) || old.is(BlockTags.DIRT) || old.is(BlockTags.SAND))
            level.setBlockAndUpdate(at, state);
    }

    private static void put(ServerLevel level, BlockPos at, Block block) { put(level, at, block.defaultBlockState()); }

    private static void barracks(ServerLevel level, BlockPos corner) {
        int y = ground(level, corner.getX() + 4, corner.getZ() + 3);
        for (int x = 0; x < 9; x++)
            for (int z = 0; z < 7; z++) {
                BlockPos base = new BlockPos(corner.getX() + x, y - 1, corner.getZ() + z);
                put(level, base, Blocks.STONE_BRICKS);
                boolean edge = x == 0 || x == 8 || z == 0 || z == 6;
                boolean post = (x == 0 || x == 8) && (z == 0 || z == 6);
                for (int h = 1; h <= 3; h++) {
                    boolean door = z == 6 && x == 4 && h < 3;
                    if (edge && !door) put(level, base.above(h), post ? Blocks.SPRUCE_LOG
                            : h == 2 && (x + z) % 3 == 0 ? Blocks.GLASS : Blocks.SPRUCE_PLANKS);
                }
                put(level, base.above(4), Blocks.DARK_OAK_PLANKS);
                if (x == 1 && z % 2 == 1) put(level, base.above(), Blocks.HAY_BLOCK);
                if (x == 4 && z == 3) put(level, base.above(3), Blocks.GLOWSTONE);
            }
    }

    private static void tower(ServerLevel level, BlockPos base) {
        for (int h = 0; h < 10; h++) {
            put(level, base.above(h), Blocks.COBBLESTONE);
            put(level, base.above(h).south(), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH));
        }
        for (int x = -2; x <= 2; x++)
            for (int z = -2; z <= 2; z++) {
                if (x != 0 || z != 1) put(level, base.offset(x, 10, z), Blocks.SPRUCE_PLANKS);
                if (Math.abs(x) == 2 || Math.abs(z) == 2) put(level, base.offset(x, 11, z), Blocks.SPRUCE_FENCE);
            }
    }

    private static void walls(ServerLevel level, BlockPos center) {
        int r = 40;
        for (int i = -r; i <= r; i++) {
            if (Math.abs(i) <= 2) continue; // ворота
            column(level, center.getX() + i, center.getZ() - r, i);
            column(level, center.getX() + i, center.getZ() + r, i);
            column(level, center.getX() - r, center.getZ() + i, i);
            column(level, center.getX() + r, center.getZ() + i, i);
        }
    }

    private static void column(ServerLevel level, int x, int z, int i) {
        if (!level.hasChunkAt(new BlockPos(x, 64, z))) return;
        int y = ground(level, x, z);
        BlockState soil = level.getBlockState(new BlockPos(x, y - 1, z));
        if (!(soil.is(BlockTags.DIRT) || soil.is(BlockTags.SAND) || soil.is(BlockTags.BASE_STONE_OVERWORLD)
                || soil.is(Blocks.DIRT_PATH) || soil.is(Blocks.GRAVEL) || soil.is(Blocks.SANDSTONE)
                || soil.is(Blocks.SNOW_BLOCK))) return;
        for (int h = 0; h < 4; h++) put(level, new BlockPos(x, y + h, z), Blocks.STONE_BRICKS);
        if ((i & 1) == 0) put(level, new BlockPos(x, y + 4, z), Blocks.STONE_BRICK_WALL);
    }
}
