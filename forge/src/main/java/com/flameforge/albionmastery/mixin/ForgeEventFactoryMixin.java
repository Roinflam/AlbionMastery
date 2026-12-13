package com.flameforge.albionmastery.mixin;

import com.flameforge.albionmastery.mastery.MasteryExperienceHook;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.ForgeEventFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// 注入 getExperienceDrop 的返回处才拿得到最终值：只靠 LivingExperienceDropEvent 的 LOWEST 监听不行，别的模组也用 LOWEST 时同桶按注册顺序执行，读到的不保证是最终值
// require = 0：Forge 改了签名时注入失败不致命，退回 KillRewardHandler 里那条 LOWEST 监听的兜底；目标是 Forge 自己的类，不参与 SRG 映射，remap = false
@Mixin(value = ForgeEventFactory.class, remap = false)
public abstract class ForgeEventFactoryMixin {

    @Inject(method = "getExperienceDrop", at = @At("RETURN"), require = 0)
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
