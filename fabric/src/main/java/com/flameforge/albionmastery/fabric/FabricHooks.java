package com.flameforge.albionmastery.fabric;

import com.flameforge.albionmastery.entry.AmEntry;
import com.flameforge.albionmastery.mastery.MasteryExperienceHook;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import javax.annotation.Nullable;

/**
 * 原版注入点到 {@link AmEntry} 的转调，生物和玩家两处注入共用。
 * 每处的位置都对齐 Forge 1.20.1 打补丁发事件的那一行。
 */
public final class FabricHooks {

    private FabricHooks() {
    }

    /**
     * {@code actuallyHurt} 第一行、无敌判断之内，对应 Forge 的 {@code LivingHurtEvent}。
     *
     * @return 新的伤害值；返回 {@code null} 表示这一下到此为止（结果不到 0，Forge 同样直接返回）
     */
    @Nullable
    public static Float onHurt(LivingEntity victim, DamageSource source, float amount) {
        if (victim.isInvulnerableTo(source)) {
            return amount;
        }
        float result = AmEntry.onHurt(victim, source, amount);
        return result <= 0.0F ? null : result;
    }

    /**
     * 掉经验球那一下的数。Forge 上分两步：事件里暂存，事件发完后由 {@code ForgeEventFactoryMixin} 拿最终值结算；
     * 这里没有事件，两步在同一处先后调，结算前的判断和那个 Mixin 一样。
     */
    public static void onXpDrop(LivingEntity victim, @Nullable Player killer, int experience) {
        AmEntry.onXpDrop(victim, killer, experience, experience);
        if (killer == null || MasteryExperienceHook.isCustomNpc(victim)
                || !MasteryExperienceHook.isEligibleKill(victim, killer)) {
            return;
        }
        MasteryExperienceHook.commitFinal(victim.getId(), killer, experience, experience);
    }

    /** {@code die} 第一行；Forge 的死亡事件也在「已经死了」的判断和掉落之前发。 */
    public static void onDeath(LivingEntity victim, DamageSource source) {
        AmEntry.onDeath(victim, source);
        AmEntry.onDeathFinal(victim, source);
    }
}
