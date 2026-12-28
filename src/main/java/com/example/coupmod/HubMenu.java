package com.example.coupmod;

import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

/** Окно без слотов: сервер присылает снимок данных, кнопки шлют команды /coup. */
public class HubMenu extends AbstractContainerMenu {
    public final CompoundTag data;

    public HubMenu(int windowId, CompoundTag data) {
        super(CoupMod.HUB.get(), windowId);
        this.data = data == null ? new CompoundTag() : data;
    }

    public static void open(ServerPlayer p, int tab, int id) {
        CompoundTag tag = snapshot(p, tab, id);
        p.containerMenu = p.inventoryMenu; // чтобы курсор не прыгал при обновлении окна
        p.openMenu(new SimpleMenuProvider((w, inv, pl) -> new HubMenu(w, tag), Component.literal("Штаб")),
                buf -> buf.writeNbt(tag));
    }

    private static CompoundTag snapshot(ServerPlayer p, int tab, int id) {
        VillageData data = VillageData.get(p.server);
        PlayerInfo info = data.player(p.getUUID());
        List<Village> mine = data.owned(p.getUUID());
        Village sel = data.byId(id);
        if (sel == null) sel = mine.isEmpty() ? (data.villages.isEmpty() ? null : data.villages.get(0)) : mine.get(0);

        CompoundTag t = new CompoundTag();
        t.putInt("tab", tab);
        t.putIntArray("squad", info.squad);
        t.putBoolean("follow", info.follow);
        t.putString("name", info.name);
        t.putBoolean("chosen", info.chosen);
        ListTag areas = new ListTag();
        for (var area : info.areas) areas.add(posts(area));
        t.put("areas", areas);
        t.put("draft", posts(info.draft));
        t.putInt("pattern", info.pattern);
        t.putIntArray("colors", info.colors);
        ListTag list = new ListTag();
        for (Village v : data.villages) {
            if (!v.dimension.equals(War.dim(p))) continue;
            CompoundTag x = new CompoundTag();
            x.putInt("id", v.id);
            x.putInt("x", v.center.getX());
            x.putInt("z", v.center.getZ());
            x.putInt("rel", p.getUUID().equals(v.owner) ? (v.raidTime > 0 ? 3 : 1)
                    : p.getUUID().equals(v.ally) ? 2 : v.nation >= 0 ? 4 : 0);
            x.putInt("nation", v.nation);
            x.putInt("level", v.level);
            x.putBoolean("capital", info.capital == v.id && p.getUUID().equals(v.owner));
            list.add(x);
        }
        t.put("list", list);
        if (sel != null) {
            t.putInt("id", sel.id);
            t.putBoolean("own", p.getUUID().equals(sel.owner));
            t.putBoolean("ally", p.getUUID().equals(sel.ally));
            t.putIntArray("num", new int[]{sel.level, sel.tax, sel.loyalty, sel.population, sel.ideology,
                    sel.armyCap() * Math.max(1, mine.size())});
            t.putIntArray("guard", sel.guard);
            t.putInt("buildings", sel.buildings);
            t.putString("title", Settlements.title(sel.level, info.capital == sel.id && p.getUUID().equals(sel.owner)));
            t.putInt("total", War.totalArmy(data, p.getUUID()));
            t.putIntArray("jobs", sel.jobs);
            t.putIntArray("stock", sel.stock);
        }
        return t;
    }

    private static CompoundTag posts(List<Long> list) {
        CompoundTag t = new CompoundTag();
        t.putIntArray("x", list.stream().mapToInt(l -> net.minecraft.core.BlockPos.of(l).getX()).toArray());
        t.putIntArray("z", list.stream().mapToInt(l -> net.minecraft.core.BlockPos.of(l).getZ()).toArray());
        return t;
    }

    @Override public ItemStack quickMoveStack(Player p, int index) { return ItemStack.EMPTY; }
    @Override public boolean stillValid(Player p) { return true; }
}
