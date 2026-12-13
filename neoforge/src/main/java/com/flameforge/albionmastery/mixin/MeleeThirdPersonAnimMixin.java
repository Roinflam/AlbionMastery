package com.flameforge.albionmastery.mixin;

import com.flameforge.albionmastery.client.PlayerAnimSpeed;
import com.flameforge.albionmastery.mastery.spec.SpecVisualAttributes;
import me.xjqsh.lrtactical.compat.player_animator.PlayerAnimatorIntegration;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 近战附属的第三人称挥砍是 Player Animator 的关键帧动作、长度写死，攻速特化压了出手间隔，别人看到的还是原速，所以按倍速播；待机动作要恢复原速：倍速修饰符挂在整层上，挥砍完不还原的话站着的姿势也会跟着变速
// lrtactical 0.4.3 和 0.4.4 的方法描述符不同，两种都列上；每个方法只注一个 RETURN 处理器（多个返回点都调到它），expect = 1
@Mixin(PlayerAnimatorIntegration.class)
public abstract class MeleeThirdPersonAnimMixin {

    // 动画层的枚举 0.4.3 在 ThirdPersonAnimationConfig 里，0.4.4 挪回 PlayerAnimatorIntegration；
    // 编译用的是 0.4.3，处理器按 Object 接，靠枚举名分层
    @Unique
    private static final ResourceLocation ALBIONMASTERY$ROTATION_LAYER =
            ResourceLocation.fromNamespaceAndPath("lrtactical", "rotation");

    private static final String ALBIONMASTERY$DESC_043 = "(Lnet/minecraft/client/player/AbstractClientPlayer;"
            + "Lnet/minecraft/resources/ResourceLocation;Ljava/lang/String;"
            + "Lme/xjqsh/lrtactical/compat/player_animator/ThirdPersonAnimationConfig$AnimationLayer;I)V";
    private static final String ALBIONMASTERY$DESC_044 = "(Lnet/minecraft/client/player/AbstractClientPlayer;"
            + "Lnet/minecraft/resources/ResourceLocation;Ljava/lang/String;"
            + "Lme/xjqsh/lrtactical/compat/player_animator/PlayerAnimatorIntegration$AnimationLayer;I)V";

    @Inject(method = {"playAttackAnimation" + ALBIONMASTERY$DESC_043, "playAttackAnimation" + ALBIONMASTERY$DESC_044},
            at = @At("RETURN"), require = 0, expect = 1)
    private static void albionmastery$attackSpeed(AbstractClientPlayer player, ResourceLocation animationId,
                                                  String name,
                                                  @Coerce Object layer,
                                                  int priority, CallbackInfo ci) {
        PlayerAnimSpeed.apply(player, albionmastery$layerId(layer),
                SpecVisualAttributes.of(player, SpecVisualAttributes.MELEE_SPEED));
    }

    @Inject(method = {"playIdleAnimation" + ALBIONMASTERY$DESC_043, "playIdleAnimation" + ALBIONMASTERY$DESC_044},
            at = @At("RETURN"), require = 0, expect = 1)
    private static void albionmastery$idleSpeed(AbstractClientPlayer player, ResourceLocation animationId,
                                                String name,
                                                @Coerce Object layer,
                                                int priority, CallbackInfo ci) {
        PlayerAnimSpeed.apply(player, albionmastery$layerId(layer), 1.0D);
    }

    // 枚举里的 ID 字段是私有的，但这三个 ID 本身是公开常量，按枚举值对过去
    @Unique
    private static ResourceLocation albionmastery$layerId(Object layer) {
        String name = layer instanceof Enum<?> value ? value.name() : "";
        if ("LOWER".equals(name)) {
            return PlayerAnimatorIntegration.LOWER_LAYER;
        }
        if ("ROTATION".equals(name)) {
            // 这个常量 0.4.3 叫 ROTATION_LAYER、0.4.4 叫 ROTATION_ANIMATION，值都是 lrtactical:rotation
            return ALBIONMASTERY$ROTATION_LAYER;
        }
        return PlayerAnimatorIntegration.UPPER_LAYER;
    }
}
