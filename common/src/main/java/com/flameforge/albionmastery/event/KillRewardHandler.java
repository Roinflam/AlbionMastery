package com.flameforge.albionmastery.event;

import com.flameforge.albionmastery.mastery.MasteryExperienceHook;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import javax.annotation.Nullable;
// LOWEST 只是个优先级桶，同桶内按注册顺序执行，别的模组也用 LOWEST 时先后不确定，读到的值不保证是最终值；
// 所以只暂存结果，交给 EventHooksMixin 用最终值覆盖，Mixin 没生效时暂存项在 tick 末尾兜底发放（见 MasteryExperienceHook）。
public final class KillRewardHandler {

    private KillRewardHandler() {
    }

    public static void onExperienceDrop(LivingEntity entity, @Nullable Player attacker, int originalExperience, int droppedExperience) {
        if (!MasteryExperienceHook.isEligibleKill(entity, attacker)
                || !(attacker instanceof ServerPlayer player)) {
            return;
        }
        // NPC 走死亡事件按固定值给，这里不重复
        if (MasteryExperienceHook.isCustomNpc(entity)) {
            return;
        }
        int dropped = Math.max(0, droppedExperience);
        MasteryExperienceHook.record(entity.getId(), player,
                Math.max(0, originalExperience), dropped);
    }

    // NPC 大多不掉原版经验，掉落经验那条路不触发，所以单独挂死亡事件；
    // 击杀者和别处一样看伤害源的 getEntity()，子弹、法术都追得到玩家
    public static void onNpcDeath(LivingEntity entity, DamageSource source) {
        if (!MasteryExperienceHook.isCustomNpc(entity)) {
            return;
        }
        if (!(source.getEntity() instanceof ServerPlayer player)
                || !MasteryExperienceHook.isEligibleKill(entity, player)) {
            return;
        }
        MasteryExperienceHook.awardNpcKill(player, entity);
    }
}
