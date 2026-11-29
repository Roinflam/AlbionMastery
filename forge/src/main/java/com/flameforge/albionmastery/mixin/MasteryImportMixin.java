package com.flameforge.albionmastery.mixin;

import com.flameforge.albionmastery.AlbionMastery;
import com.flameforge.albionmastery.mastery.MasteryData;
import com.flameforge.albionmastery.platform.PlatformData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 同一份存档换到 Forge 上开时，把 NeoForge 或 Fabric 版存下的专精数据读进 Capability。
 *
 * <p>Forge 存在 {@code ForgeCaps."albionmastery:mastery"}，NeoForge 存在
 * {@code neoforge:attachments."albionmastery:mastery"}，Fabric 存在顶层 {@code albionmastery:mastery}，
 * 三处内容格式相同。别的平台的键 Forge 不认，{@code saveWithoutId} 又是从字段重建整份 NBT，
 * 第一次存盘后它们就没了，导入只有读档这一次机会。
 *
 * <p>{@code Entity.load} 先读 {@code ForgeCaps}、再调 {@code readAdditionalSaveData}，注在末尾时
 * Capability 已经读完，导入不会被随后的读档盖掉。专用服读 {@code playerdata}、单人房主读 {@code level.dat}
 * 的 {@code Player} 节点，两条路都经过这里。
 *
 * <p>只要 {@code ForgeCaps} 里有本模组的键就一概不动，哪怕里面是空的：那是这份档在 Forge 上存过的记录，
 * 以它为准。判断只看 NBT，不看数据对象是不是空的。方法只有一个出口，{@code allow = 1}。
 */
@Mixin(ServerPlayer.class)
public abstract class MasteryImportMixin {

    private static final String MASTERY_KEY = AlbionMastery.MOD_ID + ":mastery";

    @Inject(method = "readAdditionalSaveData(Lnet/minecraft/nbt/CompoundTag;)V", at = @At("TAIL"), allow = 1)
    private void albionmastery$importOtherPlatforms(CompoundTag tag, CallbackInfo ci) {
        if (tag.getCompound("ForgeCaps").contains(MASTERY_KEY)) {
            return;
        }
        String from;
        CompoundTag found;
        CompoundTag attachments = tag.getCompound("neoforge:attachments");
        if (attachments.contains(MASTERY_KEY, Tag.TAG_COMPOUND)) {
            from = "neoforge";
            found = attachments.getCompound(MASTERY_KEY);
        } else if (tag.contains(MASTERY_KEY, Tag.TAG_COMPOUND)) {
            from = "fabric";
            found = tag.getCompound(MASTERY_KEY);
        } else {
            return;
        }
        ServerPlayer self = (ServerPlayer) (Object) this;
        MasteryData data = PlatformData.get().mastery(self);
        if (data == null) {
            AlbionMastery.LOGGER.warn("Found {} mastery data for {} but the capability is missing; not imported",
                    from, self.getGameProfile().getName());
            return;
        }
        data.deserializeNBT(found.copy());
        AlbionMastery.LOGGER.info("Imported mastery data from {} for {}: {} weapons, {} specializations",
                from, self.getGameProfile().getName(), data.getWeaponsView().size(), data.getSpecializationsView().size());
    }
}
