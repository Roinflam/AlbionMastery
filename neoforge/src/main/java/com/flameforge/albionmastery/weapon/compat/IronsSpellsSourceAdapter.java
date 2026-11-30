package com.flameforge.albionmastery.weapon.compat;

import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponCatalog;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.source.Attribution;
import com.flameforge.albionmastery.weapon.source.HitContext;
import com.flameforge.albionmastery.weapon.source.KillXpGroup;
import com.flameforge.albionmastery.weapon.source.SourceAdapter;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.damage.SpellDamageSource;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.List;

public final class IronsSpellsSourceAdapter implements SourceAdapter {

    @Override
    public String providerId() {
        return WeaponKeys.PROVIDER_IRONS_SPELLS;
    }

    // 排在原版近战、弓弩之后：奥术铁砧附过法术的剑也被铁魔法认成法术容器，那样近战命中拿不到加成
    @Override
    public int order() {
        return 900;
    }

    @Override
    public int attributeOrder() {
        return 300;
    }

    @Nullable
    @Override
    public ResolvedWeapon resolve(ItemStack stack, boolean splitMeleeByPack) {
        // 法术容器只认第一个法术；要全部的走 containerParts
        return IronsSpellsSupport.resolve(stack);
    }

    @Override
    public boolean spellSource() {
        return true;
    }

    @Nullable
    @Override
    public List<ResolvedWeapon> containerParts(ItemStack stack) {
        return IronsSpellsSupport.isContainer(stack) ? IronsSpellsSupport.resolveAll(stack) : null;
    }

    @Override
    public boolean excludeFromHandXp(ItemStack stack) {
        return IronsSpellsSupport.isSpellbook(stack);
    }

    @Override
    public String catalogName() {
        return "Iron's Spells";
    }

    @Override
    public void catalog(MinecraftServer server, boolean splitMeleeByPack, List<WeaponCatalog.Entry> out) {
        IronsSpellsSupport.catalog(out);
    }

    @Nullable
    @Override
    public Attribution attribute(HitContext hit) {
        ResolvedWeapon spell = IronsSpellsSupport.resolveDamage(hit.source());
        return spell == null ? null : Attribution.of(providerId(), spell);
    }

    // 附属法术用自己的伤害类型时也加伤（AddonSpellDamage），特化效果认武器那边不认它们
    @Override
    public boolean handles(HitContext hit) {
        AbstractSpell spell = hit.source() instanceof SpellDamageSource spellSource
                ? spellSource.spell()
                : AddonSpellDamage.find(hit.attacker(), hit.source());
        return IronsSpellsSupport.ofSpell(spell) != null;
    }

    // 饰品栏里的书只给法术栏里当前选中的那一个法术
    @Override
    public void killXpGroups(ServerPlayer killer, double offhandRatio, List<KillXpGroup> out) {
        ResolvedWeapon selected = IronsSpellsSupport.selectedSpell(killer);
        out.add(new KillXpGroup(selected == null ? List.of() : List.of(selected), 1.0D));
    }
}
