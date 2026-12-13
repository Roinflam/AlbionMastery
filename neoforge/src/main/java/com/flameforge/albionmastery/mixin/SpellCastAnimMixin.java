package com.flameforge.albionmastery.mixin;

import com.flameforge.albionmastery.client.CastSpeedSync;
import com.flameforge.albionmastery.client.PlayerAnimSpeed;
import com.flameforge.albionmastery.mastery.spec.SpecVisualAttributes;
import com.flameforge.albionmastery.mastery.spec.SpecializationEffects;
import com.flameforge.albionmastery.weapon.compat.IronsSpellsSupport;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.api.spells.SpellAnimations;
import io.redspace.ironsspellbooks.player.ClientSpellCastHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

import javax.annotation.Nullable;

// 施法前摇是固定长度的关键帧动作，和吟唱时间没绑定：吟唱压短了，动作抬到一半法术就放出去，看着像被打断；加长了又干等，所以动作跟着吟唱一起快慢；瞬发和持续引导不动，它们的施法时间本来就没改
// 倍速：自己施法当场按特化算，别人施法读会同步的属性（客户端没有别人的专精数据）；目标是铁魔法的类，remap = false，铁魔法或 Player Animator 没装时整个 Mixin 不应用
@Mixin(value = ClientSpellCastHelper.class, remap = false)
public abstract class SpellCastAnimMixin {

    @Inject(method = "handleClientBoundOnCastStarted(Ljava/util/UUID;Ljava/lang/String;I)V", at = @At("RETURN"),
            require = 0, expect = 1)
    private static void albionmastery$castSpeed(UUID castingEntityId, String spellId, int spellLevel,
                                                CallbackInfo ci) {
        AbstractClientPlayer player = albionmastery$playerOf(castingEntityId);
        if (player == null) {
            return;
        }
        PlayerAnimSpeed.apply(player, SpellAnimations.ANIMATION_RESOURCE,
                albionmastery$speedOf(player, spellId));
        // 「开始吟唱」的包比属性更新包先到（属性是每 tick 由实体追踪器批量发的），这一帧读到的还是上次的倍速，所以接下来几 tick 再按属性重挂
        // 自己施法同理：补放那一次的系数只有服务端知道，也得等属性到
        CastSpeedSync.schedule(player, SpellAnimations.ANIMATION_RESOURCE);
    }

    // 恢复原速，免得下一段动作跟着上一次的倍速播
    @Inject(method = "handleClientBoundOnCastFinished(Ljava/util/UUID;Ljava/lang/String;Z)V", at = @At("RETURN"),
            require = 0, expect = 1)
    private static void albionmastery$castDone(UUID castingEntityId, String spellId, boolean cancelled,
                                               CallbackInfo ci) {
        CastSpeedSync.cancel(castingEntityId);
        AbstractClientPlayer player = albionmastery$playerOf(castingEntityId);
        if (player != null) {
            PlayerAnimSpeed.apply(player, SpellAnimations.ANIMATION_RESOURCE, 1.0D);
        }
    }

    @Nullable
    private static AbstractClientPlayer albionmastery$playerOf(UUID id) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || id == null) {
            return null;
        }
        Player player = minecraft.level.getPlayerByUUID(id);
        return player instanceof AbstractClientPlayer client ? client : null;
    }

    private static double albionmastery$speedOf(AbstractClientPlayer player, String spellId) {
        ResourceLocation id = ResourceLocation.tryParse(spellId);
        AbstractSpell spell = id == null ? null : SpellRegistry.getSpell(id);
        if (spell == null || spell.getCastType() != CastType.LONG) {
            return 1.0D;
        }
        if (player == Minecraft.getInstance().player) {
            // 自己的数据本机就有，当场算，不用等属性同步
            double factor = SpecializationEffects.forWeapon(player, IronsSpellsSupport.ofSpell(spell)).castTime();
            return factor > 0.0D && Double.isFinite(factor) ? 1.0D / factor : 1.0D;
        }
        return SpecVisualAttributes.of(player, SpecVisualAttributes.CAST_SPEED);
    }
}
