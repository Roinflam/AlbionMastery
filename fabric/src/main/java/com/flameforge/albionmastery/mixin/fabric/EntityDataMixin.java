package com.flameforge.albionmastery.mixin.fabric;

import com.flameforge.albionmastery.AmMod;
import com.flameforge.albionmastery.platform.fabric.EntityDataHolder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 随实体存盘的小袋子，Forge 上是 getPersistentData()：用到时才建，只在非空时写进存档，
 * 没用过的实体存档里不多出这个键。
 */
@Mixin(Entity.class)
public abstract class EntityDataMixin implements EntityDataHolder {

    @Unique
    private static final String ALBIONMASTERY$KEY = AmMod.MOD_ID + ":data";

    @Unique
    private CompoundTag albionmastery$data;

    @Override
    public CompoundTag albionmastery$entityData() {
        if (this.albionmastery$data == null) {
            this.albionmastery$data = new CompoundTag();
        }
        return this.albionmastery$data;
    }

    @Inject(method = "saveWithoutId", at = @At("HEAD"))
    private void albionmastery$save(CompoundTag tag, CallbackInfoReturnable<CompoundTag> cir) {
        if (this.albionmastery$data != null && !this.albionmastery$data.isEmpty()) {
            tag.put(ALBIONMASTERY$KEY, this.albionmastery$data.copy());
        }
    }

    @Inject(method = "load", at = @At("HEAD"))
    private void albionmastery$load(CompoundTag tag, CallbackInfo ci) {
        if (tag.contains(ALBIONMASTERY$KEY, Tag.TAG_COMPOUND)) {
            this.albionmastery$data = tag.getCompound(ALBIONMASTERY$KEY);
        }
    }
}
