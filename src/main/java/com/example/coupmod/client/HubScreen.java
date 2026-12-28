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
    private static final String[] TABS = {"Деревня", "Войска", "Союзы", "Карта", "Флаг", "Арсенал", "Стройка"};
    private static final String[] RES = {"Хлеб", "Брёвна", "Камень", "Уголь", "Железо", "Изумруды"};
    private static final String[] JOBS = {"Фермеры", "Лесорубы", "Шахтёры"};
    private static final String[] IDEO = {"нет", "Монархия", "Коммунизм", "Демократия", "Диктатура",
            "Капитализм", "Теократия", "Технократия", "Империя"};
    private static final String[] GOODS = {"Пистолет", "Винтовка", "Пулемёт", "Дробовик", "Снайперка",
            "Ракетница", "Нож", "Аптечка", "Каска", "Бронежилет", "Штаны", "Берцы"};
    private static final String[] PATTERNS = {"Полосы", "Вертикальные", "Крест", "Круг"};
    private static final int[] COLORS = {0xF9FFFE, 0xF9801D, 0xC74EBD, 0x3AB3DA, 0xFED83D, 0x80C71F, 0xF38BAA,
            0x474F52, 0x9D9D97, 0x169C9C, 0x8932B8, 0x3C44AA, 0x835432, 0x5E7C16, 0xB02E26, 0x1D1D21};

    private static final String[] KINDS = {"Стрелки", "Снайперы", "Пулемётчики", "Медики", "Гранатомёты"};
    private static final String[] BUILD = {"Казарма", "Сторожевая вышка", "Стены"};
    private static final String[] BUILD_INFO = {"+30 к лимиту, боец каждые 5 мин. 96 брёвен, 64 камня, 16 железа",
            "2 бесплатных снайпера. 48 брёвен, 96 камня, 16 железа",
            "сильная оборона. 64 брёвна, 384 камня, 16 железа"};
    private int tab;

    public HubScreen(HubMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 350;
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
    protected void containerTick() {
        super.containerTick();
        if (tab == 7) {
            CompoundTag copy = d();
            minecraft.player.closeContainer();
            minecraft.setScreen(new StartScreen(copy));
            return;
        }
        if (tab == 3) {
            CompoundTag copy = d();
            minecraft.player.closeContainer();
            minecraft.setScreen(new MapScreen(copy));
        }
    }

    @Override
    protected void init() {
        super.init();
        for (int i = 0; i < TABS.length; i++) {
            int t = i;
            button(TABS[i], 3 + i * 49, 4, 48, () -> { tab = t; rebuildWidgets(); });
        }
        if (tab <= 1 || tab >= 5) {
            button("<", 4, 24, 18, () -> cycle(-1));
            button(">", 328, 24, 18, () -> cycle(1));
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
            act("Улучшить", 4, 176, 110, "upgrade", 0);
            act("Сделать столицей", 242, 176, 104, "capital", 0);
            act("Сменить идеологию", 118, 176, 120, "ideology", 0);
        }
        if (tab == 1) {
            if (own)
                for (int k = 0; k < 5; k++) {
                    int y = 60 + k * 24;
                    act("+1", 150, y, 26, "hire", k * 100 + 1);
                    act("+10", 178, y, 30, "hire", k * 100 + 10);
                    act("В гарн.1", 216, y, 52, "gin", k * 100 + 1);
                    act("10", 270, y, 24, "gin", k * 100 + 10);
                    act("Назад", 300, y, 44, "gout", k * 100 + 10);
                }
            act("Идти/стоять", 4, 188, 100, "follow", 0);
            act("Собрать ко мне", 108, 188, 110, "muster", 0);
        }
        if (tab == 5 && own)
            for (int i = 0; i < GOODS.length; i++)
                act(GOODS[i], 16 + (i % 3) * 108, 66 + (i / 3) * 22, 102, "buy", i);
        if (tab == 6 && own)
            for (int i = 0; i < 3; i++) act(BUILD[i], 4, 50 + i * 40, 130, "build", i);
        if (tab == 2) {
            int row = 0;
            for (int i = 0; i < list().size() && row < 9; i++) {
                CompoundTag v = list().getCompound(i);
                int rel = v.getInt("rel");
                if (rel == 1 || rel == 3 || rel == 4) continue;
                button(rel == 2 ? "Разорвать" : "Союз (20 изумр.)", 200, 42 + row * 19, 100,
                        () -> send("ally", 0, v.getInt("id")));
                row++;
            }
        }
        if (tab == 4) {
            act("Узор", 180, 50, 100, "pattern", 0);
            if (!d().getBoolean("chosen")) button("Выбор страны", 180, 140, 100, () -> tab = 7);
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
        if (tab <= 1 || tab >= 5) {
            String head = !d().contains("id") ? "Деревни ещё не найдены"
                    : d().getString("title") + " №" + d().getInt("id") + (own ? "  ур. " + num(0) : "  (не твоя)");
            g.drawCenteredString(font, head, imageWidth / 2, 28, 0xFFD700);
        }
        if (tab == 0 && own) {
            text(g, "Жителей: " + num(3) + "   Лояльность: " + num(2) + "   " + IDEO[Math.min(8, num(4))], 4, 46);
            int[] jobs = d().getIntArray("jobs"), stock = d().getIntArray("stock");
            for (int i = 0; i < 3; i++) text(g, JOBS[i] + ": " + jobs[i], 4, 64 + i * 18);
            text(g, "Налог: " + num(1) + "%", 4, 118);
            for (int i = 0; i < 6; i++) text(g, RES[i] + ": " + stock[i], 140, 64 + i * 18);
            text(g, "Хлеб: +" + jobs[0] * 6 * num(0) + "/мин, едят " + num(3), 4, 138);
            text(g, "Улучшение: ур. x (20 изумр., 32 брёвна, 32 камня)", 4, 200);
        }
        if (tab == 1) {
            int[] squad = d().getIntArray("squad"), guard = d().getIntArray("guard");
            int all = 0;
            for (int n : squad) all += n;
            text(g, "Всего в армии: " + (own ? d().getInt("total") + " из " + num(5) : "" + all)
                    + (d().getBoolean("follow") ? "  (отряд идёт за тобой)" : "  (отряд стоит)"), 4, 44);
            for (int k = 0; k < 5 && k < squad.length; k++)
                text(g, KINDS[k] + ": " + squad[k] + (own && k < guard.length ? " | " + guard[k] : ""), 4, 64 + k * 24);
            if (own) text(g, "Числа: отряд | гарнизон", 4, 214);
        }
        if (tab == 5 && own) {
            int[] stock = d().getIntArray("stock");
            text(g, "На складе: железо " + stock[4] + ", изумруды " + stock[5], 16, 48);
        }
        if (tab == 6 && own)
            for (int i = 0; i < 3; i++) {
                boolean done = (d().getInt("buildings") & 1 << i) != 0;
                if (done) text(g, "построено", 142, 54 + i * 40);
                text(g, BUILD_INFO[i], 4, 70 + i * 40);
            }
        if (tab == 2) {
            int row = 0;
            for (int i = 0; i < list().size() && row < 9; i++) {
                CompoundTag v = list().getCompound(i);
                int rel = v.getInt("rel");
                if (rel == 1 || rel == 3 || rel == 4) continue;
                text(g, "№" + v.getInt("id") + " " + (rel == 2 ? "союзник" : "нейтральная")
                        + "  X " + v.getInt("x") + " Z " + v.getInt("z"), 8, 46 + row * 19);
                row++;
            }
            if (row == 0) text(g, "Нет других деревень. Найди их!", 8, 46);
        }
        if (tab == 4) flag(g);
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
