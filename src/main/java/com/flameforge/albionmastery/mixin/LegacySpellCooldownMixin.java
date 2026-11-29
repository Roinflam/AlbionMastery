package com.flameforge.albionmastery.mixin;

import com.flameforge.albionmastery.event.SpellCombatHandler;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.capabilities.magic.MagicManager;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 铁魔法 3.14.2 之前没有冷却事件，冷却特化和补放跳冷却改在 {@code MagicManager.addCooldown} 里做。
 *
 * <p>只在旧版档放行（见 {@code IronsRules}），新版走 {@code SpellCooldownHandler}，两条路同时开会乘两次。
 * 改的是 getEffectiveSpellCooldown 的返回值而不是 PlayerCooldowns.addCooldown 的参数：
 * 旧版随后发给客户端的同步包用的也是这个局部变量，只改参数的话客户端冷却条对不上。
 * 补放跳冷却在方法开头整个取消，连同步包一起不发。
 */
@Mixin(value = MagicManager.class, remap = false)
public abstract class LegacySpellCooldownMixin {

    @Inject(method = "addCooldown(Lnet/minecraft/server/level/ServerPlayer;Lio/redspace/ironsspellbooks/api/spells/AbstractSpell;"
            + "Lio/redspace/ironsspellbooks/api/spells/CastSource;)V",
            at = @At("HEAD"), cancellable = true, require = 0, expect = 1)
    private void albionmastery$skipEchoCooldown(ServerPlayer player, AbstractSpell spell, CastSource source,
                                                CallbackInfo ci) {
        if (SpellCombatHandler.consumeEchoCooldown(player, spell, source)) {
            ci.cancel();
        }
    }

    @ModifyExpressionValue(
            method = "addCooldown(Lnet/minecraft/server/level/ServerPlayer;Lio/redspace/ironsspellbooks/api/spells/AbstractSpell;"
                    + "Lio/redspace/ironsspellbooks/api/spells/CastSource;)V",
            at = @At(value = "INVOKE", target = "Lio/redspace/ironsspellbooks/capabilities/magic/MagicManager;getEffectiveSpellCooldown("
                    + "Lio/redspace/ironsspellbooks/api/spells/AbstractSpell;Lnet/minecraft/world/entity/player/Player;"
                    + "Lio/redspace/ironsspellbooks/api/spells/CastSource;)I"),
            require = 0, expect = 1
    )
    private int albionmastery$scaleCooldown(int original, ServerPlayer player, AbstractSpell spell, CastSource source) {
        return SpellCombatHandler.cooldownFor(player, spell, original);
    }
}
