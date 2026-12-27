package com.example.coupmod;

import net.minecraft.nbt.CompoundTag;

/** Армия и флаг игрока. */
public class PlayerInfo {
    public int gen, pattern;
    public int[] squad = new int[5]; // стрелки, снайперы, пулемётчики, медики, гранатомётчики

    public int army() { return java.util.Arrays.stream(squad).sum(); }
    public boolean follow = true;
    public String name = "";
    public int[] colors = {0, 11, 14}; // белый, синий, красный

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putIntArray("squad", squad);
        t.putInt("gen", gen);
        t.putInt("pattern", pattern);
        t.putBoolean("follow", follow);
        t.putString("name", name);
        t.putIntArray("colors", colors);
        return t;
    }

    public static PlayerInfo load(CompoundTag t) {
        PlayerInfo p = new PlayerInfo();
        if (t.contains("squad")) p.squad = t.getIntArray("squad");
        else p.squad[0] = t.getInt("army");
        p.gen = t.getInt("gen");
        p.pattern = t.getInt("pattern");
        p.follow = t.getBoolean("follow");
        p.name = t.getString("name");
        p.colors = t.getIntArray("colors");
        return p;
    }
}
