package com.flameforge.albionmastery.mixin.spellengine;

import com.flameforge.albionmastery.compat.spellengine.SpellEngineFrames;
import com.flameforge.albionmastery.compat.spellengine.SpellEngineSupport;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.spell_engine.internals.delivery.melee.Melee;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 近战投递的技能（致死打击这类）不经 SpellImpacts 的 hurt，而是临时加攻击力修饰后对每个目标调一次原版 attack，
 * 伤害源是普通的玩家攻击。不在这里记下现场，这一下会被当成手上那把剑的挥砍。
 */
@Mixin(Melee.class)
public abstract class SpellMeleeMixin {

    @WrapOperation(
            method = "performAttackAgainstTargets",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerPlayer;attack(Lnet/minecraft/world/entity/Entity;)V"),
            require = 0)
    private static void albionmastery$skillAttack(ServerPlayer player, Entity target, Operation<Void> original) {
        SpellEngineFrames.Frame frame = SpellEngineSupport.beginMelee(player, target);
        try {
            original.call(player, target);
        } finally {
            if (frame != null) {
                SpellEngineFrames.pop(frame);
            }
        }
    }
}
