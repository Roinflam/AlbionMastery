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

// 每个玩家每一层只挂一个 SpeedModifier，之后只改倍速：修饰符会累乘，挂两个 1.25 就成了 1.56
// 倍速取自会同步的 SpecVisualAttributes 属性：客户端只有自己的专精数据，别人的倍率只能由服务端广播
public final class PlayerAnimSpeed {

    private static final double MIN_SPEED = 0.25D;

    private static final double MAX_SPEED = 4.0D;

    // 值用弱引用：修饰符自己记着所属的层（AbstractModifier.host），强引用会让值吊着键，弱键表清不掉，玩家进进出出越攒越多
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
            // 原速不往层上挂：绝大多数玩家没有这类特化，白挂一个修饰符不划算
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
