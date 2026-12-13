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

// 别的平台存的专精数据（ForgeCaps."albionmastery:mastery" 或 Fabric 的顶层 albionmastery:mastery）NeoForge 不认也不清理，但 Entity.saveWithoutId 每次从字段重建整份 NBT，第一次存盘后它们就没了，所以导入只有这一次机会
// 注在 ServerPlayer.readAdditionalSaveData 末尾：专用服 / 局域网客人读 playerdata、单人房主读 level.dat 的 Player 节点，两条读档路都经过它，且 Entity.load 先读附件再调它，导入不会被覆盖
// 附件键在就不动（这份档已在 NeoForge 上存过）；不在时按 ForgeCaps → 顶层键的顺序取第一个。判断看 NBT 本身，不看 hasData：附件读完到这里之间有别的代码调过 getData，hasData 会为真，旧数据就被跳过
// 方法名写 Mojmap（1.21.1 NeoForge 运行期就是 Mojmap）；方法只有一个出口，命中数是 1，allow 卡在 1，多打上时启动就报出来
@Mixin(ServerPlayer.class)
public abstract class LegacyMasteryImportMixin {

    private static final String FORGE_CAPS_KEY = "ForgeCaps";

    private static final String ATTACHMENTS_KEY = "neoforge:attachments";

    private static final String MASTERY_KEY = AmMod.MOD_ID + ":mastery";

    @Inject(method = "readAdditionalSaveData(Lnet/minecraft/nbt/CompoundTag;)V", at = @At("TAIL"), allow = 1)
    private void albionmastery$importOtherPlatforms(CompoundTag tag, CallbackInfo ci) {
        if (tag.getCompound(ATTACHMENTS_KEY).contains(MASTERY_KEY, Tag.TAG_COMPOUND)) {
            return;
        }
        String from;
        CompoundTag found;
        CompoundTag caps = tag.getCompound(FORGE_CAPS_KEY);
        if (caps.contains(MASTERY_KEY, Tag.TAG_COMPOUND)) {
            from = "ForgeCaps";
            found = caps.getCompound(MASTERY_KEY);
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
                    + self.getGameProfile().getName() + " but the attachment is missing");
        }
        data.deserializeNBT(found);
        AmMod.LOGGER.info("Imported mastery data from {} for {}: {} weapons, {} specializations",
                from, self.getGameProfile().getName(), data.getWeaponsView().size(), data.getSpecializationsView().size());
    }
}
