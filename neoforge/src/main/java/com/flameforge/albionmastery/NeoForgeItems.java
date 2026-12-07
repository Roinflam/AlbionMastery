package com.flameforge.albionmastery;

import com.flameforge.albionmastery.item.AmItems;
import com.flameforge.albionmastery.item.TomeTier;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;

final class NeoForgeItems {

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(AmMod.MOD_ID);

    private NeoForgeItems() {
    }

    static void register(IEventBus modBus) {
        List<DeferredItem<Item>> tomes = new ArrayList<>();
        for (TomeTier tier : TomeTier.values()) {
            DeferredItem<Item> tome = ITEMS.register(tier.itemId(), () -> AmItems.createTome(tier));
            AmItems.bindTome(tier, tome);
            tomes.add(tome);
        }
        ITEMS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) {
                tomes.forEach(event::accept);
            }
        });
    }
}
