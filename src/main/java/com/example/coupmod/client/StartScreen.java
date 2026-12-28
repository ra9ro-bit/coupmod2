package com.example.coupmod.client;

import com.example.coupmod.Nations;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;

public class StartScreen extends Screen {
    private final CompoundTag data;
    private EditBox name;

    public StartScreen(CompoundTag data) {
        super(Component.literal("Выбор страны"));
        this.data = data;
    }

    private int lands(int nation) {
        ListTag list = data.getList("list", 10);
        int n = 0;
        for (int i = 0; i < list.size(); i++)
            if (list.getCompound(i).getInt("rel") == 4 && list.getCompound(i).getInt("nation") == nation) n++;
        return n;
    }

    private void choose(int choice) {
        String text = name.getValue().isBlank() ? "Моя страна" : name.getValue().trim();
        minecraft.player.connection.sendCommand("coupstart " + choice + " " + text);
        onClose();
    }

    @Override
    protected void init() {
        int x = width / 2 - 110;
        for (int i = 0; i < 3; i++) {
            int n = i;
            Button b = Button.builder(Component.literal(Nations.NAMES[i] + " (земель: " + lands(i) + ")"), btn -> choose(n))
                    .bounds(x, 50 + i * 24, 220, 20).build();
            b.active = lands(i) > 0;
            addRenderableWidget(b);
        }
        name = new EditBox(font, x, 150, 220, 20, Component.literal("Название"));
        name.setMaxLength(24);
        name.setValue(data.getString("name"));
        addRenderableWidget(name);
        addRenderableWidget(Button.builder(Component.literal("Основать новую страну"), b -> choose(3))
                .bounds(x, 176, 220, 20).build());
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        g.drawCenteredString(font, "Играть за готовую страну", width / 2, 34, 0xFFD700);
        g.drawCenteredString(font, "Или напиши название своей", width / 2, 136, 0xFFD700);
    }
}
