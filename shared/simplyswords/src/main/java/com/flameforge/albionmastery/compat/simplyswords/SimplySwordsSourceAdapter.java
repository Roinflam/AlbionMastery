package com.flameforge.albionmastery.compat.simplyswords;

import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.source.Attribution;
import com.flameforge.albionmastery.weapon.source.DamageVerdict;
import com.flameforge.albionmastery.weapon.source.HitContext;
import com.flameforge.albionmastery.weapon.source.SourceAdapter;
import com.flameforge.albionmastery.weapon.source.SourceRegistry;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;

public final class SimplySwordsSourceAdapter implements SourceAdapter {

    // 铁魔法装着时它在 Forge 上的技能伤害用铁魔法学派的伤害类型（普通 DamageSource）
    private static final String IRONS_DAMAGE_NAMESPACE = "irons_spellbooks";

    // 兜底要问别的来源认不认，别的来源的 handles 万一又回头问裁决，这里挡住重入
    private final ThreadLocal<boolean[]> askingOthers = ThreadLocal.withInitial(() -> new boolean[1]);

    @Override
    public String providerId() {
        return WeaponKeys.PROVIDER_SIMPLY_SWORDS;
    }

    // 解析排在原版近战（700）之前：它的武器都是 SwordItem
    @Override
    public int order() {
        return 650;
    }

    // 归属排在箭、子弹、各家法术（100～600）之后、原版近战之前：技能记录要赶在原版近战按亲手挥砍认走之前，
    // 兜底那条又不能抢副手弓的箭、法术书放的法术
    @Override
    public int attributeOrder() {
        return 650;
    }

    @Nullable
    @Override
    public ResolvedWeapon resolve(ItemStack stack, boolean splitMeleeByPack) {
        return SimplySwordsSupport.resolve(stack);
    }

    @Override
    public boolean catalogFromItems() {
        return true;
    }

    @Nullable
    @Override
    public Attribution attribute(HitContext hit) {
        AbilityHits.Frame frame = AbilityHits.find(hit.attacker(), hit.victim());
        if (frame != null) {
            return Attribution.of(providerId(), frame.weapon());
        }
        if (isFallbackAbilityHit(hit)) {
            return Attribution.of(providerId(), hit.held());
        }
        return null;
    }

    // 技能伤害不进近战处理器：它的武器打击类技能是 playerAttack，按伤害源看就是一刀挥砍
    @Override
    public boolean claimsExclusively(HitContext hit) {
        return AbilityHits.isAbilityHit(hit.attacker(), hit.victim());
    }

    @Override
    public boolean handles(HitContext hit) {
        return hit.isMeleeSwing() && hit.heldIs(providerId())
                && !AbilityHits.isAbilityHit(hit.attacker(), hit.victim());
    }

    /**
     * 没有调用记录的技能伤害（它有不少地方直接 {@code target.hurt}）：主手是本来源武器、伤害类型是
     * {@code indirect_magic} 或铁魔法学派、直接来源是玩家本人。别的来源认得的伤害（附属法术、魔艺这类）先让给它们。
     */
    private boolean isFallbackAbilityHit(HitContext hit) {
        DamageSource source = hit.source();
        if (source.getDirectEntity() != hit.attacker() || !hit.heldIs(providerId())) {
            return false;
        }
        boolean magic = source.is(DamageTypes.INDIRECT_MAGIC)
                || source.typeHolder().unwrapKey()
                .map(key -> IRONS_DAMAGE_NAMESPACE.equals(key.location().getNamespace()))
                .orElse(false);
        if (!magic) {
            return false;
        }
        boolean[] asking = askingOthers.get();
        if (asking[0]) {
            return false;
        }
        asking[0] = true;
        try {
            for (SourceAdapter other : SourceRegistry.adapters()) {
                if (other != this && (other.ownsDamageSource(source)
                        || DamageVerdict.handledBy(other.providerId(), source, hit.victim(), hit.attacker()))) {
                    return false;
                }
            }
            return true;
        } finally {
            asking[0] = false;
        }
    }
}
