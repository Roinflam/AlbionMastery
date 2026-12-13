package com.flameforge.albionmastery.client.weapon;

import net.minecraft.network.chat.Component;

import java.util.List;

public interface IWeaponProvider {

    String providerId();

    boolean isAvailable();

    Component sourceName();

    void collect(List<WeaponEntry> out);

    // 拔刀剑的形态刀不在定义表里，玩家切出新形态时清单得跟着补上；
    // 其余来源只随数据包、标签重载变化，那些时机已经会标记重建，默认不用管。
    default boolean isStale() {
        return false;
    }

    Component typeName(String type);
}
