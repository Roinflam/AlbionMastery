package com.flameforge.albionmastery.mixin;

import com.flameforge.albionmastery.weapon.compat.AddonSpellTooltip;
import com.flameforge.albionmastery.weapon.compat.IronsSpellsSupport;
import java.util.List;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.LivingEntity;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.SpellData;
import io.redspace.ironsspellbooks.util.TooltipsUtils;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

/**
 * 法术书、卷轴提示里的法力消耗、冷却秒数和附属法术的伤害按实际值显示。
 */
@Mixin(value = TooltipsUtils.class, remap = false)
public abstract class TooltipsManaMixin {

    private static final String ACTIVE = "formatActiveSpellTooltip(Lnet/minecraft/world/item/ItemStack;"
            + "Lio/redspace/ironsspellbooks/api/spells/SpellData;Lio/redspace/ironsspellbooks/api/spells/CastSource;"
            + "Lnet/minecraft/client/player/LocalPlayer;)Ljava/util/List;";
    private static final String SCROLL = "formatScrollTooltip(Lnet/minecraft/world/item/ItemStack;"
            + "Lnet/minecraft/world/entity/player/Player;)Ljava/util/List;";
    // 3.4.0.x 的第二个参数是 LocalPlayer，处理器里那个参数用 @Coerce 按 Player 接
    private static final String SCROLL_LEGACY = "formatScrollTooltip(Lnet/minecraft/world/item/ItemStack;"
            + "Lnet/minecraft/client/player/LocalPlayer;)Ljava/util/List;";

    @WrapOperation(
            method = ACTIVE,
            at = @At(value = "INVOKE", target = "Lio/redspace/ironsspellbooks/api/spells/AbstractSpell;getManaCost(I)I"),
            require = 0, expect = 1
    )
    private static int albionmastery$activeSpellCost(AbstractSpell spell, int level, Operation<Integer> original,
                                                     ItemStack stack, SpellData spellData, CastSource castSource,
                                                     LocalPlayer player) {
        return IronsSpellsSupport.effectiveManaCost(player, spell, original.call(spell, level));
    }

    /**
     * 法术书提示里的冷却。
     *
     * @param spell       法术
     * @param player      玩家
     * @param source      施法来源
     * @param original    原方法
     * @param stack       物品
     * @param spellData   法术数据
     * @param castSource  施法来源
     * @param localPlayer 本地玩家
     * @return 实际冷却
     */
    @WrapOperation(
            method = ACTIVE,
            at = @At(value = "INVOKE", target = "Lio/redspace/ironsspellbooks/capabilities/magic/MagicManager;getEffectiveSpellCooldown(Lio/redspace/ironsspellbooks/api/spells/AbstractSpell;Lnet/minecraft/world/entity/player/Player;Lio/redspace/ironsspellbooks/api/spells/CastSource;)I"),
            require = 0, expect = 1
    )
    private static int albionmastery$activeSpellCooldown(AbstractSpell spell, Player player, CastSource source,
                                                         Operation<Integer> original, ItemStack stack,
                                                         SpellData spellData, CastSource castSource,
                                                         LocalPlayer localPlayer) {
        return IronsSpellsSupport.effectiveCooldown(player, spell,
                original.call(spell, player, source));
    }

    /**
     * 卷轴提示里的冷却。
     *
     * @param spell    法术
     * @param player   玩家
     * @param source   施法来源
     * @param original 原方法
     * @param stack    物品
     * @param holder   拿着卷轴的玩家
     * @return 实际冷却
     */
    @WrapOperation(
            method = {SCROLL, SCROLL_LEGACY},
            at = @At(value = "INVOKE", target = "Lio/redspace/ironsspellbooks/capabilities/magic/MagicManager;getEffectiveSpellCooldown(Lio/redspace/ironsspellbooks/api/spells/AbstractSpell;Lnet/minecraft/world/entity/player/Player;Lio/redspace/ironsspellbooks/api/spells/CastSource;)I"),
            require = 0, expect = 1
    )
    private static int albionmastery$scrollCooldown(AbstractSpell spell, Player player, CastSource source,
                                                    Operation<Integer> original, ItemStack stack,
                                                    @Coerce Player holder) {
        return IronsSpellsSupport.effectiveCooldown(player, spell,
                original.call(spell, player, source));
    }

    @WrapOperation(
            method = {SCROLL, SCROLL_LEGACY},
            at = @At(value = "INVOKE", target = "Lio/redspace/ironsspellbooks/api/spells/AbstractSpell;getManaCost(I)I"),
            require = 0, expect = 1
    )
    private static int albionmastery$scrollCost(AbstractSpell spell, int level, Operation<Integer> original,
                                                ItemStack stack, @Coerce Player player) {
        return IronsSpellsSupport.effectiveManaCost(player, spell, original.call(spell, level));
    }

    @WrapOperation(
            method = {ACTIVE, SCROLL, SCROLL_LEGACY},
            at = @At(value = "INVOKE", target = "Lio/redspace/ironsspellbooks/api/spells/AbstractSpell;getUniqueInfo(ILnet/minecraft/world/entity/LivingEntity;)Ljava/util/List;"),
            require = 0, expect = 2
    )
    private static List<MutableComponent> albionmastery$addonDamage(AbstractSpell spell, int level, LivingEntity caster,
                                                                    Operation<List<MutableComponent>> original) {
        return AddonSpellTooltip.scale(spell, caster, original.call(spell, level, caster));
    }
}
