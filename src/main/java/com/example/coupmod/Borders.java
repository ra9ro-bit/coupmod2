package com.example.coupmod;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

/** Границы: игрок ставит столбы, замкнутый контур становится его землёй. */
public class Borders {
    public static boolean inside(List<Long> poly, int x, int z) {
        boolean in = false;
        for (int i = 0, j = poly.size() - 1; i < poly.size(); j = i++) {
            BlockPos a = BlockPos.of(poly.get(i)), b = BlockPos.of(poly.get(j));
            if ((a.getZ() > z) != (b.getZ() > z)
                    && x < (double) (b.getX() - a.getX()) * (z - a.getZ()) / (b.getZ() - a.getZ()) + a.getX())
                in = !in;
        }
        return in;
    }

    public static boolean owns(PlayerInfo info, int x, int z) {
        return info.areas.stream().anyMatch(a -> inside(a, x, z));
    }

    public static void add(ServerPlayer p, BlockPos pos) {
        if (p.serverLevel().dimension() != Level.OVERWORLD) return;
        VillageData data = VillageData.get(p.server);
        PlayerInfo info = data.player(p.getUUID());
        if (!info.draft.isEmpty()) {
            double first = War.flat(BlockPos.of(info.draft.get(0)), pos);
            if (info.draft.size() >= 3 && first <= 16) { close(p, data, info); return; }
            if (War.flat(BlockPos.of(info.draft.get(info.draft.size() - 1)), pos) > 256 * 256) {
                War.say(p, "Слишком далеко: между столбами не больше 256 блоков.");
                return;
            }
        }
        ServerLevel level = p.serverLevel();
        for (int h = 0; h < 3; h++)
            if (level.getBlockState(pos.above(h)).canBeReplaced())
                level.setBlockAndUpdate(pos.above(h), (h < 2 ? Blocks.OAK_FENCE : Blocks.RED_WOOL).defaultBlockState());
        info.draft.add(pos.asLong());
        data.setDirty();
        War.say(p, "Столб " + info.draft.size() + ". Чтобы замкнуть границу, нажми рядом с первым столбом.");
    }

    private static void close(ServerPlayer p, VillageData data, PlayerInfo info) {
        for (Village v : data.villages)
            if (!p.getUUID().equals(v.owner) && v.dimension.equals(War.dim(p))
                    && inside(info.draft, v.center.getX(), v.center.getZ())) {
                War.say(p, "Внутри чужая деревня №" + v.id + ". Сначала захвати её.");
                return;
            }
        info.areas.add(new java.util.ArrayList<>(info.draft));
        info.draft.clear();
        data.setDirty();
        War.say(p, "Граница замкнута! Эта земля теперь твоя.");
    }

    private static void removePost(ServerLevel level, BlockPos pos) {
        for (int h = 0; h < 3; h++) {
            var s = level.getBlockState(pos.above(h));
            if (s.is(Blocks.OAK_FENCE) || s.is(Blocks.RED_WOOL)) level.removeBlock(pos.above(h), false);
        }
    }

    /** Shift + ПКМ: убрать последний столб или участок, на котором стоишь. */
    public static void undo(ServerPlayer p) {
        VillageData data = VillageData.get(p.server);
        PlayerInfo info = data.player(p.getUUID());
        ServerLevel level = p.server.getLevel(Level.OVERWORLD);
        if (!info.draft.isEmpty()) {
            removePost(level, BlockPos.of(info.draft.remove(info.draft.size() - 1)));
            War.say(p, "Последний столб убран.");
        } else {
            for (var area : info.areas)
                if (inside(area, p.getBlockX(), p.getBlockZ())) {
                    area.forEach(l -> removePost(level, BlockPos.of(l)));
                    info.areas.remove(area);
                    War.say(p, "Участок удалён.");
                    break;
                }
        }
        data.setDirty();
    }

    /** Пока в руке столб, линии границ видны в мире. */
    public static void show(ServerPlayer p, PlayerInfo info) {
        if (p.serverLevel().dimension() != Level.OVERWORLD) return;
        if (p.getMainHandItem().getItem() != CoupMod.BORDER_POST.get()) {
            boolean now = owns(info, p.getBlockX(), p.getBlockZ());
            if (now) p.displayClientMessage(Component.literal(info.name.isEmpty() ? "Твоя земля" : info.name), true);
            return;
        }
        for (var area : info.areas) lines(p, area, true);
        lines(p, info.draft, false);
    }

    private static void lines(ServerPlayer p, List<Long> posts, boolean closed) {
        ServerLevel level = p.serverLevel();
        for (int i = 0; i < posts.size() - (closed ? 0 : 1); i++) {
            BlockPos a = BlockPos.of(posts.get(i)), b = BlockPos.of(posts.get((i + 1) % posts.size()));
            double length = Math.sqrt(War.flat(a, b));
            for (double d = 0; d < length; d += 2) {
                double x = a.getX() + (b.getX() - a.getX()) * d / length + 0.5;
                double z = a.getZ() + (b.getZ() - a.getZ()) * d / length + 0.5;
                if (p.distanceToSqr(x, p.getY(), z) > 48 * 48) continue;
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z));
                level.sendParticles(p, ParticleTypes.END_ROD, true, x, y + 0.5, z, 1, 0, 0, 0, 0);
            }
        }
    }
}
