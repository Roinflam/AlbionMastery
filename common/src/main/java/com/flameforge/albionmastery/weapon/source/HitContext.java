package com.flameforge.albionmastery.weapon.source;

import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponResolver;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;

/**
 * 一次伤害的裁决现场：伤害源、受击方、攻击者，以及按需算一次就留着的几样结论。
 * 由 {@link DamageVerdict} 创建，只在服务端主线程用。
 */
public final class HitContext {

    private final DamageSource source;
    @Nullable
    private final LivingEntity victim;
    private final ServerPlayer attacker;

    private boolean heldResolved;
    @Nullable
    private ResolvedWeapon held;
    private boolean attributed;
    @Nullable
    private Attribution attribution;
    private boolean claimResolved;
    @Nullable
    private String claimant;
    private final Map<String, Boolean> handled = new HashMap<>(4);

    HitContext(DamageSource source, @Nullable LivingEntity victim, ServerPlayer attacker) {
        this.source = source;
        this.victim = victim;
        this.attacker = attacker;
    }

    public DamageSource source() {
        return source;
    }

    @Nullable
    public LivingEntity victim() {
        return victim;
    }

    public ServerPlayer attacker() {
        return attacker;
    }

    @Nullable
    public Entity direct() {
        return source.getDirectEntity();
    }

    /** 玩家亲手挥出去的一下：直接来源是他本人，伤害类型是原版的「玩家攻击」。 */
    public boolean isMeleeSwing() {
        return source.getDirectEntity() == attacker && source.is(DamageTypes.PLAYER_ATTACK);
    }

    /** 攻击者这一下用的武器，一般是主手（见 {@link MeleeAttackStack}），按服务端配置的近战拆分口径解析。 */
    @Nullable
    public ResolvedWeapon held() {
        if (!heldResolved) {
            held = WeaponResolver.resolve(MeleeAttackStack.of(attacker));
            heldResolved = true;
        }
        return held;
    }

    public boolean heldIs(String providerId) {
        ResolvedWeapon weapon = held();
        return weapon != null && providerId.equals(weapon.providerId());
    }

    @Nullable
    Attribution attribution() {
        if (!attributed) {
            attribution = SourceRegistry.attribute(this);
            attributed = true;
        }
        return attribution;
    }

    boolean handledBy(String providerId) {
        Boolean known = handled.get(providerId);
        if (known == null) {
            SourceAdapter adapter = SourceRegistry.get(providerId);
            String owner = claimant();
            known = adapter != null && (owner == null || owner.equals(providerId)) && adapter.handles(this);
            handled.put(providerId, known);
        }
        return known;
    }

    /** 有来源声明这一下整个归它（见 {@link SourceAdapter#claimsExclusively}）。 */
    public boolean claimed() {
        return claimant() != null;
    }

    @Nullable
    private String claimant() {
        if (!claimResolved) {
            for (SourceAdapter adapter : SourceRegistry.adapters()) {
                if (adapter.claimsExclusively(this)) {
                    claimant = adapter.providerId();
                    break;
                }
            }
            claimResolved = true;
        }
        return claimant;
    }
}
