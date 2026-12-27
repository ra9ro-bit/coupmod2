package com.example.coupmod;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.level.Level;

/** Вражеские страны: появляются в дальних деревнях и расширяются. */
public class Nations {
    public static final String[] NAMES = {"Северная Империя", "Пустынная Республика", "Чёрный Легион"};
    public static final int[][] FLAGS = {{14, 0, 14}, {4, 1, 12}, {15, 14, 15}}; // цвета шерсти

    public static PlayerInfo flag(int n) {
        PlayerInfo f = new PlayerInfo();
        f.colors = FLAGS[n];
        f.pattern = n == 1 ? 3 : 0;
        return f;
    }

    private static boolean found(MinecraftServer server, VillageData data, int nation, BlockPos from, int distance) {
        ServerLevel level = server.getLevel(Level.OVERWORLD);
        double angle = level.random.nextDouble() * Math.PI * 2;
        BlockPos aim = from.offset((int) (Math.cos(angle) * distance), 0, (int) (Math.sin(angle) * distance));
        BlockPos at = level.findNearestMapStructure(StructureTags.VILLAGE, aim, 32, false);
        String dim = Level.OVERWORLD.location().toString();
        if (at == null || data.near(dim, at) != null) return false;
        Village v = new Village();
        v.id = data.villages.stream().mapToInt(x -> x.id).max().orElse(0) + 1;
        v.center = new BlockPos(at.getX(), 70, at.getZ());
        v.settled = false;
        v.dimension = dim;
        v.population = 8;
        v.level = 2;
        v.nation = nation;
        data.villages.add(v);
        return true;
    }

    public static void start(MinecraftServer server, VillageData data) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.serverLevel().dimension() != Level.OVERWORLD) continue;
            for (int n = 0; n < NAMES.length; n++)
                for (int t = 0; t < 3 && !found(server, data, n, p.blockPosition(), 700); t++) { }
            data.nationsDone = true;
            data.setDirty();
            War.say(p, "В мире есть вражеские страны. Открой карту (M).");
            return;
        }
    }

    /** Раз в 5 минут каждая страна может захватить ещё одну деревню. */
    public static void grow(MinecraftServer server, VillageData data) {
        ServerLevel level = server.getLevel(Level.OVERWORLD);
        for (int n = 0; n < NAMES.length; n++) {
            int nation = n;
            var own = data.villages.stream().filter(v -> v.nation == nation).toList();
            if (own.isEmpty() || own.size() >= 6 || level.random.nextInt(2) != 0) continue;
            Village base = own.get(level.random.nextInt(own.size()));
            Village target = data.villages.stream()
                    .filter(v -> v.nation < 0 && v.owner == null && v.ally == null && v.attacker == null
                            && v.dimension.equals(base.dimension) && War.flat(v.center, base.center) < 1500 * 1500)
                    .findFirst().orElse(null);
            boolean grew = target != null;
            if (grew) target.nation = n;
            else grew = found(server, data, n, base.center, 450);
            if (grew)
                for (ServerPlayer p : server.getPlayerList().getPlayers())
                    War.say(p, NAMES[n] + " захватила ещё одну деревню.");
        }
    }
}
