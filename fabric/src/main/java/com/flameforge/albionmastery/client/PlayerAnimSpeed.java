package com.flameforge.albionmastery.client;

import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.api.layered.ModifierLayer;
import dev.kosmx.playerAnim.api.layered.modifier.SpeedModifier;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.Map;
import java.util.WeakHashMap;
import java.lang.ref.WeakReference;

// 别人的第三人称动画也要跟着特化的倍率变速，否则他已经能开枪了，你看到的还是原速的插弹匣；倍率只能由服务端属性同步过来
// Player Animator 的 SpeedModifier 会累乘，所以每个玩家每一层只挂一个，之后只改里面的倍速
public final class PlayerAnimSpeed {

    private static final double MIN_SPEED = 0.25D;

    private static final double MAX_SPEED = 4.0D;

    // 值用弱引用：修饰符挂上去后自己也记着所属的层，存强引用就成了值吊着键，弱键表永远清不掉这一项
    // 层自己的修饰符列表会拿住它，不会被提前回收
    private static final Map<ModifierLayer<?>, WeakReference<SpeedModifier>> MODIFIERS = new WeakHashMap<>();

    private PlayerAnimSpeed() {
    }

    public static boolean isIdle(AbstractClientPlayer player, ResourceLocation layerId) {
        if (player == null || layerId == null) {
            return false;
        }
        IAnimation animation = PlayerAnimationAccess.getPlayerAssociatedData(player).get(layerId);
        if (!(animation instanceof ModifierLayer<?> layer)) {
            return false;
        }
        IAnimation playing = layer.getAnimation();
        return playing == null || !playing.isActive();
    }

    public static void apply(AbstractClientPlayer player, ResourceLocation layerId, double speed) {
        if (player == null || layerId == null) {
            return;
        }
        double wanted = Double.isFinite(speed) && speed > 0.0D ? Mth.clamp(speed, MIN_SPEED, MAX_SPEED) : 1.0D;
        IAnimation animation = PlayerAnimationAccess.getPlayerAssociatedData(player).get(layerId);
        if (!(animation instanceof ModifierLayer<?> layer)) {
            return;
        }
        WeakReference<SpeedModifier> known = MODIFIERS.get(layer);
        SpeedModifier modifier = known == null ? null : known.get();
        if (modifier == null) {
            // 原速就别往层上挂东西了：绝大多数玩家没有这类特化，白挂一个修饰符不划算
            if (wanted == 1.0D) {
                return;
            }
            modifier = new SpeedModifier((float) wanted);
            layer.addModifierLast(modifier);
            MODIFIERS.put(layer, new WeakReference<>(modifier));
            return;
        }
        modifier.speed = (float) wanted;
    }
}
