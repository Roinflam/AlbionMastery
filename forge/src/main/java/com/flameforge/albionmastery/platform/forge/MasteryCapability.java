package com.flameforge.albionmastery.platform.forge;

import com.flameforge.albionmastery.mastery.MasteryData;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;
import net.minecraftforge.common.capabilities.ICapabilitySerializable;
import net.minecraftforge.common.util.LazyOptional;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

// 死亡重生时数据靠 PlayerEvent.Clone 继承
public final class MasteryCapability {

    public static final Capability<MasteryData> MASTERY = CapabilityManager.get(new CapabilityToken<>() {
    });

    private MasteryCapability() {
    }

    public static class Provider implements ICapabilitySerializable<CompoundTag> {

        private final MasteryData data = new MasteryData();

        private final LazyOptional<MasteryData> optional = LazyOptional.of(() -> this.data);

        @Nonnull
        @Override
        public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, @Nullable Direction side) {
            return cap == MASTERY ? this.optional.cast() : LazyOptional.empty();
        }

        @Override
        public CompoundTag serializeNBT() {
            return this.data.serializeNBT();
        }

        @Override
        public void deserializeNBT(CompoundTag nbt) {
            this.data.deserializeNBT(nbt);
        }

        // 实体被移除时要调，否则别处抓着的 LazyOptional 还指着旧数据
        public void invalidate() {
            this.optional.invalidate();
        }
    }
}
