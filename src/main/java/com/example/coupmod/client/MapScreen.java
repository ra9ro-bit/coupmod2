package com.example.coupmod.client;

import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;

/** Карта мира: тяни мышью, колесо меняет масштаб. */
public class MapScreen extends Screen {
    private static final int[] COLORS = {0xF9FFFE, 0xF9801D, 0xC74EBD, 0x3AB3DA, 0xFED83D, 0x80C71F, 0xF38BAA,
            0x474F52, 0x9D9D97, 0x169C9C, 0x8932B8, 0x3C44AA, 0x835432, 0x5E7C16, 0xB02E26, 0x1D1D21};
    private final CompoundTag data;
    private double camX, camZ, zoom = 1;
    private boolean started;
    private EditBox name;

    public MapScreen(CompoundTag data) {
        super(Component.literal("Карта мира"));
        this.data = data;
    }

    @Override
    protected void init() {
        if (!started) {
            camX = minecraft.player.getX();
            camZ = minecraft.player.getZ();
            started = true;
        }
        name = new EditBox(font, 6, 6, 130, 18, Component.literal("Страна"));
        name.setMaxLength(24);
        name.setValue(country());
        addRenderableWidget(name);
        addRenderableWidget(Button.builder(Component.literal("Назвать страну"), b -> {
            if (!name.getValue().isBlank()) {
                minecraft.player.connection.sendCommand("coupname " + name.getValue().trim());
                onClose();
            }
        }).bounds(140, 5, 100, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Меню"), b -> {
            onClose();
            minecraft.player.connection.sendCommand("coup 0 0 open 0");
        }).bounds(width - 66, 5, 60, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Ко мне"), b -> {
            camX = minecraft.player.getX();
            camZ = minecraft.player.getZ();
        }).bounds(width - 130, 5, 60, 20).build());
    }

    private String country() {
        String s = data.getString("name");
        return s.isEmpty() ? "Моя страна" : s;
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    public void removed() {
        MapData.save();
        super.removed();
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        camX -= dx / zoom;
        camZ -= dy / zoom;
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        zoom = Math.max(0.08, Math.min(6, zoom * (scrollY > 0 ? 1.25 : 0.8)));
        return true;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        g.fill(0, 0, width, height, 0xFF10141A);
        MapData.upload();
        g.pose().pushPose();
        g.pose().translate(width / 2f, height / 2f, 0);
        g.pose().scale((float) zoom, (float) zoom, 1);
        g.pose().translate((float) -camX, (float) -camZ, 0);
        for (MapData.Region r : MapData.REGIONS.values())
            g.blit(r.id, r.rx * 256, r.rz * 256, 0f, 0f, 256, 256, 256, 256);
        territory(g);
        g.pose().popPose();
        labels(g);
    }

    private int sx(double x) { return (int) (width / 2.0 + (x - camX) * zoom); }
    private int sy(double z) { return (int) (height / 2.0 + (z - camZ) * zoom); }

    private static long cross(int[] o, int[] a, int[] b) {
        return (long) (a[0] - o[0]) * (b[1] - o[1]) - (long) (a[1] - o[1]) * (b[0] - o[0]);
    }

    /** Выпуклая оболочка вокруг всех твоих деревень: всё между ними - твоё. */
    private List<int[]> border(int nation) {
        List<int[]> pts = new ArrayList<>();
        ListTag list = data.getList("list", 10);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag v = list.getCompound(i);
            int rel = v.getInt("rel");
            boolean ours = rel == 1 || rel == 3;
            if (nation < 0 ? !ours : rel != 4 || v.getInt("nation") != nation) continue;
            for (int dx = -64; dx <= 64; dx += 128)
                for (int dz = -64; dz <= 64; dz += 128)
                    pts.add(new int[]{v.getInt("x") + dx, v.getInt("z") + dz});
        }
        if (pts.size() < 3) return List.of();
        pts.sort((a, b) -> a[0] != b[0] ? Integer.compare(a[0], b[0]) : Integer.compare(a[1], b[1]));
        List<int[]> hull = new ArrayList<>();
        for (int pass = 0; pass < 2; pass++) {
            int start = hull.size();
            for (int[] p : pts) {
                while (hull.size() >= start + 2 && cross(hull.get(hull.size() - 2), hull.get(hull.size() - 1), p) <= 0)
                    hull.remove(hull.size() - 1);
                hull.add(p);
            }
            hull.remove(hull.size() - 1);
            Collections.reverse(pts);
        }
        return hull;
    }

    private static final int[] ENEMY = {0xDD2222, 0xE0A020, 0x8833AA};

    private void territory(GuiGraphics g) {
        int[] colors = data.getIntArray("colors");
        int rgb = colors.length == 3 ? COLORS[colors[2]] : 0x33CC33;
        ListTag areas = data.getList("areas", 10);
        for (int i = 0; i < areas.size(); i++) area(g, areas.getCompound(i), rgb, true);
        area(g, data.getCompound("draft"), rgb, false);
        for (int n = 0; n < ENEMY.length; n++) fill(g, border(n), ENEMY[n]);
    }

    private void line(GuiGraphics g, double x1, double z1, double x2, double z2, int rgb) {
        int size = Math.max(2, (int) Math.ceil(2 / zoom));
        double length = Math.hypot(x2 - x1, z2 - z1);
        for (double d = 0; d <= length; d += size) {
            int x = (int) (x1 + (x2 - x1) * d / Math.max(1, length)), z = (int) (z1 + (z2 - z1) * d / Math.max(1, length));
            g.fill(x, z, x + size, z + size, 0xFF000000 | rgb);
        }
    }

    /** Участок любой формы, в том числе вогнутый. */
    private void area(GuiGraphics g, CompoundTag a, int rgb, boolean closed) {
        int[] xs = a.getIntArray("x"), zs = a.getIntArray("z");
        int n = xs.length;
        if (n == 0) return;
        if (closed && n >= 3) {
            int minZ = Arrays.stream(zs).min().getAsInt(), maxZ = Arrays.stream(zs).max().getAsInt();
            int step = Math.max(2, (maxZ - minZ) / 600);
            for (int z = minZ; z < maxZ; z += step) {
                double mid = z + step / 2.0;
                List<Double> cuts = new ArrayList<>();
                for (int i = 0, j = n - 1; i < n; j = i++)
                    if ((zs[i] > mid) != (zs[j] > mid))
                        cuts.add(xs[i] + (mid - zs[i]) * (xs[j] - xs[i]) / (zs[j] - zs[i]));
                Collections.sort(cuts);
                for (int i = 0; i + 1 < cuts.size(); i += 2)
                    g.fill(cuts.get(i).intValue(), z, cuts.get(i + 1).intValue(), Math.min(maxZ, z + step), 0x55000000 | rgb);
            }
        }
        for (int i = 0; i < n; i++) {
            if (closed || i + 1 < n) line(g, xs[i], zs[i], xs[(i + 1) % n], zs[(i + 1) % n], rgb);
            g.fill(xs[i] - 3, zs[i] - 3, xs[i] + 3, zs[i] + 3, 0xFFFFFFFF);
        }
    }

    private void fill(GuiGraphics g, List<int[]> hull, int rgb) {
        if (hull.isEmpty()) return;
        int minZ = hull.stream().mapToInt(p -> p[1]).min().getAsInt();
        int maxZ = hull.stream().mapToInt(p -> p[1]).max().getAsInt();
        int step = Math.max(2, (maxZ - minZ) / 600), line = Math.max(2, (int) (2 / zoom));
        for (int z = minZ; z < maxZ; z += step) {
            double left = Double.MAX_VALUE, right = -Double.MAX_VALUE, mid = z + step / 2.0;
            for (int i = 0; i < hull.size(); i++) {
                int[] a = hull.get(i), b = hull.get((i + 1) % hull.size());
                if (a[1] == b[1] || mid < Math.min(a[1], b[1]) || mid > Math.max(a[1], b[1])) continue;
                double x = a[0] + (mid - a[1]) * (b[0] - a[0]) / (b[1] - a[1]);
                left = Math.min(left, x);
                right = Math.max(right, x);
            }
            if (left > right) continue;
            int bottom = Math.min(maxZ, z + step);
            boolean edge = z - minZ < line || maxZ - z <= line;
            g.fill((int) left, z, (int) right, bottom, (edge ? 0xFF000000 : 0x55000000) | rgb);
            g.fill((int) left, z, (int) left + line, bottom, 0xFF000000 | rgb);
            g.fill((int) right - line, z, (int) right, bottom, 0xFF000000 | rgb);
        }
    }

    private void labels(GuiGraphics g) {
        ListTag list = data.getList("list", 10);
        int[] color = {0xBBBBBB, 0x44FF44, 0x55AAFF, 0xFF4444};
        double sumX = 0, sumZ = 0;
        int mine = 0;
        for (int i = 0; i < list.size(); i++) {
            CompoundTag v = list.getCompound(i);
            int rel = v.getInt("rel"), nation = Math.max(0, Math.min(2, v.getInt("nation"))), x = sx(v.getInt("x")), y = sy(v.getInt("z"));
            if (rel == 1 || rel == 3) { sumX += v.getInt("x"); sumZ += v.getInt("z"); mine++; }
            g.fill(x - 4, y - 4, x + 4, y + 4, 0xFF000000);
            g.fill(x - 3, y - 3, x + 3, y + 3, 0xFF000000 | (rel == 4 ? ENEMY[nation] : color[rel]));
            g.drawCenteredString(font, com.example.coupmod.Settlements.title(v.getInt("level"), v.getBoolean("capital")) + " " + v.getInt("id"), x, y + 6, rel == 4 ? ENEMY[nation] : color[rel]);
        }
        for (int n = 0; n < ENEMY.length; n++) {
            double ax = 0, az = 0;
            int count = 0;
            for (int i = 0; i < list.size(); i++) {
                CompoundTag v = list.getCompound(i);
                if (v.getInt("rel") == 4 && v.getInt("nation") == n) { ax += v.getInt("x"); az += v.getInt("z"); count++; }
            }
            if (count > 0)
                g.drawCenteredString(font, com.example.coupmod.Nations.NAMES[n], sx(ax / count), sy(az / count) - 16, ENEMY[n]);
        }
        if (mine > 0) {
            g.pose().pushPose();
            g.pose().translate(sx(sumX / mine), sy(sumZ / mine) - 22, 0);
            g.pose().scale(1.8f, 1.8f, 1);
            g.drawCenteredString(font, country(), 0, 0, 0xFFD700);
            g.pose().popPose();
        }
        int px = sx(minecraft.player.getX()), py = sy(minecraft.player.getZ());
        g.fill(px - 3, py - 3, px + 3, py + 3, 0xFFFFFF00);
        g.drawCenteredString(font, "Ты", px, py - 14, 0xFFFF00);
        g.drawString(font, "X " + (int) (camX + 0) + "  Z " + (int) (camZ + 0) + "   тяни мышью, колесо - масштаб",
                6, height - 12, 0xFFFFFF);
    }
}
