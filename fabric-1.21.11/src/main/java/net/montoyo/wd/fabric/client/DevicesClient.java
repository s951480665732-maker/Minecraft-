package net.montoyo.wd.fabric.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.montoyo.wd.fabric.DevicesMod;

public class DevicesClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        DevicesMod.opener = (device, key) -> {
            Minecraft mc = Minecraft.getInstance();
            if (Engine.ready()) {
                mc.setScreen(new DeviceScreen(device, key));
            } else if (mc.player != null) {
                String message = Engine.installed() ? "wddevices.device.loading" : "wddevices.device.missing";
                mc.player.displayClientMessage(Component.translatable(message), true);
            }
        };
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(Sessions::closeAll));
    }
}
