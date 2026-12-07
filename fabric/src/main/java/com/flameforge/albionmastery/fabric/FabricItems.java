package com.flameforge.albionmastery.fabric;

import com.flameforge.albionmastery.AmMod;
import com.flameforge.albionmastery.item.AmItems;
import com.flameforge.albionmastery.item.TomeTier;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.loot.v2.LootTableEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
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
            Item tome = Registry.register(BuiltInRegistries.ITEM,
                    new ResourceLocation(AmMod.MOD_ID, tier.itemId()), AmItems.createTome(tier));
            AmItems.bindTome(tier, () -> tome);
            tomes.add(tome);
        }
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.INGREDIENTS)
                .register(entries -> tomes.forEach(entries::accept));
        LootTableEvents.MODIFY.register((resourceManager, lootManager, id, tableBuilder, source) -> {
            // 和 Forge 一样只动模组和原版自带的表，数据包覆盖过的不碰
            if (source.isBuiltin()) {
                AmItems.tomePools(id).forEach(tome -> tableBuilder.withPool(tome.pool()));
            }
        });
    }
}
