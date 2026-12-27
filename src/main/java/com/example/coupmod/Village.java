package com.example.coupmod;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;

public class Village {
    public int id, level = 1, tax = 10, loyalty = 60, population, ideology, raidFrom, raidTime;
    public BlockPos center = BlockPos.ZERO;
    public BlockPos flag; // левый низ большого флага
    public String dimension = "minecraft:overworld";
    public UUID owner, attacker, ally;
    public boolean raidSpawned;
    public int garrison;
    public int[] jobs = new int[3];
    public int[] stock = new int[6]; // хлеб, брёвна, камень, уголь, железо, изумруды
    public Set<UUID> defenders = new HashSet<>();
    public Set<UUID> raiders = new HashSet<>();

    public int armyCap() {
        int cap = 40 + level * 20;
        if (ideology == 3) return cap / 2;
        if (ideology == 4) return cap * 3 / 2;
        if (ideology == 8) return cap * 2;
        return cap;
    }

    public int idle() { return Math.max(0, population - jobs[0] - jobs[1] - jobs[2]); }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putIntArray("num", new int[]{id, level, tax, loyalty, population, ideology, raidFrom, raidTime});
        t.putLong("center", center.asLong());
        if (flag != null) t.putLong("flag", flag.asLong());
        t.putString("dim", dimension);
        if (owner != null) t.putUUID("owner", owner);
        if (attacker != null) t.putUUID("attacker", attacker);
        if (ally != null) t.putUUID("ally", ally);
        t.putBoolean("raidSpawned", raidSpawned);
        t.putInt("garrison", garrison);
        t.putIntArray("jobs", jobs);
        t.putIntArray("stock", stock);
        t.put("defenders", ids(defenders));
        t.put("raiders", ids(raiders));
        return t;
    }

    public static Village load(CompoundTag t) {
        Village v = new Village();
        int[] n = t.getIntArray("num");
        v.id = n[0]; v.level = n[1]; v.tax = n[2]; v.loyalty = n[3];
        v.population = n[4]; v.ideology = n[5]; v.raidFrom = n[6]; v.raidTime = n[7];
        v.center = BlockPos.of(t.getLong("center"));
        if (t.contains("flag")) v.flag = BlockPos.of(t.getLong("flag"));
        v.dimension = t.getString("dim");
        if (t.hasUUID("owner")) v.owner = t.getUUID("owner");
        if (t.hasUUID("attacker")) v.attacker = t.getUUID("attacker");
        if (t.hasUUID("ally")) v.ally = t.getUUID("ally");
        v.raidSpawned = t.getBoolean("raidSpawned");
        v.garrison = t.getInt("garrison");
        v.jobs = t.getIntArray("jobs");
        v.stock = t.getIntArray("stock");
        for (Tag x : t.getList("defenders", Tag.TAG_INT_ARRAY)) v.defenders.add(NbtUtils.loadUUID(x));
        for (Tag x : t.getList("raiders", Tag.TAG_INT_ARRAY)) v.raiders.add(NbtUtils.loadUUID(x));
        return v;
    }

    private static ListTag ids(Set<UUID> set) {
        ListTag list = new ListTag();
        for (UUID u : set) list.add(NbtUtils.createUUID(u));
        return list;
    }
}
