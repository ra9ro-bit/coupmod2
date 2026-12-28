package com.example.coupmod;

import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

public class War {
    public static final Item[] RES = {Items.BREAD, Items.OAK_LOG, Items.COBBLESTONE, Items.COAL, Items.IRON_INGOT, Items.EMERALD};
    // цены магазина: железо, изумруды
    public static final int[][] SHOP = {{6, 1}, {10, 2}, {16, 4}, {14, 3}, {20, 6}, {32, 10}, {4, 0}, {2, 2},
            {8, 1}, {16, 2}, {12, 2}, {8, 1}};
    private static final Block[] WOOL = {Blocks.WHITE_WOOL, Blocks.ORANGE_WOOL, Blocks.MAGENTA_WOOL,
            Blocks.LIGHT_BLUE_WOOL, Blocks.YELLOW_WOOL, Blocks.LIME_WOOL, Blocks.PINK_WOOL, Blocks.GRAY_WOOL,
            Blocks.LIGHT_GRAY_WOOL, Blocks.CYAN_WOOL, Blocks.PURPLE_WOOL, Blocks.BLUE_WOOL, Blocks.BROWN_WOOL,
            Blocks.GREEN_WOOL, Blocks.RED_WOOL, Blocks.BLACK_WOOL};

    public static void say(ServerPlayer p, String text) {
        if (p != null) p.sendSystemMessage(Component.literal(text));
    }

    public static double flat(BlockPos a, BlockPos b) {
        double x = a.getX() - b.getX(), z = a.getZ() - b.getZ();
        return x * x + z * z;
    }

    public static ServerLevel levelOf(MinecraftServer s, Village v) {
        return s.getLevel(ResourceKey.create(Registries.DIMENSION, new ResourceLocation(v.dimension)));
    }

    public static String dim(ServerPlayer p) { return p.serverLevel().dimension().location().toString(); }

    public static int countVillagers(ServerLevel level, BlockPos pos) {
        return level.getEntitiesOfClass(Villager.class, new AABB(pos).inflate(48)).size();
    }

    /** Находит деревню рядом или регистрирует новую. */
    public static Village discover(ServerPlayer p) {
        VillageData data = VillageData.get(p.server);
        Village v = data.near(dim(p), p.blockPosition());
        if (v != null) return v;
        int people = countVillagers(p.serverLevel(), p.blockPosition());
        if (people < 2) return null;
        v = new Village();
        v.id = data.villages.stream().mapToInt(x -> x.id).max().orElse(0) + 1;
        v.center = p.blockPosition().immutable();
        v.dimension = dim(p);
        v.population = people;
        data.villages.add(v);
        data.setDirty();
        say(p, "Открыта деревня №" + v.id + " (отмечена на карте).");
        return v;
    }

    public static SoldierEntity spawn(ServerLevel level, BlockPos near, int side, UUID boss, int village, int gen, int kind) {
        int x = near.getX() + level.random.nextInt(11) - 5;
        int z = near.getZ() + level.random.nextInt(11) - 5;
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        SoldierEntity s = CoupMod.SOLDIER.get().spawn(level, new BlockPos(x, y, z), MobSpawnType.EVENT);
        if (s != null) s.setup(side, boss, village, gen, kind);
        return s;
    }

    /** Переносит всю купленную армию к игроку. */
    public static void muster(ServerPlayer p) {
        PlayerInfo info = VillageData.get(p.server).player(p.getUUID());
        info.gen++;
        for (ServerLevel l : p.server.getAllLevels())
        {
            java.util.List<Entity> old = new java.util.ArrayList<>();
            for (Entity e : l.getAllEntities())
                if (e instanceof SoldierEntity s && s.side() == SoldierEntity.MINE && s.village == 0 && p.getUUID().equals(s.boss))
                    old.add(e);
            old.forEach(Entity::discard);
        }
        int left = 60;
        for (int k = 4; k >= 0; k--)
            for (int i = 0; i < info.squad[k] && left > 0; i++, left--)
                spawn(p.serverLevel(), p.blockPosition(), SoldierEntity.MINE, p.getUUID(), 0, info.gen, k);
    }

