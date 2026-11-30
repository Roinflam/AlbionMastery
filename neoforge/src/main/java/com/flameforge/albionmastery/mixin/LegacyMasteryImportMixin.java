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
 * 读档时把别的平台存下的专精数据导入 NeoForge 的数据附件。
 *
 * <p>NeoForge 存在 {@code neoforge:attachments."albionmastery:mastery"}；1.20.1 Forge 存在
 * {@code ForgeCaps."albionmastery:mastery"}，Fabric（两个游戏版本）存在顶层 {@code albionmastery:mastery}，
 * 三处内容格式相同。NeoForge 不认后两个键，原版数据修复也不碰它们（玩家类型在各版本 schema 里都是可选字段，
 * 没声明的键原样保留），所以读进来时它们还在、只是没人读；而 {@code Entity.saveWithoutId} 每次从字段重建整份 NBT，
 * 第一次存盘后它们就没了。导入只有这一次机会。
 *
 * <p>为什么注在 {@code ServerPlayer.readAdditionalSaveData} 末尾：
 * <ul>
 *     <li>两条读档路都经过它：专用服和局域网客人读 {@code playerdata/<uuid>.dat}（{@code PlayerDataStorage.load}），
 *     单人房主读 {@code level.dat} 的 {@code Player} 节点（{@code PlayerList.load}），两边都先跑原版数据修复，
 *     再调 {@code Entity.load}，把完整的玩家 NBT 原样交给这个方法；</li>
 *     <li>{@code Entity.load} 先读附件再调它，到这里附件已经读完，导入不会被随后的读档覆盖；</li>
 *     <li>{@code PlayerEvent.LoadFromFile} 不带 NBT，房主的数据又不在玩家目录里，用不上。</li>
 * </ul>
 *
 * <p>附件键在就一概不动：这份档已经在 NeoForge 上存过，以它为准。不在时按 {@code ForgeCaps} → 顶层键的顺序找，
 * 用找到的第一个；四个平台的查找顺序相同（{@code ForgeCaps} → {@code neoforge:attachments} → 顶层），
 * 自己的键在这里排除掉了。判断看 NBT 本身，不看 {@code hasData}：附件读完之后、这里之前要是有别的代码先调了
 * {@code getData}，{@code hasData} 会为真，旧数据就被跳过，存盘后再也找不回来。
 *
 * <p>导入之后不用另做什么：{@link MasteryData#deserializeNBT} 末尾已标记要全量同步，登录时的特化迁移、
 * 等级重算和段位评定照常进行。
 *
 * <p>目标是原版方法，方法名写 Mojmap（1.21.1 NeoForge 运行期就是 Mojmap，不经重映射）。方法只有一个出口，
 * 命中数是 1；重复导入不会翻倍（第二次读到的是同一份数据），{@code allow} 仍卡在 1，多打上时启动就报出来。
 */
@Mixin(ServerPlayer.class)
public abstract class LegacyMasteryImportMixin {

    /** 1.20.1 Forge 存实体 Capability 的顶层键。 */
    private static final String FORGE_CAPS_KEY = "ForgeCaps";

    /** NeoForge 存数据附件的顶层键（{@code AttachmentHolder.ATTACHMENTS_NBT_KEY}）。 */
    private static final String ATTACHMENTS_KEY = "neoforge:attachments";

    /** 三处用的都是这个键：Capability 和附件的注册名，也是 Fabric 写在顶层的键名。 */
    private static final String MASTERY_KEY = AlbionMastery.MOD_ID + ":mastery";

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
        AlbionMastery.LOGGER.info("Imported mastery data from {} for {}: {} weapons, {} specializations",
                from, self.getGameProfile().getName(), data.getWeaponsView().size(), data.getSpecializationsView().size());
    }
}
