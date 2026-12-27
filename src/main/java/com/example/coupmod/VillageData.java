package com.example.coupmod;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;

public class VillageData extends SavedData {
    public final List<Village> villages = new ArrayList<>();
    public boolean nationsDone;
    private final Map<UUID, PlayerInfo> players = new HashMap<>();

    public static VillageData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(VillageData::new, VillageData::load, DataFixTypes.LEVEL), "coupmod_v2");
    }

    public PlayerInfo player(UUID id) { return players.computeIfAbsent(id, k -> new PlayerInfo()); }

    private static VillageData load(CompoundTag tag) {
        VillageData d = new VillageData();
        for (Tag t : tag.getList("villages", Tag.TAG_COMPOUND)) d.villages.add(Village.load((CompoundTag) t));
        d.nationsDone = tag.getBoolean("nations");
        CompoundTag p = tag.getCompound("players");
        for (String k : p.getAllKeys()) d.players.put(UUID.fromString(k), PlayerInfo.load(p.getCompound(k)));
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (Village v : villages) list.add(v.save());
        tag.put("villages", list);
        tag.putBoolean("nations", nationsDone);
        CompoundTag p = new CompoundTag();
        players.forEach((id, info) -> p.put(id.toString(), info.save()));
        tag.put("players", p);
        return tag;
    }

    public Village near(String dim, BlockPos pos) {
        for (Village v : villages)
            if (v.dimension.equals(dim) && War.flat(v.center, pos) < 96 * 96) return v;
        return null;
    }

    public Village byId(int id) {
        for (Village v : villages) if (v.id == id) return v;
        return null;
    }

    public List<Village> owned(UUID id) { return villages.stream().filter(v -> id.equals(v.owner)).toList(); }
}
