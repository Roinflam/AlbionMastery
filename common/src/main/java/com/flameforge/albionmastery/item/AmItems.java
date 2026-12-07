package com.flameforge.albionmastery.item;

import com.flameforge.albionmastery.config.MasteryConfig;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;

import javax.annotation.Nullable;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/** 模组自己的物品。注册由各平台做，注册好的对象登记到这里给公共代码用。 */
public final class AmItems {

    public static final String TOME_ID = "mastery_tome";

    private static Supplier<? extends Item> tome = () -> null;

    private static volatile LongSupplier tomeXpView = () -> MasteryConfig.serverSnapshot().tomeXp;

    private AmItems() {
    }

    public static Item createTome() {
        return new MasteryTomeItem(new Item.Properties().rarity(Rarity.UNCOMMON));
    }

    public static void bindTome(Supplier<? extends Item> registered) {
        tome = registered;
    }

    @Nullable
    public static Item tome() {
        return tome.get();
    }

    /** 提示框里显示的经验数；客户端入口换成读服务端同步过来的快照。 */
    public static void setTomeXpView(LongSupplier view) {
        tomeXpView = view;
    }

    static long tomeXpForDisplay() {
        return tomeXpView.getAsLong();
    }

    /** 这张战利品表要不要加专精之书；不加返回 null。 */
    @Nullable
    public static LootPool.Builder tomePool(ResourceLocation tableId) {
        Float chance = MasteryConfig.tomeLootTables().get(tableId);
        Item item = tome();
        if (chance == null || item == null) {
            return null;
        }
        return LootPool.lootPool()
                .setRolls(ConstantValue.exactly(1.0F))
                .when(LootItemRandomChanceCondition.randomChance(chance))
                .add(LootItem.lootTableItem(item));
    }
}
