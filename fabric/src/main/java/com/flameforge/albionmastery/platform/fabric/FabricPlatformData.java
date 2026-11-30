package com.flameforge.albionmastery.platform.fabric;

import com.flameforge.albionmastery.mastery.MasteryData;
import com.flameforge.albionmastery.platform.PlatformData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import javax.annotation.Nullable;

public final class FabricPlatformData implements PlatformData {

    @Nullable
    private static Player copySource;

    /**
     * 死亡复制时旧玩家已经移除，按 Forge 的规矩它的数据取不到；复制期间临时放行这一个，
     * 相当于 Forge 那边的 reviveCaps / invalidateCaps。只在服务端主线程调。
     */
    public static void whileCopying(Player original, Runnable action) {
        Player previous = copySource;
        copySource = original;
        try {
            action.run();
        } finally {
            copySource = previous;
        }
    }

    // 和 Forge 一样，移除了的玩家（死后被新实体顶替、下线）取不到数据
    @Nullable
    @Override
    public MasteryData mastery(Player player) {
        if (player.isRemoved() && player != copySource) {
            return null;
        }
        return ((MasteryHolder) player).albionmastery$mastery();
    }

    @Override
    public CompoundTag entityData(Entity entity) {
        return ((EntityDataHolder) entity).albionmastery$entityData();
    }
}
