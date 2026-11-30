package com.flameforge.albionmastery.compat.spellengine;

import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponCatalog;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.source.Attribution;
import com.flameforge.albionmastery.weapon.source.HitContext;
import com.flameforge.albionmastery.weapon.source.KillXpGroup;
import com.flameforge.albionmastery.weapon.source.SourceAdapter;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Spell Engine 法术。法术只由施法现场认：拿着法杖、法术书本身不算任何一个法术，
 * 否则手持经验会发给容器里的每一个法术。
 *
 * <p>除了列目录，这里不碰 Spell Engine 的类。
 */
public final class SpellEngineSourceAdapter implements SourceAdapter {

    @Override
    public String providerId() {
        return WeaponKeys.PROVIDER_SPELL_ENGINE;
    }

    @Override
    public int order() {
        return 950;
    }

    // 物理学派的技能用原版的近战、箭伤害类型，排在原版近战（700）、弓弩（500）和其余各来源前面
    @Override
    public int attributeOrder() {
        return 50;
    }

    @Nullable
    @Override
    public ResolvedWeapon resolve(ItemStack stack, boolean splitMeleeByPack) {
        return null;
    }

    @Override
    public boolean spellSource() {
        return true;
    }

    @Override
    public String catalogName() {
        return "Spell Engine";
    }

    @Override
    public void catalog(MinecraftServer server, boolean splitMeleeByPack, List<WeaponCatalog.Entry> out) {
        SpellEngineSupport.catalog(server, out);
    }

    @Nullable
    @Override
    public Attribution attribute(HitContext hit) {
        SpellEngineFrames.Frame frame = SpellEngineFrames.match(hit.source(), hit.victim(), hit.attacker());
        return frame == null ? null : Attribution.of(providerId(), frame.spell());
    }

    // 倍率在 SpellImpacts 里已经乘过，这里只是表态这一下归法术
    @Override
    public boolean handles(HitContext hit) {
        return SpellEngineFrames.match(hit.source(), hit.victim(), hit.attacker()) != null;
    }

    /** 法术伤害不让别的来源再按主手武器算一遍，见 {@code SourceAdapter#claimsExclusively}。 */
    public boolean claimsExclusively(HitContext hit) {
        return handles(hit);
    }

    @Override
    public void killXpGroups(ServerPlayer killer, double offhandRatio, List<KillXpGroup> out) {
        ResolvedWeapon recent = SpellEngineCasts.recent(killer);
        if (recent != null) {
            out.add(new KillXpGroup(List.of(recent), 1.0D));
        }
    }

    @Override
    public boolean ownsDamageSource(DamageSource source) {
        return SpellEngineFrames.isCurrent(source);
    }
}
