package com.flameforge.albionmastery.mixin;

import com.flameforge.albionmastery.AmMod;
import com.flameforge.albionmastery.mastery.MasteryData;
import com.flameforge.albionmastery.platform.PlatformData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// NeoForge / Fabric 版存的专精数据键 Forge 不认（Forge 存在 ForgeCaps，NeoForge 在 neoforge:attachments，Fabric 在顶层），saveWithoutId 又是从字段重建整份 NBT，第一次存盘后就没了，导入只有读档这一次机会
// 注在 readAdditionalSaveData 末尾：Entity.load 先读 ForgeCaps，Capability 已读完，导入不会被盖掉；ForgeCaps 里已有本模组的键就不动，哪怕是空的，那是在 Forge 上存过的记录，只看 NBT；方法只有一个出口，allow = 1
@Mixin(ServerPlayer.class)
public abstract class MasteryImportMixin {

    private static final String MASTERY_KEY = AmMod.MOD_ID + ":mastery";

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
            // 放行的话第一次存盘就把旧数据覆盖掉，宁可让这名玩家进不来
            throw new IllegalStateException("Found " + from + " mastery data for "
                    + self.getGameProfile().getName() + " but the capability is missing");
        }
        data.deserializeNBT(found.copy());
        AmMod.LOGGER.info("Imported mastery data from {} for {}: {} weapons, {} specializations",
                from, self.getGameProfile().getName(), data.getWeaponsView().size(), data.getSpecializationsView().size());
    }
}
