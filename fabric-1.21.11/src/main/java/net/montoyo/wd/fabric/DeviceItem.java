package net.montoyo.wd.fabric;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** Handheld device (phone, tablet): right click to open the browser. */
public class DeviceItem extends Item {
    private final Device device;
    private final DeviceColor color;

    public DeviceItem(Device device, DeviceColor color, Properties properties) {
        super(properties);
        this.device = device;
        this.color = color;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide())
            DevicesMod.opener.open(device, color, color == DeviceColor.RAINBOW ? device.name() : color.id(device));
        return InteractionResult.SUCCESS;
    }
}
