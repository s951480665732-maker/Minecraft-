package net.montoyo.wd.fabric;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

import java.util.ArrayList;
import java.util.List;

public class DevicesMod implements ModInitializer {
    public static final String ID = "wddevices";

    /** Set by the client entrypoint; does nothing on a dedicated server. */
    public static Opener opener = (device, color, key) -> {
    };

    public interface Opener {
        void open(Device device, DeviceColor color, String key);
    }

    private final List<Item> items = new ArrayList<>();

    @Override
    public void onInitialize() {
        for (DeviceColor color : DeviceColor.values()) {
            for (Device device : Device.values()) {
                if (device.placeable)
                    registerBlock(device, color);
                else
                    registerHandheld(device, color);
            }
        }

        CreativeModeTab tab = FabricItemGroup.builder()
                .title(Component.translatable("itemGroup." + ID))
                .icon(() -> new ItemStack(items.get(0)))
                .displayItems((parameters, output) -> items.forEach(output::accept))
                .build();
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, id("main"), tab);
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(ID, path);
    }

    private void registerHandheld(Device device, DeviceColor color) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id(color.id(device)));
        Item item = new DeviceItem(device, color, new Item.Properties().setId(key).stacksTo(1));
        items.add(Registry.register(BuiltInRegistries.ITEM, key, item));
    }

    private void registerBlock(Device device, DeviceColor color) {
        ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, id(color.id(device)));
        Block block = Registry.register(BuiltInRegistries.BLOCK, blockKey,
                new DeviceBlock(device, color, BlockBehaviour.Properties.of().setId(blockKey).strength(1.5f).noOcclusion()));

        ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, id(color.id(device)));
        Item item = new BlockItem(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix());
        items.add(Registry.register(BuiltInRegistries.ITEM, itemKey, item));
    }
}
