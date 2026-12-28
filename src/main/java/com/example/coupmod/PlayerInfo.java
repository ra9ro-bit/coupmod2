package com.example.coupmod;

import net.minecraft.nbt.CompoundTag;

/** Армия и флаг игрока. */
public class PlayerInfo {
    public int gen, pattern, capital;
    public boolean chosen;
    public java.util.List<java.util.List<Long>> areas = new java.util.ArrayList<>();
    public java.util.List<Long> draft = new java.util.ArrayList<>();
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
        t.putInt("capital", capital);
        t.putBoolean("chosen", chosen);
        t.putLongArray("draft", draft);
        t.putInt("areas", areas.size());
        for (int i = 0; i < areas.size(); i++) t.putLongArray("area" + i, areas.get(i));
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
        p.capital = t.getInt("capital");
        p.chosen = t.getBoolean("chosen");
        for (long l : t.getLongArray("draft")) p.draft.add(l);
        for (int i = 0; i < t.getInt("areas"); i++) {
            java.util.List<Long> area = new java.util.ArrayList<>();
            for (long l : t.getLongArray("area" + i)) area.add(l);
            p.areas.add(area);
        }
        return p;
    }
}
