package net.montoyo.wd.devices;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.montoyo.wd.WebDisplays;

/** Handheld device (phone, tablet): right click to open the browser. */
public class DeviceItem extends Item {
    private final Device device;
    private final DeviceColor color;

    public DeviceItem(Device device, DeviceColor color, Properties properties) {
        super(properties.stacksTo(1));
        this.device = device;
        this.color = color;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide)
            WebDisplays.PROXY.openDevice(device, color, color == DeviceColor.RAINBOW ? device.name() : color.id(device));
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
