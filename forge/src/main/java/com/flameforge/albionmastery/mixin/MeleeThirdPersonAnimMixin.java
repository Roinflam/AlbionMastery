package com.flameforge.albionmastery.mixin;

import com.flameforge.albionmastery.client.PlayerAnimSpeed;
import com.flameforge.albionmastery.mastery.spec.SpecVisualAttributes;
import me.xjqsh.lrtactical.compat.player_animator.PlayerAnimatorIntegration;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 近战附属的第三人称挥砍是 Player Animator 的关键帧动作、长度写死，攻速特化压了出手间隔，别人看到的还是原速；第一人称由 ObjectAnimationRunnerMixin 管
// 待机动作恢复原速：倍速修饰符挂在整层上，挥砍完不还原，站着不动的姿势也会跟着变速；目标是近战附属的类，remap = false，它或 Player Animator 没装时整个 Mixin 不应用
@Mixin(value = PlayerAnimatorIntegration.class, remap = false)
public abstract class MeleeThirdPersonAnimMixin {

    @Unique
    private static final String ALBIONMASTERY$PLAY_DESC = "(Lnet/minecraft/client/player/AbstractClientPlayer;"
            + "Lnet/minecraft/resources/ResourceLocation;Ljava/lang/String;"
            + "Lme/xjqsh/lrtactical/compat/player_animator/PlayerAnimatorIntegration$AnimationLayer;I)V";

    @Inject(method = "playAttackAnimation" + ALBIONMASTERY$PLAY_DESC, at = @At("RETURN"), require = 0)
    private static void albionmastery$attackSpeed(AbstractClientPlayer player, ResourceLocation animationId,
                                                  String name,
                                                  PlayerAnimatorIntegration.AnimationLayer layer,
                                                  int priority, CallbackInfo ci) {
        PlayerAnimSpeed.apply(player, albionmastery$layerId(layer),
                SpecVisualAttributes.of(player, SpecVisualAttributes.MELEE_SPEED));
    }

    @Inject(method = "playIdleAnimation" + ALBIONMASTERY$PLAY_DESC, at = @At("RETURN"), require = 0)
    private static void albionmastery$idleSpeed(AbstractClientPlayer player, ResourceLocation animationId,
                                                String name,
                                                PlayerAnimatorIntegration.AnimationLayer layer,
                                                int priority, CallbackInfo ci) {
        PlayerAnimSpeed.apply(player, albionmastery$layerId(layer), 1.0D);
    }

    // 枚举里的 ID 字段是私有的，但这三个 ID 本身是公开常量，按枚举值对过去
    private static ResourceLocation albionmastery$layerId(PlayerAnimatorIntegration.AnimationLayer layer) {
        if (layer == PlayerAnimatorIntegration.AnimationLayer.LOWER) {
            return PlayerAnimatorIntegration.LOWER_LAYER;
        }
        if (layer == PlayerAnimatorIntegration.AnimationLayer.ROTATION) {
            return PlayerAnimatorIntegration.ROTATION_ANIMATION;
        }
        return PlayerAnimatorIntegration.UPPER_LAYER;
    }
}
