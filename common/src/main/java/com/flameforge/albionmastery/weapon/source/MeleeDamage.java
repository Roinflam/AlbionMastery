package com.flameforge.albionmastery.weapon.source;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.player.Player;

public final class MeleeDamage {

    // 有的模组武器出招不用原版的玩家攻击伤害，类型写进这个标签就按近战算
    private static final TagKey<DamageType> MODDED = TagKey.create(Registries.DAMAGE_TYPE,
            new ResourceLocation("albionmastery", "melee"));

    private MeleeDamage() {
    }

    public static boolean isSwing(Player player, DamageSource source) {
        return source.getDirectEntity() == player && (source.is(DamageTypes.PLAYER_ATTACK) || isModded(source));
    }

    public static boolean isModded(DamageSource source) {
        return source.is(MODDED);
    }
}
