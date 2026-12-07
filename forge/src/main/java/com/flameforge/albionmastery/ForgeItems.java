package com.flameforge.albionmastery;

import com.flameforge.albionmastery.item.AmItems;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

final class ForgeItems {

    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, AmMod.MOD_ID);

    private static final RegistryObject<Item> TOME = ITEMS.register(AmItems.TOME_ID, AmItems::createTome);

    private ForgeItems() {
    }

    static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        AmItems.bindTome(TOME);
        modBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) {
                event.accept(TOME);
            }
        });
    }
}
