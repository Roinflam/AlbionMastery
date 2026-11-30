package com.flameforge.albionmastery.platform.fabric;

import net.minecraft.nbt.CompoundTag;

/** 由实体身上的 Mixin 实现。 */
public interface EntityDataHolder {

    CompoundTag albionmastery$entityData();
}
