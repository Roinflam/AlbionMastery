package com.flameforge.albionmastery.weapon.source;

import com.flameforge.albionmastery.client.weapon.IWeaponProvider;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.List;

/** 一个武器来源在客户端要做的事。只在客户端创建，见 {@link SourceRegistry#registerClient}。 */
public interface ClientSourceAdapter {

    String providerId();

    /** 专精界面里来源的先后（和解析先后不同：法术来源排在甜蜜魔法、匠魂前面）。 */
    int clientOrder();

    IWeaponProvider provider();

    /** 提示框里法术容器拆出的各项；不是本来源的容器返回 null。 */
    @Nullable
    default List<ResolvedWeapon> tooltipParts(ItemStack stack) {
        return null;
    }

    /** 提示框按符文（而不是按法术）列各项。 */
    default boolean tooltipPartsAreGlyphs() {
        return false;
    }

    default void clientTick() {
    }

    /** 退出世界时清缓存。 */
    default void clientClear() {
    }
}
