package com.flameforge.albionmastery.mixin;

import com.flameforge.albionmastery.config.SpecializationValues;
import com.flameforge.albionmastery.mastery.spec.SpecializationEffects;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import me.xjqsh.lrtactical.capability.CombatProperties;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

// preAttack 向武器要攻击间隔（getAttackCoolDown）和出手延迟（getAttackDelay），两个要按同一个倍率缩放：只改间隔的话，间隔可能比延迟还短，上一刀的判定还没落地下一刀已经能出手，动画和判定脱节
// 这两个方法拿不到玩家（getAttackCoolDown 连参数都没有），只能在调用点改，玩家取 CombatProperties 自带的 entity 字段
// 调用点的 owner 必须写 IMeleeWeapon：preAttack 是通过 IMeleeWeapon 类型的变量调的，字节码里 invokeinterface 的 owner 就是它，Mixin 按 owner 精确匹配，写成 ICustomItem 一个都对不上，加上 require = 0 就是攻速特化悄无声息地不生效
// method 必须写全描述符：0.4.3 的 preAttack 有两个重载，3 参版只转调 4 参版，只写方法名会选中 3 参版、一个都打不上；三处调用各一次，expect = 1；注入不上用 require = 0 让模组照常启动
@Mixin(CombatProperties.class)
public abstract class MeleeAttackSpeedMixin {

    private static final String ALBIONMASTERY$PRE_ATTACK = "preAttack(Lme/xjqsh/lrtactical/api/melee/MeleeAction;I"
            + "Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;)Z";

    // 0.4.4 去掉了带连段序号的重载，逻辑挪进三参的 preAttack
    private static final String ALBIONMASTERY$PRE_ATTACK_044 = "preAttack(Lme/xjqsh/lrtactical/api/melee/MeleeAction;"
            + "Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;)Z";

    @Shadow
    @Final
    private Player entity;

    @ModifyExpressionValue(
            method = {ALBIONMASTERY$PRE_ATTACK, ALBIONMASTERY$PRE_ATTACK_044},
            at = @At(
                    value = "INVOKE",
                    target = "Lme/xjqsh/lrtactical/api/item/IMeleeWeapon;getAttackCoolDown"
                            + "(Lnet/minecraft/world/item/ItemStack;Lme/xjqsh/lrtactical/api/melee/MeleeAction;I)I"
            ),
            require = 0,
            expect = 1
    )
    private int albionmastery$scaleCoolDown(int original) {
        return scale(original);
    }

    @ModifyExpressionValue(
            method = {ALBIONMASTERY$PRE_ATTACK, ALBIONMASTERY$PRE_ATTACK_044},
            at = @At(
                    value = "INVOKE",
                    target = "Lme/xjqsh/lrtactical/api/item/IMeleeWeapon;getAttackDelay"
                            + "(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;"
                            + "Lme/xjqsh/lrtactical/api/melee/MeleeAction;I)I"
            ),
            require = 0,
            expect = 1
    )
    private int albionmastery$scaleDelay(int original) {
        return scale(original);
    }

    // 有些刀的配置里带一段向前的突进，按原本的 tick 偏移触发；挥砍变快了突进还在老位置，就会出现「刀已经收了人才冲出去」
    @ModifyExpressionValue(
            method = {ALBIONMASTERY$PRE_ATTACK, ALBIONMASTERY$PRE_ATTACK_044},
            at = @At(value = "INVOKE",
                    target = "Lme/xjqsh/lrtactical/item/melee/CombatData$MeleeMovement;getDelay()I"),
            require = 0,
            expect = 1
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
