package com.flameforge.albionmastery.weapon.compat;

import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.source.KillXpGroup;
import com.flameforge.albionmastery.weapon.source.SourceAdapter;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.List;

public final class ArmorSourceAdapter implements SourceAdapter {

    @Override
    public String providerId() {
        return WeaponKeys.PROVIDER_ARMOR;
    }

    // 排在所有武器来源之后：哪个来源先把它认成武器，就还是武器
    @Override
    public int order() {
        return 900;
    }

    @Nullable
    @Override
    public ResolvedWeapon resolve(ItemStack stack, boolean splitMeleeByPack) {
        return ArmorSupport.resolve(stack);
    }

    @Override
    public boolean catalogFromItems() {
        return true;
    }

    @Override
    public boolean excludeFromHandXp(ItemStack stack) {
        return ArmorSupport.isArmor(stack);
    }

    // 每件单独一组，不吃「一组多件」的折扣
    @Override
    public void killXpGroups(ServerPlayer killer, double offhandRatio, List<KillXpGroup> out) {
        double ratio = MasteryConfig.COMMON.armorXpRatio.get();
        if (ratio <= 0.0D) {
            return;
        }
        for (EquipmentSlot slot : ArmorSupport.SLOTS) {
            ResolvedWeapon piece = ArmorSupport.worn(killer.getItemBySlot(slot), slot);
            if (piece != null) {
                out.add(new KillXpGroup(List.of(piece), ratio * MasteryConfig.COMMON.armorXpGain(slot)));
            }
        }
    }
}
