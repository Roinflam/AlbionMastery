package com.flameforge.albionmastery.fabric;

import com.flameforge.albionmastery.AmMod;
import com.flameforge.albionmastery.item.AmItems;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.loot.v2.LootTableEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;

final class FabricItems {

    private FabricItems() {
    }

    static void register() {
        Item tome = Registry.register(BuiltInRegistries.ITEM,
                new ResourceLocation(AmMod.MOD_ID, AmItems.TOME_ID), AmItems.createTome());
        AmItems.bindTome(() -> tome);
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.INGREDIENTS).register(entries -> entries.accept(tome));
        LootTableEvents.MODIFY.register((resourceManager, lootManager, id, tableBuilder, source) -> {
            // 和 Forge 一样只动模组和原版自带的表，数据包覆盖过的不碰
            var pool = source.isBuiltin() ? AmItems.tomePool(id) : null;
            if (pool != null) {
                tableBuilder.withPool(pool);
            }
        });
    }
}
