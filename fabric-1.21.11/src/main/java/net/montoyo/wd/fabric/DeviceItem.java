package net.montoyo.wd.fabric;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** Handheld device (phone, tablet): right click to open the browser. */
public class DeviceItem extends Item {
    private final Device device;

    public DeviceItem(Device device, Properties properties) {
        super(properties);
        this.device = device;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide())
            DevicesMod.opener.accept(device, device.name());
        return InteractionResult.SUCCESS;
    }
}