    public static void banner(ServerPlayer p) {
        Village v = discover(p);
        VillageData data = VillageData.get(p.server);
        if (v == null) { say(p, "Здесь нет деревни: нужно хотя бы 2 жителя рядом."); return; }
        if (p.getUUID().equals(v.owner)) { HubMenu.open(p, 0, v.id); return; }
        if (p.getUUID().equals(v.ally)) { say(p, "Это союзник. Сначала разорви союз в меню."); return; }
        if (v.attacker != null) { say(p, "Переворот уже идёт!"); return; }
        ServerLevel level = p.serverLevel();
        for (SoldierEntity s : level.getEntitiesOfClass(SoldierEntity.class, new AABB(v.center).inflate(96)))
            if (s.side() == SoldierEntity.NEUTRAL) s.discard();
        for (int i = 0; i < 3 + v.level * 2 + (v.nation >= 0 ? 5 : 0); i++) {
            SoldierEntity s = spawn(level, v.center, SoldierEntity.GUARD, p.getUUID(), v.id, 0,
                    v.nation >= 0 && i < 4 ? i + 1 : 0);
            if (s != null) v.defenders.add(s.getUUID());
        }
        if (v.defenders.isEmpty()) return;
        v.attacker = p.getUUID();
        muster(p);
        data.setDirty();
        say(p, "Военный переворот! Разбей гвардию: " + v.defenders.size() + " бойцов.");
    }

    public static void remove(ServerLevel level, Set<UUID> ids) {
        for (UUID id : ids) {
            Entity e = level.getEntity(id);
            if (e != null) e.discard();
        }
        ids.clear();
    }

    public static void dismissAllies(ServerLevel level, Village v) {
        for (SoldierEntity s : level.getEntitiesOfClass(SoldierEntity.class, new AABB(v.center).inflate(96)))
            if (s.side() == SoldierEntity.ALLY) s.discard();
    }

    public static int totalArmy(VillageData data, UUID id) {
        return data.player(id).army() + data.owned(id).stream().mapToInt(Village::garrison).sum();
    }

    /** Флаг над деревней всегда соответствует хозяину. */
    public static void updateFlag(MinecraftServer server, ServerLevel level, Village v) {
        int want = v.owner != null ? -1 : v.nation >= 0 ? v.nation : -2;
        if (want == v.flagFor || level == null || !level.hasChunkAt(v.center)) return;
        if (v.flag != null) removeFlag(level, v);
        if (want == -1) buildFlag(level, v, VillageData.get(server).player(v.owner));
        else if (want >= 0) buildFlag(level, v, Nations.flag(want));
        v.flagFor = want;
    }

