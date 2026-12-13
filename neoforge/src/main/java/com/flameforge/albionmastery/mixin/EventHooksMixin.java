package com.flameforge.albionmastery.mixin;

import com.flameforge.albionmastery.mastery.MasteryExperienceHook;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.EventHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// 注入在 getExperienceDrop 的返回处：所有监听器（经验倍率、掠夺扩展、自定义怪物）都改完了，拿到的是真正会落地的数；只读不写
// 不能只靠监听事件：LOWEST 只是优先级桶，同桶按注册顺序执行，别的模组也用 LOWEST 时先后不定，读到的不保证是最终值
// 方法里两个 return（事件被取消返回 0，否则返回事件里的数），一次调用只走其中一个，命中数正好是 2；目标版本固定，注入失败要开发时就报出来，所以不写 require = 0，多打上会把一次击杀的经验发两遍，上限也卡在 2
@Mixin(EventHooks.class)
public abstract class EventHooksMixin {

    @Inject(method = "getExperienceDrop(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/player/Player;I)I",
            at = @At("RETURN"), expect = 2, allow = 2)
    private static void albionmastery$captureFinalExperience(LivingEntity entity, Player attackingPlayer,
                                                             int experience,
                                                             CallbackInfoReturnable<Integer> callback) {
        if (attackingPlayer == null || entity == null || MasteryExperienceHook.isCustomNpc(entity)
                || !MasteryExperienceHook.isEligibleKill(entity, attackingPlayer)) {
            return;
        }
        // 第三个参数是进事件之前的原版数值，返回值是所有模组改完之后实际要掉的数，两个都传下去按配置挑
        MasteryExperienceHook.commitFinal(entity.getId(), attackingPlayer, experience, callback.getReturnValueI());
    }
}
