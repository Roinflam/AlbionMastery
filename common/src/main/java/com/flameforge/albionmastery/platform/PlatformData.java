package com.flameforge.albionmastery.platform;

import com.flameforge.albionmastery.mastery.MasteryData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import javax.annotation.Nullable;

public interface PlatformData {

    static PlatformData get() {
        return Holder.INSTANCE;
    }

    // 玩家刚构造、数据还没挂上时为 null
    @Nullable
    MasteryData mastery(Player player);

    // NeoForge 上就是 getPersistentData()，键名要和已有存档里的一样。
    CompoundTag entityData(Entity entity);

    final class Holder {
        static final PlatformData INSTANCE = Services.load(PlatformData.class);

        private Holder() {
        }
    }
}
