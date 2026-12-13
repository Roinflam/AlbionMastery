package com.flameforge.albionmastery.weapon.source;

import com.flameforge.albionmastery.client.weapon.IWeaponProvider;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.List;

public interface ClientSourceAdapter {

    String providerId();

    // 和解析先后不同：法术来源排在甜蜜魔法、匠魂前面
    int clientOrder();

    IWeaponProvider provider();

    @Nullable
    default List<ResolvedWeapon> tooltipParts(ItemStack stack) {
        return null;
    }

    default boolean tooltipPartsAreGlyphs() {
        return false;
    }

    default void clientTick() {
    }

    default void clientClear() {
    }
}
