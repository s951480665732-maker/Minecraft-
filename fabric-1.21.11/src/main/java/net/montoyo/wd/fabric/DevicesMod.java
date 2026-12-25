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
import java.util.Locale;
import java.util.function.BiConsumer;

public class DevicesMod implements ModInitializer {
    public static final String ID = "wddevices";

    /** Set by the client entrypoint; does nothing on a dedicated server. */
    public static BiConsumer<Device, String> opener = (device, key) -> {
    };

    private final List<Item> items = new ArrayList<>();

    @Override
    public void onInitialize() {
        registerHandheld(Device.PHONE);
        registerHandheld(Device.TABLET);
        registerBlock(Device.LAPTOP);
        registerBlock(Device.PC);
        registerBlock(Device.TV);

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

    private static String name(Device device) {
        return "rainbow_" + device.name().toLowerCase(Locale.ROOT);
    }

    private void registerHandheld(Device device) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id(name(device)));
        Item item = new DeviceItem(device, new Item.Properties().setId(key).stacksTo(1));
        items.add(Registry.register(BuiltInRegistries.ITEM, key, item));
    }

    private void registerBlock(Device device) {
        ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, id(name(device)));
        Block block = Registry.register(BuiltInRegistries.BLOCK, blockKey,
                new DeviceBlock(device, BlockBehaviour.Properties.of().setId(blockKey).strength(1.5f).noOcclusion()));

        ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, id(name(device)));
        Item item = new BlockItem(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix());
        items.add(Registry.register(BuiltInRegistries.ITEM, itemKey, item));
    }
}
