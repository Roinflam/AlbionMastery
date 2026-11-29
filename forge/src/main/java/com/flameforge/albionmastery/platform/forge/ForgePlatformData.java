package com.flameforge.albionmastery.platform.forge;

import com.flameforge.albionmastery.mastery.MasteryCapability;
import com.flameforge.albionmastery.mastery.MasteryData;
import com.flameforge.albionmastery.platform.PlatformData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import javax.annotation.Nullable;

public final class ForgePlatformData implements PlatformData {

    @Nullable
    @Override
    public MasteryData mastery(Player player) {
        return player.getCapability(MasteryCapability.MASTERY).orElse(null);
    }

    @Override
    public CompoundTag entityData(Entity entity) {
        return entity.getPersistentData();
    }
}
