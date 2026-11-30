package com.flameforge.albionmastery.platform;

import com.flameforge.albionmastery.mastery.MasteryData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import javax.annotation.Nullable;

/**
 * 挂在实体身上、随存档写出的数据。
 */
public interface PlatformData {

    static PlatformData get() {
        return Holder.INSTANCE;
    }

    /** 玩家的专精数据；玩家刚构造、数据还没挂上时为 null。 */
    @Nullable
    MasteryData mastery(Player player);

    /**
     * 随实体存盘的一小块数据（箭上记射它的武器这类），可以直接改。
     * NeoForge 上就是 {@code getPersistentData()}，键名要和线上存档里的一样。
     */
    CompoundTag entityData(Entity entity);

    final class Holder {
        static final PlatformData INSTANCE = Services.load(PlatformData.class);

        private Holder() {
        }
    }
}
