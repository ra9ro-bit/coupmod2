package com.example.coupmod.client;

import com.example.coupmod.HubMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public class HubScreen extends AbstractContainerScreen<HubMenu> {
    private static final String[] TABS = {"Деревня", "Войска", "Союзы", "Карта", "Флаг"};
    private static final String[] RES = {"Хлеб", "Брёвна", "Камень", "Уголь", "Железо", "Изумруды"};
    private static final String[] JOBS = {"Фермеры", "Лесорубы", "Шахтёры"};
    private static final String[] IDEO = {"нет", "Монархия", "Коммунизм", "Демократия", "Диктатура",
            "Капитализм", "Теократия", "Технократия", "Империя"};
    private static final String[] GOODS = {"Пистолет", "Винтовка", "Пулемёт", "Дробовик", "Снайперка",
            "Ракетница", "Нож", "Аптечка", "Каска", "Бронежилет", "Штаны", "Берцы"};
    private static final String[] PATTERNS = {"Полосы", "Вертикальные", "Крест", "Круг"};
    private static final int[] COLORS = {0xF9FFFE, 0xF9801D, 0xC74EBD, 0x3AB3DA, 0xFED83D, 0x80C71F, 0xF38BAA,
            0x474F52, 0x9D9D97, 0x169C9C, 0x8932B8, 0x3C44AA, 0x835432, 0x5E7C16, 0xB02E26, 0x1D1D21};

    private int tab;

    public HubScreen(HubMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 320;
        imageHeight = 230;
        tab = menu.data.getInt("tab");
    }

    private CompoundTag d() { return menu.data; }
    private int num(int i) { int[] a = d().getIntArray("num"); return i < a.length ? a[i] : 0; }

    private void button(String text, int x, int y, int w, Runnable run) {
        addRenderableWidget(Button.builder(Component.literal(text), b -> run.run())
                .bounds(leftPos + x, topPos + y, w, 16).build());
    }

    private void send(String act, int arg, int id) {
        minecraft.player.connection.sendCommand("coup " + tab + " " + id + " " + act + " " + arg);
    }

    private void act(String text, int x, int y, int w, String act, int arg) {
        button(text, x, y, w, () -> send(act, arg, d().getInt("id")));
    }

    private ListTag list() { return d().getList("list", 10); }

    private void cycle(int step) {
        ListTag l = list();
        if (l.isEmpty()) return;
        int at = 0;
        for (int i = 0; i < l.size(); i++) if (l.getCompound(i).getInt("id") == d().getInt("id")) at = i;
        send("open", 0, l.getCompound(Math.floorMod(at + step, l.size())).getInt("id"));
    }

    @Override
    protected void init() {
        super.init();
        for (int i = 0; i < TABS.length; i++) {
            int t = i;
            button(TABS[i], 4 + i * 63, 4, 61, () -> { tab = t; rebuildWidgets(); });
        }
        if (tab <= 1) {
            button("<", 4, 24, 18, () -> cycle(-1));
            button(">", 298, 24, 18, () -> cycle(1));
        }
        boolean own = d().getBoolean("own");
        if (tab == 0 && own) {
            for (int i = 0; i < 3; i++) {
                act("+", 96, 60 + i * 18, 16, "jobadd", i);
                act("-", 114, 60 + i * 18, 16, "jobsub", i);
            }
            act("+", 96, 114, 16, "tax", 1);
            act("-", 114, 114, 16, "tax", -1);
            for (int i = 0; i < 6; i++) {
                act("Взять", 228, 60 + i * 18, 40, "take", i);
                act("Вложить", 270, 60 + i * 18, 46, "put", i);
            }
            act("Улучшить деревню", 4, 176, 120, "upgrade", 0);
            act("Сменить идеологию", 128, 176, 120, "ideology", 0);
        }
        if (tab == 1) {
            if (own) {
                act("Нанять", 4, 58, 74, "hire", 0);
                for (int i = 0; i < GOODS.length; i++)
                    act(GOODS[i], 4 + (i % 3) * 105, 118 + (i / 3) * 20, 102, "buy", i);
            }
            act("Идти/стоять", 82, 58, 100, "follow", 0);
            act("Собрать ко мне", 186, 58, 110, "muster", 0);
        }
        if (tab == 2) {
            int row = 0;
            for (int i = 0; i < list().size() && row < 9; i++) {
                CompoundTag v = list().getCompound(i);
                int rel = v.getInt("rel");
                if (rel == 1 || rel == 3) continue;
                button(rel == 2 ? "Разорвать" : "Союз (20 изумр.)", 200, 42 + row * 19, 100,
                        () -> send("ally", 0, v.getInt("id")));
                row++;
            }
        }
        if (tab == 4) {
            act("Узор", 180, 50, 100, "pattern", 0);
            for (int i = 0; i < 3; i++) act("Цвет " + (i + 1), 180, 70 + i * 20, 100, "color", i);
            act("Обновить флаги в деревнях", 80, 180, 160, "flags", 0);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partial, int mouseX, int mouseY) {
        g.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xF01A1F14);
        g.fill(leftPos, topPos + 22, leftPos + imageWidth, topPos + 23, 0xFFD4A52A);
    }

    private void text(GuiGraphics g, String s, int x, int y) { g.drawString(font, s, x, y, 0xFFFFFF, false); }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        boolean own = d().getBoolean("own");
        if (tab <= 1) {
            String head = !d().contains("id") ? "Деревни ещё не найдены"
                    : "Деревня №" + d().getInt("id") + (own ? "  ур. " + num(0) : "  (не твоя)");
            g.drawCenteredString(font, head, imageWidth / 2, 28, 0xFFD700);
        }
        if (tab == 0 && own) {
            text(g, "Жителей: " + num(3) + "   Лояльность: " + num(2) + "   " + IDEO[Math.min(8, num(4))], 4, 46);
            int[] jobs = d().getIntArray("jobs"), stock = d().getIntArray("stock");
            for (int i = 0; i < 3; i++) text(g, JOBS[i] + ": " + jobs[i], 4, 64 + i * 18);
            text(g, "Налог: " + num(1) + "%", 4, 118);
            for (int i = 0; i < 6; i++) text(g, RES[i] + ": " + stock[i], 140, 64 + i * 18);
            text(g, "Улучшение: ур. x (20 изумр., 32 брёвна, 32 камня)", 4, 200);
        }
        if (tab == 1) {
            text(g, "Солдат: " + d().getInt("army") + (own ? " из " + num(5) : "")
                    + (d().getBoolean("follow") ? " (идут за тобой)" : " (стоят)"), 4, 44);
            if (own) {
                int[] stock = d().getIntArray("stock");
                text(g, "Арсенал. На складе: железо " + stock[4] + ", изумруды " + stock[5], 4, 100);
                text(g, "Цены пишутся в чат, если не хватает", 4, 204);
            }
        }
        if (tab == 2) {
            int row = 0;
            for (int i = 0; i < list().size() && row < 9; i++) {
                CompoundTag v = list().getCompound(i);
                int rel = v.getInt("rel");
                if (rel == 1 || rel == 3) continue;
                text(g, "№" + v.getInt("id") + " " + (rel == 2 ? "союзник" : "нейтральная")
                        + "  X " + v.getInt("x") + " Z " + v.getInt("z"), 8, 46 + row * 19);
                row++;
            }
            if (row == 0) text(g, "Нет других деревень. Найди их!", 8, 46);
        }
        if (tab == 3) map(g);
        if (tab == 4) flag(g);
    }

    private void map(GuiGraphics g) {
        int cx = 160, cy = 121, half = 86;
        double px = minecraft.player.getX(), pz = minecraft.player.getZ(), far = 300;
        for (int i = 0; i < list().size(); i++) {
            CompoundTag v = list().getCompound(i);
            far = Math.max(far, Math.max(Math.abs(v.getInt("x") - px), Math.abs(v.getInt("z") - pz)) + 96);
        }
        double scale = half / far;
        g.fill(cx - half - 40, cy - half, cx + half + 40, cy + half, 0xFF2E3B22);
        int[] color = {0x999999, 0x33CC33, 0x3388FF, 0xFF3333};
        for (int i = 0; i < list().size(); i++) {
            CompoundTag v = list().getCompound(i);
            int x = cx + (int) ((v.getInt("x") - px) * scale), y = cy + (int) ((v.getInt("z") - pz) * scale);
            int r = Math.max(4, (int) (96 * scale)), c = color[v.getInt("rel")];
            g.fill(x - r, y - r, x + r, y + r, 0x66000000 | c);
            g.fill(x - 2, y - 2, x + 2, y + 2, 0xFF000000 | c);
            g.drawCenteredString(font, "№" + v.getInt("id"), x, y + 3, 0xFFFFFF);
        }
        g.fill(cx - 2, cy - 2, cx + 2, cy + 2, 0xFFFFFF00);
        text(g, "С", cx - 2, cy - half + 2);
        text(g, "Жёлтый - ты, зелёный - твои, синий - союз, красный - атака", 4, 214);
    }

    private void flag(GuiGraphics g) {
        int[] c = d().getIntArray("colors");
        if (c.length < 3) return;
        int p = d().getInt("pattern");
        for (int x = 0; x < 12; x++)
            for (int y = 0; y < 8; y++) {
                int color = switch (p) {
                    case 1 -> c[x / 4];
                    case 2 -> (x == 3 || x == 4 || y == 3 || y == 4) ? c[1] : c[0];
                    case 3 -> Math.pow(x - 5.5, 2) + Math.pow(y - 3.5, 2) <= 7 ? c[1] : c[0];
                    default -> c[2 - Math.min(2, y * 3 / 8)];
                };
                int sx = 30 + x * 11, sy = 50 + (7 - y) * 11;
                g.fill(sx, sy, sx + 11, sy + 11, 0xFF000000 | COLORS[color]);
            }
        text(g, "Узор: " + PATTERNS[p], 30, 146);
        text(g, "Нажимай цвета, пока не соберёшь свой флаг", 30, 160);
    }
}
