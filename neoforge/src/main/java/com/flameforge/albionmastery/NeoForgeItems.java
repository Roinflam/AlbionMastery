package com.flameforge.albionmastery;

import com.flameforge.albionmastery.item.AmItems;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

final class NeoForgeItems {

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(AmMod.MOD_ID);

    private static final DeferredItem<Item> TOME = ITEMS.register(AmItems.TOME_ID, AmItems::createTome);

    private NeoForgeItems() {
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
