package com.flameforge.albionmastery.mixin;

import com.flameforge.albionmastery.config.SpecializationValues;
import com.flameforge.albionmastery.mastery.spec.SpecializationEffects;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import me.xjqsh.lrtactical.capability.CombatProperties;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

// 攻击间隔（getAttackCoolDown）和出手延迟（getAttackDelay）要按同一个倍率缩放：只改间隔的话，疾风特化压到 0.6 倍后可能间隔比延迟还短，上一刀判定没落地下一刀已能出手，动画和判定脱节
// 武器接口上这两个方法拿不到玩家（getAttackCoolDown 连参数里都没有），特化又是按玩家算的，所以挑调用点下手：CombatProperties 自带的 entity 字段就是持有者
// 调用点的 owner 必须写 IMeleeWeapon：preAttack 里是用 IMeleeWeapon 类型的变量调的，字节码里 invokeinterface 的 owner 就是它；Mixin 按 owner 精确匹配，写成 ICustomItem 一个调用点都对不上，加上 require = 0，攻速特化就悄无声息地不生效（lrtactical 0.4.1 实测）
// 目标是第三方类，不参与 SRG 映射，remap = false；注入不上只是攻速特化不生效，require = 0 让模组照常启动
@Mixin(value = CombatProperties.class, remap = false)
public abstract class MeleeAttackSpeedMixin {

    @Shadow
    @Final
    private Player entity;

    @ModifyExpressionValue(
            method = "preAttack(Lme/xjqsh/lrtactical/api/melee/MeleeAction;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;)Z",
            at = {
                    // 0.2.4、0.3.0
                    @At(value = "INVOKE", target = "Lme/xjqsh/lrtactical/api/item/IMeleeWeapon;getAttackCoolDown"
                            + "(Lnet/minecraft/world/item/ItemStack;Lme/xjqsh/lrtactical/api/melee/MeleeAction;)I"),
                    // 0.4 起多一个连段序号
                    @At(value = "INVOKE", target = "Lme/xjqsh/lrtactical/api/item/IMeleeWeapon;getAttackCoolDown"
                            + "(Lnet/minecraft/world/item/ItemStack;Lme/xjqsh/lrtactical/api/melee/MeleeAction;I)I")
            },
            require = 0
    )
    private int albionmastery$scaleCoolDown(int original) {
        return scale(original);
    }

    @ModifyExpressionValue(
            method = "preAttack(Lme/xjqsh/lrtactical/api/melee/MeleeAction;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;)Z",
            at = {
                    @At(value = "INVOKE", target = "Lme/xjqsh/lrtactical/api/item/IMeleeWeapon;getAttackDelay"
                            + "(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;"
                            + "Lme/xjqsh/lrtactical/api/melee/MeleeAction;)I"),
                    @At(value = "INVOKE", target = "Lme/xjqsh/lrtactical/api/item/IMeleeWeapon;getAttackDelay"
                            + "(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;"
                            + "Lme/xjqsh/lrtactical/api/melee/MeleeAction;I)I")
            },
            require = 0
    )
    private int albionmastery$scaleDelay(int original) {
        return scale(original);
    }

    // 有些刀的配置里带一段向前的突进，按原本的 tick 偏移触发；挥砍变快了突进还在老位置，就会出现「刀已经收了人才冲出去」
    @ModifyExpressionValue(
            method = "preAttack(Lme/xjqsh/lrtactical/api/melee/MeleeAction;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;)Z",
            at = @At(value = "INVOKE",
                    target = "Lme/xjqsh/lrtactical/item/melee/CombatData$MeleeMovement;getDelay()I"),
            require = 0
    )
    private int albionmastery$scaleMoveDelay(int original) {
        return scale(original);
    }

    private int scale(int original) {
        // 用主手那把：preAttack 本身不带物品，而近战一定是主手挥出去的
        SpecializationValues values = SpecializationEffects.forStack(
                this.entity, this.entity.getMainHandItem());
        // 原来就是 0（出手即判定、没有冷却）的不去动：强行改成 1 反而把立即命中推迟了一 tick
        if (values.attackInterval() == 1.0D || original <= 0) {
            return original;
        }
        // 整数 tick 按倍率的方向取整：变快往下取、变慢往上取。四舍五入的话 0.95 倍在 10 tick 上是 9.5，
        // 又回到 10，等于没效果。至少留 1 tick：0 会让「冷却结束了吗」永远为真，等于无限连击
        double scaled = original * values.attackInterval();
        int rounded = values.attackInterval() < 1.0D ? (int) Math.floor(scaled) : (int) Math.ceil(scaled);
        return Math.max(1, rounded);
    }
}
