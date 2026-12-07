package com.flameforge.albionmastery.fabric;

import com.flameforge.albionmastery.AMIds;
import com.flameforge.albionmastery.item.AmItems;
import com.flameforge.albionmastery.item.TomeTier;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;

import java.util.ArrayList;
import java.util.List;

final class FabricItems {

    private FabricItems() {
    }

    static void register() {
        List<Item> tomes = new ArrayList<>();
        for (TomeTier tier : TomeTier.values()) {
            Item tome = Registry.register(BuiltInRegistries.ITEM, AMIds.of(tier.itemId()), AmItems.createTome(tier));
            AmItems.bindTome(tier, () -> tome);
            tomes.add(tome);
        }
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.INGREDIENTS)
                .register(entries -> tomes.forEach(entries::accept));
        LootTableEvents.MODIFY.register((key, tableBuilder, source, registries) -> {
            // 只动模组和原版自带的表，数据包覆盖过的不碰
            if (source.isBuiltin()) {
                AmItems.tomePools(key.location()).forEach(tome -> tableBuilder.withPool(tome.pool()));
            }
        });
    }
}
