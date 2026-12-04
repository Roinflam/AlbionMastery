package com.flameforge.albionmastery.platform;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;

import javax.annotation.Nullable;
import java.nio.file.Path;
import java.util.Optional;

/**
 * 环境和模组列表的查询，两端都能用。
 */
public interface Platform {

    static Platform get() {
        return Holder.INSTANCE;
    }

    /** {@code "forge"}、{@code "neoforge"}、{@code "fabric"}。 */
    String name();

    /** 模组列表还没建好时（模组构造之前）按加载前的清单答。 */
    boolean isModLoaded(String modId);

    /** 原样的版本串，没装为空。 */
    Optional<String> modVersion(String modId);

    /** 模组列表里显示的名字，没装为空。 */
    Optional<String> modDisplayName(String modId);

    /** 物理客户端（单人游戏的内置服务端也算）。 */
    boolean isClient();

    boolean isDedicatedServer();

    /** 从源码起的开发环境。 */
    boolean isDevelopment();

    Path gameDir();

    Path configDir();

    /** 当前在跑的服务端；客户端上没进世界、专用服还没起好时为 null。 */
    @Nullable
    MinecraftServer currentServer();

    /** 机器、模组代替玩家做事时用的假玩家。 */
    boolean isFakePlayer(Player player);

    /** 多段实体（末影龙的各段这类）的本体；不是多段实体的一段就原样返回。 */
    Entity partParent(Entity entity);

    /**
     * 遍历全部物品。武器目录和专精罗盘按这个顺序排，所以要和各平台原先的遍历顺序一致：
     * NeoForge 上就是原版注册表 {@code holders()} 的顺序。
     */
    Iterable<Item> items();

    /** 物品穿在身上进哪个槽，不是穿戴物品给 MAINHAND。NeoForge 先问物品自己的 getEquipmentSlot。 */
    default EquipmentSlot equipmentSlot(ItemStack stack) {
        Equipable equipable = Equipable.get(stack);
        return equipable != null ? equipable.getEquipmentSlot() : EquipmentSlot.MAINHAND;
    }

    /** 物品本身的属性（组件，没有就取物品默认的），不发属性事件。 */
    default ItemAttributeModifiers ownAttributeModifiers(ItemStack stack) {
        ItemAttributeModifiers modifiers = stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        return modifiers.modifiers().isEmpty() ? stack.getItem().getDefaultAttributeModifiers() : modifiers;
    }

    /** 实际生效的属性，不含附魔给的。NeoForge 上是属性事件改过的结果。 */
    default ItemAttributeModifiers attributeModifiers(ItemStack stack) {
        return ownAttributeModifiers(stack);
    }

    final class Holder {
        static final Platform INSTANCE = Services.load(Platform.class);

        private Holder() {
        }
    }
}
