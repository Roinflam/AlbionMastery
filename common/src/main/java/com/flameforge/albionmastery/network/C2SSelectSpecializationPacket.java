package com.flameforge.albionmastery.network;

import com.flameforge.albionmastery.AMIds;
import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.event.CommonEventHandler;
import com.flameforge.albionmastery.mastery.MasteryHelper;
import com.flameforge.albionmastery.mastery.MasteryData;
import com.flameforge.albionmastery.mastery.spec.SpecTerms;
import com.flameforge.albionmastery.mastery.spec.Specialization;
import com.flameforge.albionmastery.mastery.spec.SpecializationManager;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import net.minecraft.ChatFormatting;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import javax.annotation.Nullable;

// 处理时必须把客户端当成不可信输入：包里只带一个特化键，
// 解锁条件、冷却、键是否合法全部在服务端重新判一遍，客户端界面里的置灰不构成授权。
public class C2SSelectSpecializationPacket implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<C2SSelectSpecializationPacket> TYPE =
            new CustomPacketPayload.Type<>(AMIds.of("select_specialization"));

    private final String typeKey;

    private final String specKey;

    private final int slot;

    private final String weaponKey;

    private final boolean followType;

    private static final int MAX_WEAPON_KEY = 256;

    public C2SSelectSpecializationPacket(String typeKey, String specKey) {
        this(typeKey, specKey, 1);
    }

    public C2SSelectSpecializationPacket(String typeKey, String specKey, int slot) {
        this(typeKey, specKey, slot, "", false);
    }

    public C2SSelectSpecializationPacket(String typeKey, String specKey, int slot, String weaponKey,
                                         boolean followType) {
        this.typeKey = typeKey;
        this.specKey = specKey;
        this.slot = slot;
        this.weaponKey = weaponKey == null ? "" : weaponKey;
        this.followType = followType;
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeUtf(this.typeKey, 128);
        buf.writeUtf(this.specKey, 128);
        buf.writeVarInt(this.slot);
        buf.writeUtf(this.weaponKey, MAX_WEAPON_KEY);
        buf.writeBoolean(this.followType);
    }

    public static C2SSelectSpecializationPacket decode(FriendlyByteBuf buf) {
        return new C2SSelectSpecializationPacket(buf.readUtf(128), buf.readUtf(128),
                Math.max(1, Math.min(WeaponKeys.SPEC_SLOTS, buf.readVarInt())),
                buf.readUtf(MAX_WEAPON_KEY), buf.readBoolean());
    }

    public static void handle(C2SSelectSpecializationPacket packet, @Nullable ServerPlayer player) {
        if (player == null) {
            return;
        }
        String weapon = packet.weaponKey.isEmpty() ? null : packet.weaponKey;
        if (packet.followType) {
            if (weapon == null) {
                return;
            }
            SpecializationManager.Result result = SpecializationManager.followType(player, packet.typeKey, weapon);
            // 失败也要给话：只放一声拒绝音的话，玩家只会觉得按钮点了没反应
            String provider = WeaponKeys.providerOf(packet.typeKey);
            Component feedback = switch (result) {
                case OK -> Component.translatable(SpecTerms.bySource("msg.albionmastery.spec_follow_type", provider),
                        SpecTerms.of(provider, "page")).withStyle(ChatFormatting.GOLD);
                case COOLDOWN -> Component.translatable("msg.albionmastery.spec_cooldown",
                                SpecTerms.of(provider, "spec"),
                                formatDuration(SpecializationManager.remainingSwitchCooldown(
                                        player, packet.typeKey, weapon, MasteryConfig.serverSnapshot())))
                        .withStyle(ChatFormatting.RED);
                case DISABLED -> Component.translatable("msg.albionmastery.spec_disabled")
                        .withStyle(ChatFormatting.RED);
                default -> null;
            };
            if (feedback != null) {
                player.displayClientMessage(feedback, true);
            }
            if (result == SpecializationManager.Result.OK) {
                CommonEventHandler.syncFull(player);
            }
            playFeedbackSound(player, result);
            return;
        }
        Specialization spec = Specialization.byKey(packet.specKey);
        if (spec == null) {
            // 键不认识：要么是客户端版本不一致，要么是有人在乱发包，直接丢掉
            return;
        }
        SpecializationManager.Result result =
                SpecializationManager.select(player, packet.typeKey, weapon, packet.slot, spec);
        Component feedback = describe(result, player, spec, packet.typeKey, weapon, packet.slot,
                weapon != null);
        if (feedback != null) {
            player.displayClientMessage(feedback, true);
        }
        // 成功和失败各给一声，光靠物品栏上方那行小字很容易没注意到
        playFeedbackSound(player, result);
        if (result == SpecializationManager.Result.OK) {
            // syncFull 会顺带给排行榜打标记（榜上的特化数要更新）并重算挂在属性上的特化效果
            CommonEventHandler.syncFull(player);
        }
    }

    private static void playFeedbackSound(ServerPlayer player, SpecializationManager.Result result) {
        switch (result) {
            case OK -> player.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS,
                    0.6F, 1.4F);
            case LOCKED, COOLDOWN, DISABLED, DUPLICATE, CONFLICT, NOT_LEVELED -> player.playNotifySound(SoundEvents.VILLAGER_NO,
                    SoundSource.PLAYERS, 0.7F, 1.0F);
            default -> {
            }
        }
    }

    @Nullable
    private static Component describe(SpecializationManager.Result result, ServerPlayer player,
                                      Specialization spec, String typeKey, @Nullable String weaponKey,
                                      int slot, boolean forWeapon) {
        return switch (result) {
            case OK -> Component.translatable(forWeapon
                            ? "msg.albionmastery.spec_selected_weapon" : "msg.albionmastery.spec_selected_slot",
                    SpecTerms.slot(spec.sourceId(), slot),
                    Component.translatable(spec.nameKey())).withStyle(ChatFormatting.GOLD);
            case DUPLICATE -> Component.translatable("msg.albionmastery.spec_duplicate",
                            Component.translatable(spec.nameKey()))
                    .withStyle(ChatFormatting.RED);
            case CONFLICT -> Component.translatable("msg.albionmastery.spec_conflict",
                            Component.translatable(spec.nameKey()),
                            SpecTerms.of(spec.sourceId(), "group"),
                            Component.translatable(spec.familyKey()))
                    .withStyle(ChatFormatting.RED);
            case DISABLED -> Component.translatable("msg.albionmastery.spec_disabled")
                    .withStyle(ChatFormatting.RED);
            case LOCKED -> Component.translatable("msg.albionmastery.spec_locked",
                            SpecTerms.slot(spec.sourceId(), slot))
                    .withStyle(ChatFormatting.RED);
            case COOLDOWN -> Component.translatable("msg.albionmastery.spec_cooldown",
                            SpecTerms.of(spec.sourceId(), "spec"),
                            // 和判定同一个口径：两个键取大，否则拒绝理由来自类型键时会写成「还需 0 分钟」
                            formatDuration(SpecializationManager.remainingSwitchCooldown(
                                    player, typeKey, weaponKey, slot, MasteryConfig.serverSnapshot())))
                    .withStyle(ChatFormatting.RED);
            case NOT_LEVELED -> Component.translatable(
                            snapshotRules().isBreakthroughSlot(slot)
                                    ? "msg.albionmastery.spec_not_broken" : "msg.albionmastery.spec_not_leveled",
                            Component.translatable(spec.nameKey()), SpecTerms.slot(spec.sourceId(), slot))
                    .withStyle(ChatFormatting.RED);
            case INVALID, UNCHANGED, NO_POINTS, MAXED, NEED_NORMAL_MAX -> null;
        };
    }

    private static com.flameforge.albionmastery.config.SpecRules snapshotRules() {
        return MasteryConfig.serverSnapshot().specRules;
    }

    // 单位走语言文件，不写死中文：英文客户端读到一句中英混排的话会很怪。
    static Component formatDuration(long seconds) {
        long minutes = (seconds + 59L) / 60L;
        if (minutes < 60L) {
            return Component.translatable("msg.albionmastery.duration_minutes", minutes);
        }
        return Component.translatable("msg.albionmastery.duration_hours",
                minutes / 60L, minutes % 60L);
    }

    @Override
    public CustomPacketPayload.Type<C2SSelectSpecializationPacket> type() {
        return TYPE;
    }
}
