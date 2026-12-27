package com.example.coupmod.client;

import com.example.coupmod.CoupMod;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = CoupMod.MODID, value = Dist.CLIENT)
public class ClientTicks {
    private static int ticks;

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.phase != TickEvent.Phase.END || mc.level == null || mc.player == null) return;
        MapData.scan();
        if (++ticks % 600 == 0) MapData.save();
        while (ClientSetup.MAP_KEY.consumeClick())
            mc.player.connection.sendCommand("coup 3 0 open 0");
    }
}