    public static BlockPos towerTop(ServerLevel level, Village v) {
        BlockPos at = v.center.offset(16, 0, -16);
        return new BlockPos(at.getX(), level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ()), at.getZ());
    }

    /** Держит у деревни часовых по классам и двух снайперов на вышке. */
    public static void garrison(ServerLevel level, Village v) {
        java.util.List<SoldierEntity> here = level.getEntitiesOfClass(SoldierEntity.class,
                new AABB(v.center).inflate(128),
                s -> s.isAlive() && s.side() == SoldierEntity.MINE && s.village == v.id);
        int left = 30;
        for (int k = 4; k >= 0; k--) {
            int kind = k;
            var have = here.stream().filter(s -> s.gen != -1 && s.kind == kind).toList();
            int want = Math.min(left, v.guard[k]);
            left -= want;
            for (int i = have.size(); i < want; i++) {
                SoldierEntity s = spawn(level, v.center, SoldierEntity.MINE, v.owner, v.id, 0, k);
                if (s != null) s.restrictTo(v.center, 32);
            }
            for (int i = want; i < have.size(); i++) have.get(i).discard();
        }
        if ((v.buildings & 2) != 0)
            for (long i = here.stream().filter(s -> s.gen == -1).count(); i < 2; i++) {
                SoldierEntity s = spawn(level, v.center.offset(16, 0, -16), SoldierEntity.MINE, v.owner, v.id, -1, 1);
                if (s != null) {
                    BlockPos top = towerTop(level, v);
                    s.teleportTo(top.getX() + 0.5, top.getY(), top.getZ() + 0.5);
                }
            }
    }

    /** Убирает большой флаг и флагшток. */
    public static void removeFlag(ServerLevel level, Village v) {
        for (int x = 0; x < 12; x++)
            for (int y = 0; y < 8; y++) {
                BlockPos at = v.flag.offset(x, y, 0);
                if (level.getBlockState(at).is(net.minecraft.tags.BlockTags.WOOL)) level.removeBlock(at, false);
            }
        for (int y = -12; y < 12; y++) {
            BlockPos at = v.flag.offset(-1, y, 0);
            if (level.getBlockState(at).is(Blocks.STRIPPED_OAK_LOG)) level.removeBlock(at, false);
        }
        v.flag = null;
    }

    public static void win(MinecraftServer server, Village v) {
        v.owner = v.attacker;
        v.attacker = null;
        v.ally = null;
        v.nation = -1;
        v.loyalty = 50;
        ServerLevel level = levelOf(server, v);
        updateFlag(server, level, v);
        say(server.getPlayerList().getPlayer(v.owner), "Победа! Деревня №" + v.id + " твоя, над ней поднят твой флаг.");
    }

    private static int flagColor(PlayerInfo f, int x, int y) { // x 0..11, y 0..7 снизу
        return switch (f.pattern) {
            case 1 -> f.colors[x / 4];                                   // вертикальные полосы
            case 2 -> (x == 3 || x == 4 || y == 3 || y == 4) ? f.colors[1] : f.colors[0]; // крест
            case 3 -> Math.pow(x - 5.5, 2) + Math.pow(y - 3.5, 2) <= 7 ? f.colors[1] : f.colors[0]; // круг
            default -> f.colors[2 - Math.min(2, y * 3 / 8)];             // горизонтальные полосы
        };
    }

    public static void buildFlag(ServerLevel level, Village v, PlayerInfo info) {
        if (level == null || !level.hasChunkAt(v.center)) return;
        if (v.flag == null) {
            int x = v.center.getX() + 4, z = v.center.getZ() + 4;
            int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            v.flag = new BlockPos(x, ground + 8, z);
            for (int y = ground; y < ground + 16; y++) put(level, new BlockPos(x - 1, y, z), Blocks.STRIPPED_OAK_LOG);
        }
        for (int x = 0; x < 12; x++)
            for (int y = 0; y < 8; y++)
                put(level, v.flag.offset(x, y, 0), WOOL[flagColor(info, x, y)]);
    }

    private static void put(ServerLevel level, BlockPos pos, Block block) {
        var old = level.getBlockState(pos);
        boolean wool = old.is(net.minecraft.tags.BlockTags.WOOL);
        if (wool || old.canBeReplaced() || old.is(net.minecraft.tags.BlockTags.LEAVES))
            level.setBlockAndUpdate(pos, block.defaultBlockState());
    }

    /** Все действия из меню. */
    public static void action(ServerPlayer p, int id, String act, int arg) {
        VillageData data = VillageData.get(p.server);
        PlayerInfo info = data.player(p.getUUID());
        Village v = data.byId(id);
        switch (act) {
            case "color" -> { if (arg >= 0 && arg < 3) info.colors[arg] = (info.colors[arg] + 1) % 16; }
            case "pattern" -> info.pattern = (info.pattern + 1) % 4;
            case "flags" -> {
                for (Village x : data.owned(p.getUUID())) buildFlag(levelOf(p.server, x), x, info);
                say(p, "Флаги обновлены в загруженных деревнях.");
            }
            case "follow" -> info.follow = !info.follow;
            case "muster" -> muster(p);
            case "ally" -> {
                if (v == null || v.owner != null || v.attacker != null || v.nation >= 0) break;
                if (p.getUUID().equals(v.ally)) { v.ally = null; say(p, "Союз разорван."); }
                else if (v.ally == null && p.getInventory().countItem(Items.EMERALD) >= 20) {
                    p.getInventory().clearOrCountMatchingItems(s -> s.is(Items.EMERALD), 20, p.inventoryMenu.getCraftSlots());
                    v.ally = p.getUUID();
                    say(p, "Заключён союз с деревней №" + v.id);
                } else say(p, "Нужно 20 изумрудов в инвентаре.");
            }
            default -> { if (v != null && p.getUUID().equals(v.owner)) manage(p, v, info, act, arg); }
        }
        data.setDirty();
    }

    private static void manage(ServerPlayer p, Village v, PlayerInfo info, String act, int arg) {
        boolean res = arg >= 0 && arg < 6;
        switch (act) {
            case "jobadd" -> { if (arg >= 0 && arg < 3 && v.idle() > 0) v.jobs[arg]++; }
            case "jobsub" -> { if (arg >= 0 && arg < 3 && v.jobs[arg] > 0) v.jobs[arg]--; }
            case "tax" -> v.tax = Math.max(0, Math.min(50, v.tax + (arg > 0 ? 5 : -5)));
            case "take" -> {
                if (!res) break;
                int n = Math.min(64, v.stock[arg]);
                if (n > 0) {
                    v.stock[arg] -= n;
                    p.getInventory().placeItemBackInInventory(new ItemStack(RES[arg], n));
                }
            }
            case "put" -> {
                if (!res) break;
                int n = p.getInventory().clearOrCountMatchingItems(s -> s.is(RES[arg]),
                        Math.min(64, p.getInventory().countItem(RES[arg])), p.inventoryMenu.getCraftSlots());
                v.stock[arg] += n;
            }
            case "ideology" -> {
                if (v.ideology != 0) v.loyalty = Math.max(1, v.loyalty - 15);
                v.ideology = v.ideology % 8 + 1;
            }
            case "upgrade" -> {
                int em = 20 * v.level, mat = 32 * v.level;
                if (v.level >= 5) say(p, "Максимальный уровень.");
                else if (v.stock[5] < em || v.stock[1] < mat || v.stock[2] < mat)
                    say(p, "Нужно: изумруды " + em + ", брёвна " + mat + ", камень " + mat);
                else { v.stock[5] -= em; v.stock[1] -= mat; v.stock[2] -= mat; v.level++; v.pending += v.level >= 4 ? 5 : 3; say(p, "Теперь это " + Settlements.title(v.level, false) + "! Строятся новые дома."); }
            }
            case "hire" -> { // arg = класс * 100 + число
                int k = arg / 100, count = Math.min(10, arg % 100);
                if (k < 0 || k > 4) break;
                int[] cost = {8, 3, 12, 6, 16, 5, 6, 6, 20, 8};
                int iron = cost[k * 2], em = cost[k * 2 + 1];
                if (v.ideology == 4) { iron = iron * 2 / 3; em = em * 2 / 3; }
                VillageData data = VillageData.get(p.server);
                int cap = v.armyCap() * data.owned(p.getUUID()).size();
                for (int i = 0; i < count; i++) {
                    if (totalArmy(data, p.getUUID()) >= cap) { say(p, "Армия полная."); break; }
                    if (v.stock[4] < iron || v.stock[5] < em) { say(p, "На каждого нужно: железо " + iron + ", изумруды " + em); break; }
                    v.stock[4] -= iron;
                    v.stock[5] -= em;
                    info.squad[k]++;
                    spawn(p.serverLevel(), p.blockPosition(), SoldierEntity.MINE, p.getUUID(), 0, info.gen, k);
                }
            }
            case "gin", "gout" -> {
                int k = arg / 100, count = arg % 100;
                if (k < 0 || k > 4) break;
                int n = act.equals("gin") ? Math.min(count, info.squad[k]) : -Math.min(count, v.guard[k]);
                if (n == 0) break;
                info.squad[k] -= n;
                v.guard[k] += n;
                muster(p);
            }
            case "capital" -> {
                if (v.level < 3) say(p, "Столицей может стать поселение 3 уровня и выше.");
                else { info.capital = v.id; say(p, "Новая столица: №" + v.id); }
            }
            case "build" -> Builder.build(p, v, arg);
            case "buy" -> {
                if (arg < 0 || arg >= SHOP.length) break;
                Item[] goods = {CoupMod.PISTOL.get(), CoupMod.RIFLE.get(), CoupMod.MACHINE_GUN.get(),
                        CoupMod.SHOTGUN.get(), CoupMod.SNIPER.get(), CoupMod.ROCKET.get(), CoupMod.KNIFE.get(),
                        CoupMod.MEDKIT.get(), CoupMod.HELMET.get(), CoupMod.VEST.get(), CoupMod.PANTS.get(),
                        CoupMod.BOOTS.get()};
                if (v.stock[4] < SHOP[arg][0] || v.stock[5] < SHOP[arg][1])
                    say(p, "Нужно на складе: железо " + SHOP[arg][0] + ", изумруды " + SHOP[arg][1]);
                else {
                    v.stock[4] -= SHOP[arg][0];
                    v.stock[5] -= SHOP[arg][1];
                    p.getInventory().placeItemBackInInventory(new ItemStack(goods[arg]));
                }
            }
            default -> { }
        }
    }
}
