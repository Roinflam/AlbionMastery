package com.flameforge.albionmastery.client.weapon;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;

// 只在客户端存在，服务端不需要：伤害事件里能直接拿到武器 ID，类型由枪械索引查出。
// iconTexture 不为 null 时优先于 icon，铁魔法的法术图标是贴图不是物品，靠它画。
public record WeaponEntry(String key,
                          String typeKey,
                          String overallKey,
                          ResourceLocation weaponId,
                          String packNamespace,
                          Component displayName,
                          String type,
                          int sort,
                          ItemStack icon,
                          @Nullable ResourceLocation iconTexture) {

    public WeaponEntry(String key, String typeKey, String overallKey, ResourceLocation weaponId,
                       String packNamespace, Component displayName, String type, int sort,
                       ItemStack icon) {
        this(key, typeKey, overallKey, weaponId, packNamespace, displayName, type, sort, icon, null);
    }
}
