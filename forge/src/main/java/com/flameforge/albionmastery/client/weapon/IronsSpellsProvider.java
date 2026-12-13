package com.flameforge.albionmastery.client.weapon;

import com.flameforge.albionmastery.AmMod;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.WeaponResolver;
import com.flameforge.albionmastery.weapon.compat.IronsSpellsSupport;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.SchoolType;
import io.redspace.ironsspellbooks.registries.ItemRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.List;

// 法术图标是贴图不是物品，节点用 iconTexture 画，物品图标那一格放卷轴只是兜底
public final class IronsSpellsProvider implements IWeaponProvider {

    public static final IronsSpellsProvider INSTANCE = new IronsSpellsProvider();

    private IronsSpellsProvider() {
    }

    @Override
    public String providerId() {
        return WeaponKeys.PROVIDER_IRONS_SPELLS;
    }

    @Override
    public boolean isAvailable() {
        return WeaponResolver.isIronsLoaded();
    }

    @Override
    public Component sourceName() {
        return Component.translatable("albionmastery.source.irons_spellbooks");
    }

    @Override
    public void collect(List<WeaponEntry> out) {
        if (!isAvailable()) {
            return;
        }
        Iterable<AbstractSpell> spells;
        try {
            spells = SpellRegistry.REGISTRY.get();
        } catch (Exception | LinkageError exception) {
            AmMod.LOGGER.debug("读取铁魔法法术注册表失败", exception);
            return;
        }
        ItemStack scroll = new ItemStack(ItemRegistry.SCROLL.get());
        int sort = 0;
        for (AbstractSpell spell : spells) {
            if (spell == null || spell == SpellRegistry.none() || !spell.isEnabled()) {
                continue;
            }
            ResourceLocation id = spell.getSpellResource();
            if (id == null) {
                continue;
            }
            String type = IronsSpellsSupport.typeOf(spell.getSchoolType());
            out.add(new WeaponEntry(
                    WeaponKeys.weaponKey(providerId(), id),
                    WeaponKeys.typeKey(providerId(), type),
                    WeaponKeys.overallKey(providerId()),
                    id,
                    id.getNamespace(),
                    displayNameOf(spell),
                    type,
                    sort++,
                    scroll,
                    spell.getSpellIconResource()));
        }
    }

    @Override
    public Component typeName(String type) {
        String overrideKey = "albionmastery.type." + providerId() + "." + type;
        if (I18n.exists(overrideKey)) {
            return Component.translatable(overrideKey);
        }
        ResourceLocation schoolId = IronsSpellsSupport.schoolIdOf(type);
        if (schoolId != null) {
            SchoolType school = SchoolRegistry.REGISTRY.get().getValue(schoolId);
            if (school != null && school.getDisplayName() != null) {
                return school.getDisplayName();
            }
        }
        return Component.literal(type);
    }

    // getDisplayName(Player) 会带等级修饰之类的东西，树上只要干净的名字，直接用语言键
    private static Component displayNameOf(AbstractSpell spell) {
        Minecraft minecraft = Minecraft.getInstance();
        try {
            if (minecraft.player != null) {
                Component name = spell.getDisplayName(minecraft.player);
                if (name != null) {
                    return name;
                }
            }
        } catch (Exception | LinkageError exception) {
            AmMod.LOGGER.debug("读取法术显示名失败: {}", spell.getSpellResource(), exception);
        }
        return Component.translatable("spell." + spell.getSpellResource().getNamespace()
                + "." + spell.getSpellResource().getPath());
    }
}
