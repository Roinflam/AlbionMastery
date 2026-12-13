package com.flameforge.albionmastery.item;

import com.flameforge.albionmastery.config.MasteryConfig;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.function.ToLongFunction;

public final class AmItems {

    private static final Map<TomeTier, Supplier<? extends Item>> TOMES = new EnumMap<>(TomeTier.class);

    private static volatile ToLongFunction<TomeTier> tomeXpView = tier -> MasteryConfig.serverSnapshot().tomeXp(tier);

    private AmItems() {
    }

    public static Item createTome(TomeTier tier) {
        return new MasteryTomeItem(tier, new Item.Properties().rarity(tier.rarity()));
    }

    public static void bindTome(TomeTier tier, Supplier<? extends Item> registered) {
        TOMES.put(tier, registered);
    }

    @Nullable
    public static Item tome(TomeTier tier) {
        Supplier<? extends Item> supplier = TOMES.get(tier);
        return supplier == null ? null : supplier.get();
    }

    // 客户端换成读服务端同步过来的快照
    public static void setTomeXpView(ToLongFunction<TomeTier> view) {
        tomeXpView = view;
    }

    static long tomeXpForDisplay(TomeTier tier) {
        return tomeXpView.applyAsLong(tier);
    }

    public record TomePool(TomeTier tier, LootPool.Builder pool) {
    }

    public static List<TomePool> tomePools(ResourceLocation tableId) {
        Map<TomeTier, Float> chances = MasteryConfig.tomeLoot().chancesFor(tableId);
        if (chances.isEmpty()) {
            return List.of();
        }
        List<TomePool> pools = new ArrayList<>(chances.size());
        chances.forEach((tier, chance) -> {
            Item item = tome(tier);
            if (item != null) {
                pools.add(new TomePool(tier, LootPool.lootPool()
                        .setRolls(ConstantValue.exactly(1.0F))
                        .when(LootItemRandomChanceCondition.randomChance(chance))
                        .add(LootItem.lootTableItem(item))));
            }
        });
        return pools;
    }
}
