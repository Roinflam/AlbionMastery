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

public interface Platform {

    static Platform get() {
        return Holder.INSTANCE;
    }

    String name();

    // 模组构造之前列表还没建好，按加载前的清单答
    boolean isModLoaded(String modId);

    Optional<String> modVersion(String modId);

    Optional<String> modDisplayName(String modId);

    // 单人游戏的内置服务端也算
    boolean isClient();

    boolean isDedicatedServer();

    boolean isDevelopment();

    Path gameDir();

    Path configDir();

    // 客户端上没进世界、专用服还没起好时为 null
    @Nullable
    MinecraftServer currentServer();

    boolean isFakePlayer(Player player);

    Entity partParent(Entity entity);

    // 武器目录和专精罗盘按这个顺序排，所以要和各平台原先的遍历顺序一致，NeoForge 上就是原版注册表 holders() 的顺序。
    Iterable<Item> items();

    // 不是穿戴物品给 MAINHAND；NeoForge 先问物品自己的 getEquipmentSlot
    default EquipmentSlot equipmentSlot(ItemStack stack) {
        Equipable equipable = Equipable.get(stack);
        return equipable != null ? equipable.getEquipmentSlot() : EquipmentSlot.MAINHAND;
    }

    // 组件里没有就取物品默认的，不发属性事件
    default ItemAttributeModifiers ownAttributeModifiers(ItemStack stack) {
        ItemAttributeModifiers modifiers = stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        return modifiers.modifiers().isEmpty() ? stack.getItem().getDefaultAttributeModifiers() : modifiers;
    }

    // 不含附魔给的；NeoForge 上是属性事件改过的结果
    default ItemAttributeModifiers attributeModifiers(ItemStack stack) {
        return ownAttributeModifiers(stack);
    }

    final class Holder {
        static final Platform INSTANCE = Services.load(Platform.class);

        private Holder() {
        }
    }
}
