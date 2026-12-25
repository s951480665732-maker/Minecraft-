package net.montoyo.wd.fabric.client;

import net.dimaskama.mcef.api.MCEFApi;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.montoyo.wd.fabric.DevicesMod;

public class DevicesClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        DevicesMod.opener = (device, color, key) -> {
            Minecraft mc = Minecraft.getInstance();
            // The first call starts the download of Chromium in the background
            MCEFApi.Initialization init = MCEFApi.initialize();
            if (init.getFuture().isCompletedExceptionally()) {
                say(mc, Component.translatable("wddevices.device.failed"));
            } else if (init.getFuture().isDone()) {
                mc.setScreen(new DeviceScreen(device, color, key));
            } else {
                float percent = init.getPercentage();
                say(mc, Component.translatable("wddevices.device.loading", percent < 0 ? "..." : (int) percent + "%"));
            }
        };
        WorldScreens.register();
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(Sessions::closeAll));
    }

    private static void say(Minecraft mc, Component message) {
        if (mc.player != null)
            mc.player.displayClientMessage(message, true);
    }
}
