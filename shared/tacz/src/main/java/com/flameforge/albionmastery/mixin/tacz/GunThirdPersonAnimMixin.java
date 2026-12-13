package com.flameforge.albionmastery.mixin.tacz;

import com.flameforge.albionmastery.client.PlayerAnimSpeed;
import com.flameforge.albionmastery.client.ReloadAnimSync;
import com.flameforge.albionmastery.mastery.spec.SpecVisualAttributes;
import com.tacz.guns.client.resource.GunDisplayInstance;
import com.tacz.guns.compat.playeranimator.PlayerAnimatorCompat;
import com.tacz.guns.compat.playeranimator.animation.AnimationManager;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Locale;
import org.spongepowered.asm.mixin.Unique;

// 第三人称上半身动作是 Player Animator 的关键帧动画，长度写死在动画文件里，换弹特化压了时间，别人看到的还是原速；自己切第三人称同样（这套动作对本人和旁人是同一份）
// 开火动作不动：射速本来就可能比开火动作短，原版 TACZ 装射速配件也是这样；倍率取自会同步的属性，看谁就是谁的倍率；TACZ 或 Player Animator 没装时整个 Mixin 不应用
@Mixin(value = AnimationManager.class)
public abstract class GunThirdPersonAnimMixin {

    private static final String ALBIONMASTERY$PLAY_ONCE = "playOnceAnimation(Lnet/minecraft/client/player/AbstractClientPlayer;"
            + "Lcom/tacz/guns/client/resource/GunDisplayInstance;Lnet/minecraft/resources/ResourceLocation;"
            + "Ljava/lang/String;)V";

    // TACZ 待会儿会不会真的把动作换掉；只在渲染线程上用，不需要线程安全
    @Unique
    private static boolean albionmastery$layerWasIdle;

    // TACZ 自己的条件是这一层没有动作在播，不满足就放弃换动作；不先看一眼的话，它没换我们却照样改速度，正在播的另一段动作会被改快改慢
    @Inject(method = ALBIONMASTERY$PLAY_ONCE, at = @At("HEAD"), require = 0, expect = 1)
    private static void albionmastery$checkLayer(AbstractClientPlayer player, GunDisplayInstance display,
                                                 ResourceLocation animationId, String name, CallbackInfo ci) {
        albionmastery$layerWasIdle = PlayerAnimSpeed.isIdle(player, PlayerAnimatorCompat.ONCE_UPPER_ANIMATION);
    }

    @Inject(method = ALBIONMASTERY$PLAY_ONCE, at = @At("RETURN"), require = 0, expect = 3)
    private static void albionmastery$speed(AbstractClientPlayer player, GunDisplayInstance display,
                                            ResourceLocation animationId, String name, CallbackInfo ci) {
        if (!albionmastery$layerWasIdle) {
            return;
        }
        String clip = name == null ? "" : name.toLowerCase(Locale.ROOT);
        boolean reload = clip.contains("reload");
        // 先按我们自己这一份倍率估一个：别的模组也在改换弹速度时它不准，但总比按 1 倍强
        double speed = reload
                ? SpecVisualAttributes.of(player, SpecVisualAttributes.RELOAD_SPEED) : 1.0D;
        PlayerAnimSpeed.apply(player, PlayerAnimatorCompat.ONCE_UPPER_ANIMATION, speed);
        if (reload) {
            // 几 tick 后换成实际量到的倍速：换弹快慢是各模组相乘的结果，只按自己那一份播，别人看到的动作会和实际对不上
            ReloadAnimSync.schedule(player, PlayerAnimatorCompat.ONCE_UPPER_ANIMATION);
        } else {
            ReloadAnimSync.cancel(player);
        }
    }
}
