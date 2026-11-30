package com.flameforge.albionmastery.mixin.fabric;

import com.flameforge.albionmastery.AmMod;
import com.flameforge.albionmastery.mastery.MasteryData;
import com.flameforge.albionmastery.platform.fabric.MasteryHolder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 玩家的专精数据，存在玩家 NBT 顶层的 {@code albionmastery:mastery}。不用 Fabric API 的数据附件（1.20.1 上还是实验接口）。
 *
 * <p>读档时自己的键不在，就按 Forge（{@code ForgeCaps}）→ NeoForge（{@code neoforge:attachments}）的顺序找一份导入，
 * 换加载器的老存档进度不丢；自己的键在时一概不动。另外两个平台按同一条规则认这里的键。
 */
@Mixin(Player.class)
public abstract class PlayerDataMixin implements MasteryHolder {

    @Unique
    private static final String ALBIONMASTERY$KEY = AmMod.MOD_ID + ":mastery";

    @Unique
    private final MasteryData albionmastery$mastery = new MasteryData();

    @Override
    public MasteryData albionmastery$mastery() {
        return this.albionmastery$mastery;
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void albionmastery$save(CompoundTag tag, CallbackInfo ci) {
        tag.put(ALBIONMASTERY$KEY, this.albionmastery$mastery.serializeNBT());
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void albionmastery$read(CompoundTag tag, CallbackInfo ci) {
        if (tag.contains(ALBIONMASTERY$KEY, Tag.TAG_COMPOUND)) {
            this.albionmastery$mastery.deserializeNBT(tag.getCompound(ALBIONMASTERY$KEY));
            return;
        }
        String from;
        CompoundTag found;
        CompoundTag forgeCaps = tag.getCompound("ForgeCaps");
        CompoundTag attachments = tag.getCompound("neoforge:attachments");
        if (forgeCaps.contains(ALBIONMASTERY$KEY, Tag.TAG_COMPOUND)) {
            from = "ForgeCaps";
            found = forgeCaps.getCompound(ALBIONMASTERY$KEY);
        } else if (attachments.contains(ALBIONMASTERY$KEY, Tag.TAG_COMPOUND)) {
            from = "neoforge";
            found = attachments.getCompound(ALBIONMASTERY$KEY);
        } else {
            return;
        }
        this.albionmastery$mastery.deserializeNBT(found.copy());
        AmMod.LOGGER.info("Imported mastery data from {} for {}: {} weapons, {} specializations",
                from, ((Player) (Object) this).getGameProfile().getName(),
                this.albionmastery$mastery.getWeaponsView().size(),
                this.albionmastery$mastery.getSpecializationsView().size());
    }
}
