package com.flameforge.albionmastery.platform.neoforge;

import com.flameforge.albionmastery.AmMod;
import com.flameforge.albionmastery.mastery.MasteryData;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.attachment.IAttachmentSerializer;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

// 1.21.1 没有实体 Capability，改用数据附件，类名沿用 1.20.1
// 存档键是 neoforge:attachments 下的 albionmastery:mastery，内容和 1.20.1 ForgeCaps 下同名键一字不差；死亡重生、出末地走 MasteryData#copyFrom：默认的写出再读回会丢掉瞬态标记，且读回不重算等级，到下一次全量同步之前等级全是 0
public final class MasteryCapability {

    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, AmMod.MOD_ID);

    // 注册名同时是存档里的键 albionmastery:mastery
    public static final Supplier<AttachmentType<MasteryData>> MASTERY = ATTACHMENTS.register("mastery",
            () -> AttachmentType.builder(MasteryData::new)
                    // 不用 serializable(...)：它要 MasteryData 实现带 HolderLookup.Provider 参数的 INBTSerializable，
                    // 转接一层让 MasteryData 和 1.20.1 保持一样
                    .serialize(new IAttachmentSerializer<CompoundTag, MasteryData>() {
                        @Override
                        public MasteryData read(IAttachmentHolder holder, CompoundTag tag, HolderLookup.Provider provider) {
                            MasteryData data = new MasteryData();
                            data.deserializeNBT(tag);
                            return data;
                        }

                        @Override
                        public CompoundTag write(MasteryData data, HolderLookup.Provider provider) {
                            return data.serializeNBT();
                        }
                    })
                    // 这两项必须写在 serialize 之后，否则构建时抛 IllegalStateException
                    .copyOnDeath()
                    .copyHandler((data, holder, provider) -> {
                        MasteryData copy = new MasteryData();
                        copy.copyFrom(data);
                        return copy;
                    })
                    .build());

    private MasteryCapability() {
    }

    public static void register(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
    }
}
