package com.flameforge.albionmastery;

import com.flameforge.albionmastery.item.AmItems;
import com.flameforge.albionmastery.item.TomeTier;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.List;

final class ForgeItems {

    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, AmMod.MOD_ID);

    private ForgeItems() {
    }

    static void register(IEventBus modBus) {
        List<RegistryObject<Item>> tomes = new ArrayList<>();
        for (TomeTier tier : TomeTier.values()) {
            RegistryObject<Item> tome = ITEMS.register(tier.itemId(), () -> AmItems.createTome(tier));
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
