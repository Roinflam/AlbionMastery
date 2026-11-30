package com.flameforge.albionmastery.platform.neoforge;

import com.flameforge.albionmastery.mastery.MasteryCapability;
import com.flameforge.albionmastery.mastery.MasteryData;
import com.flameforge.albionmastery.platform.PlatformData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import javax.annotation.Nullable;

public final class NeoForgePlatformData implements PlatformData {

    @Nullable
    @Override
    public MasteryData mastery(Player player) {
        return player.getData(MasteryCapability.MASTERY);
    }

    @Override
    public CompoundTag entityData(Entity entity) {
        return entity.getPersistentData();
    }
}
