package com.example.coupmod;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.UUID;
import net.minecraft.commands.Commands;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = CoupMod.MODID)
public class Events {
    private static int ticks;
    private static final java.util.Set<UUID> asked = new java.util.HashSet<>();

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("coupstart")
                .then(Commands.argument("choice", IntegerArgumentType.integer(0, 3))
                .then(Commands.argument("name", StringArgumentType.greedyString()).executes(c -> {
                    Settlements.start(c.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(c, "choice"),
                            StringArgumentType.getString(c, "name"));
                    return 1;
                }))));
        e.getDispatcher().register(Commands.literal("coupname")
                .then(Commands.argument("name", StringArgumentType.greedyString()).executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    VillageData data = VillageData.get(p.server);
                    String name = StringArgumentType.getString(c, "name");
                    data.player(p.getUUID()).name = name.substring(0, Math.min(24, name.length()));
                    data.setDirty();
                    HubMenu.open(p, 3, 0);
                    return 1;
                })));
        e.getDispatcher().register(Commands.literal("coup")
                .then(Commands.argument("tab", IntegerArgumentType.integer(0, 7))
                .then(Commands.argument("id", IntegerArgumentType.integer(0))
                .then(Commands.argument("act", StringArgumentType.word())
                .then(Commands.argument("arg", IntegerArgumentType.integer())
                .executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    int id = IntegerArgumentType.getInteger(c, "id");
                    War.action(p, id, StringArgumentType.getString(c, "act"), IntegerArgumentType.getInteger(c, "arg"));
                    HubMenu.open(p, IntegerArgumentType.getInteger(c, "tab"), id);
                    return 1;
                }))))));
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || ++ticks % 20 != 0) return;
        MinecraftServer server = e.getServer();
        VillageData data = VillageData.get(server);

        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            PlayerInfo info = data.player(p.getUUID());
            Borders.show(p, info);
            if (ticks % 100 == 0 && data.nationsDone && !info.chosen && p.containerMenu == p.inventoryMenu
                    && asked.add(p.getUUID())) HubMenu.open(p, 7, 0);
        }
        if (ticks % 200 == 0 && !data.nationsDone) Nations.start(server, data);
        if (ticks % 6000 == 0) Nations.grow(server, data);

        if (ticks % 100 == 0)
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                Village v = War.discover(p);
                if (v != null) replaceGolems(p.serverLevel(), v);
            }

        for (Village v : data.villages) {
            ServerLevel level = War.levelOf(server, v);
            if (level == null) continue;
            if (v.attacker != null) coup(server, level, v);
            if (!v.settled && level.hasChunkAt(v.center)) {
                v.center = new net.minecraft.core.BlockPos(v.center.getX(), level.getHeight(
                        net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                        v.center.getX(), v.center.getZ()), v.center.getZ());
                v.settled = true;
            }
            if (v.owner == null) java.util.Arrays.fill(v.guard, 0);
            if (v.pending > 0 && v.settled && v.owner != null && level.hasChunkAt(v.center)) Settlements.grow(level, v);
            if (ticks % 100 == 0) {
                if (v.settled) War.updateFlag(server, level, v);
                ServerPlayer p = v.owner == null ? null : server.getPlayerList().getPlayer(v.owner);
                if (p != null && p.serverLevel() == level && War.flat(v.center, p.blockPosition()) < 64 * 64)
                    War.garrison(level, v);
            }
            if (v.raidTime > 0) raid(server, level, v);
            if (ticks % 1200 == 0 && v.owner != null) produce(server, level, v);
            if (ticks % 6000 == 0) {
                if (v.owner != null && v.raidTime == 0 && level.random.nextInt(3) == 0) startRaid(server, data, v);
                if (v.ally != null) gift(server, v);
                if (v.owner != null && (v.buildings & 1) != 0
                        && War.totalArmy(data, v.owner) < v.armyCap() * data.owned(v.owner).size())
                    v.guard[0]++; // казарма обучает бойца
            }
        }
        data.setDirty();
    }

    private static void replaceGolems(ServerLevel level, Village v) {
        AABB box = new AABB(v.center).inflate(64);
        for (IronGolem g : level.getEntitiesOfClass(IronGolem.class, box)) {
            if (g.isPlayerCreated()) continue;
            long guards = level.getEntitiesOfClass(SoldierEntity.class, box).stream()
                    .filter(s -> s.side() == SoldierEntity.NEUTRAL).count();
            if (guards < 4) War.spawn(level, g.blockPosition(), SoldierEntity.NEUTRAL, null, v.id, 0, 0);
            g.discard();
        }
    }

    private static void coup(MinecraftServer server, ServerLevel level, Village v) {
        ServerPlayer p = server.getPlayerList().getPlayer(v.attacker);
        if (p == null || p.serverLevel() != level || War.flat(v.center, p.blockPosition()) > 128 * 128) {
            War.remove(level, v.defenders);
            v.attacker = null;
            War.say(p, "Переворот провалился: ты ушёл слишком далеко.");
        }
    }

    private static void startRaid(MinecraftServer server, VillageData data, Village target) {
        ServerPlayer p = server.getPlayerList().getPlayer(target.owner);
        if (p == null) return;
        Village from = null;
        for (Village x : data.villages) {
            if (x.owner != null || x.ally != null || x.attacker != null || !x.dimension.equals(target.dimension)
                    || War.flat(x.center, target.center) > (x.nation >= 0 ? 3000 * 3000 : 2000 * 2000)) continue;
            if (from == null || x.nation >= 0 && from.nation < 0) from = x; // страны нападают первыми
        }
        if (from == null) return;
        target.raidFrom = from.id;
        target.raidTime = 300;
        target.raidSpawned = false;
        String who = from.nation >= 0 ? Nations.NAMES[from.nation] : "Деревня №" + from.id;
        War.say(p, "ТРЕВОГА! " + who + " атакует деревню №" + target.id
                + " (" + target.center.toShortString() + "). Успей за 5 минут!");
    }

    private static void raid(MinecraftServer server, ServerLevel level, Village v) {
        ServerPlayer p = server.getPlayerList().getPlayer(v.owner);
        if (p == null) return; // пока тебя нет, время стоит
        if (!v.raidSpawned && p.serverLevel() == level && War.flat(v.center, p.blockPosition()) < 96 * 96) {
            Village from = VillageData.get(server).byId(v.raidFrom);
            boolean nation = from != null && from.nation >= 0;
            for (int i = 0; i < (nation ? 10 : 6); i++) {
                SoldierEntity s = War.spawn(level, v.center.offset(14, 0, 0), SoldierEntity.RAIDER, v.owner, v.id, 0,
                        nation && i < 4 ? i + 1 : 0);
                if (s != null) v.raiders.add(s.getUUID());
            }
            for (Village a : VillageData.get(server).villages)
                if (v.owner.equals(a.ally)) {
                    for (int i = 0; i < 2; i++) War.spawn(level, v.center, SoldierEntity.ALLY, v.owner, a.id, 0, 0);
                    War.say(p, "Союзная деревня №" + a.id + " прислала подмогу.");
                }
            v.raidSpawned = !v.raiders.isEmpty();
        }
        if (--v.raidTime <= 0) {
            int power = v.garrison() + ((v.buildings & 2) != 0 ? 4 : 0) + ((v.buildings & 4) != 0 ? 6 : 0);
            if (power >= 8) {
                for (int lost = 0, k = 0; k < 5; k++)
                    while (v.guard[k] > 0 && lost < 3) { v.guard[k]--; lost++; }
                War.say(p, "Оборона деревни №" + v.id + " отбила нападение.");
            } else {
                War.say(p, "Деревня №" + v.id + " потеряна!");
                Village from = VillageData.get(server).byId(v.raidFrom);
                v.nation = from == null ? -1 : from.nation;
                v.owner = null;
            }
            War.remove(level, v.raiders);
            War.dismissAllies(level, v);
            v.raidTime = 0;
        }
    }

    private static void gift(MinecraftServer server, Village v) {
        ServerPlayer p = server.getPlayerList().getPlayer(v.ally);
        if (p == null) return;
        p.getInventory().placeItemBackInInventory(new net.minecraft.world.item.ItemStack(War.RES[0], 8));
        p.getInventory().placeItemBackInInventory(new net.minecraft.world.item.ItemStack(War.RES[5], 3));
        War.say(p, "Подарок от союзной деревни №" + v.id);
    }

    private static void produce(MinecraftServer server, ServerLevel level, Village v) {
        ServerPlayer p = server.getPlayerList().getPlayer(v.owner);
        if (p == null) return;
        if (level.hasChunkAt(v.center)) {
            int n = War.countVillagers(level, v.center);
            if (n > 0) v.population = n;
        }
        int free = v.population;
        for (int i = 0; i < 3; i++) {
            v.jobs[i] = Math.min(v.jobs[i], free);
            free -= v.jobs[i];
        }
        int ideo = v.ideology;
        int mine = v.jobs[2] * v.level * (ideo == 7 ? 2 : 1);
        int[] made = {v.jobs[0] * 6 * v.level, v.jobs[1] * 2 * v.level, mine * 3, mine, mine, 0};
        if (ideo == 2) for (int i = 0; i < 5; i++) made[i] = made[i] * 3 / 2;
        int money = v.population * v.tax * v.level / 100;
        if (ideo == 2) money /= 4;
        if (ideo == 5) money *= 2;
        if (ideo == 6) money /= 2;
        PlayerInfo info = VillageData.get(server).player(v.owner);
        if (info.capital == v.id) money = money * 3 / 2;
        made[5] = money;
        for (int i = 0; i < 6; i++) v.stock[i] = Math.min(100000, v.stock[i] + made[i]);

        int food = Math.min(v.stock[0], v.population);
        v.stock[0] -= food;
        int change = Math.floorDiv((ideo == 1 ? 30 : 20) - v.tax, 5) + (food >= v.population ? 1 : -2);
        if (ideo == 3) change += 2;
        if (ideo == 6) change += 3;
        if (ideo == 4 || ideo == 5 || ideo == 7 || ideo == 8) change -= 1;
        if (Borders.owns(info, v.center.getX(), v.center.getZ())) change += 1;
        v.loyalty = Math.max(0, Math.min(100, v.loyalty + change));
        if (v.loyalty == 0) {
            War.say(p, "Восстание! Деревня №" + v.id + " свергла тебя.");
            v.owner = null;
            v.loyalty = 60;
        }
    }

    @SubscribeEvent
    public static void death(LivingDeathEvent e) {
        if (!(e.getEntity().level() instanceof ServerLevel level)) return;
        MinecraftServer server = level.getServer();
        VillageData data = VillageData.get(server);
        if (e.getEntity() instanceof SoldierEntity s && s.side() == SoldierEntity.MINE && s.boss != null) {
            PlayerInfo info = data.player(s.boss);
            Village home = data.byId(s.village);
            if (s.village == 0 && s.gen == info.gen && info.squad[s.kind] > 0) info.squad[s.kind]--;
            if (home != null && s.gen != -1 && home.guard[s.kind] > 0) home.guard[s.kind]--;
        }
        UUID id = e.getEntity().getUUID();
        for (Village v : data.villages) {
            if (v.defenders.remove(id) && v.defenders.isEmpty() && v.attacker != null) War.win(server, v);
            if (v.raiders.remove(id) && v.raiders.isEmpty() && v.raidTime > 0) {
                v.raidTime = 0;
                v.stock[5] += 10;
                War.dismissAllies(level, v);
                War.say(server.getPlayerList().getPlayer(v.owner), "Нападение отбито! +10 изумрудов на склад.");
            }
            if (id.equals(v.attacker)) {
                War.remove(War.levelOf(server, v), v.defenders);
                v.attacker = null;
                War.say((ServerPlayer) e.getEntity(), "Переворот провалился.");
            }
        }
        data.setDirty();
    }
}
