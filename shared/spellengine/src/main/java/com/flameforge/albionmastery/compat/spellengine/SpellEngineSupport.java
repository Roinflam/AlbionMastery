package com.flameforge.albionmastery.compat.spellengine;

import com.flameforge.albionmastery.mastery.spec.SpecializationEffects;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponCatalog;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.spell_engine.api.spell.Spell;
import net.spell_engine.api.spell.event.SpellEvents;
import net.spell_engine.api.spell.registry.SpellRegistry;
import net.spell_engine.internals.SpellParameters;
import net.spell_engine.internals.casting.SpellCaster;
import net.spell_power.api.SpellSchool;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** 碰 Spell Engine 类的部分，只在闸门判定启用之后才会被调到。 */
public final class SpellEngineSupport {

    private static final String SPELL_POWER = "spell_power";
    static final String TYPE_MELEE = "physical_melee";
    static final String TYPE_RANGED = "physical_ranged";

    private SpellEngineSupport() {
    }

    @Nullable
    public static ResourceLocation idOf(Holder<Spell> holder, @Nullable Level level) {
        Optional<ResourceKey<Spell>> key = holder.unwrapKey();
        if (key.isPresent()) {
            return key.get().location();
        }
        return level == null ? null : idOf(holder.value(), level);
    }

    // 施法时间、冷却的入口只给 Spell 不给注册项，单法术的等级要按 id 取，只能反查
    @Nullable
    public static ResourceLocation idOf(Spell spell, Level level) {
        return SpellRegistry.from(level).getKey(spell);
    }

    @Nullable
    public static ResolvedWeapon ofSpell(@Nullable ResourceLocation id, @Nullable Spell spell) {
        if (id == null || spell == null) {
            return null;
        }
        return ResolvedWeapon.of(WeaponKeys.PROVIDER_SPELL_ENGINE, id, typeOf(spell.school));
    }

    @Nullable
    public static ResolvedWeapon ofSpell(Holder<Spell> holder, @Nullable Level level) {
        return ofSpell(idOf(holder, level), holder.value());
    }

    /**
     * 学派 → 类型。魔法学派按学派 id 分；物理学派（近战、双持、防御、生命几个都用原版近战伤害）并成近战技能，
     * 弓箭的并成远程技能。别的模组加的魔法学派带上命名空间，冒号换成点号（冒号在武器键里另有用处）。
     */
    public static String typeOf(@Nullable SpellSchool school) {
        if (school == null || school.id == null) {
            return WeaponKeys.TYPE_UNKNOWN;
        }
        if (school.archetype == SpellSchool.Archetype.MELEE) {
            return TYPE_MELEE;
        }
        if (school.archetype == SpellSchool.Archetype.ARCHERY) {
            return TYPE_RANGED;
        }
        ResourceLocation id = school.id;
        return SPELL_POWER.equals(id.getNamespace()) ? id.getPath() : id.getNamespace() + "." + id.getPath();
    }

    /** 进专精树、拿击杀经验的只有主动法术；被动和修饰类不是玩家放出来的。 */
    static boolean listed(Spell spell) {
        return spell.type == Spell.Type.ACTIVE;
    }

    @Nullable
    public static SpellEngineFrames.Frame begin(Entity target, DamageSource source, Holder<Spell> spell) {
        if (!(target instanceof LivingEntity victim) || !(source.getEntity() instanceof ServerPlayer caster)
                || victim == caster) {
            return null;
        }
        ResolvedWeapon weapon = ofSpell(spell, caster.level());
        return weapon == null ? null : SpellEngineFrames.push(caster, victim, source, weapon);
    }

    @Nullable
    public static SpellEngineFrames.Frame beginMelee(ServerPlayer caster, Entity target) {
        if (!(target instanceof LivingEntity victim) || victim == caster) {
            return null;
        }
        Holder<Spell> spell = ((SpellCaster.Player) caster).getActiveMeleeSkill();
        ResolvedWeapon weapon = spell == null ? null : ofSpell(spell, caster.level());
        return weapon == null ? null : SpellEngineFrames.push(caster, victim, null, weapon);
    }

    public static double castTimeFactor(LivingEntity caster, Spell spell) {
        // 引导类的「施法时间」是能引导多久，按读条缩短会把光束缩短
        if (!(caster instanceof Player) || SpellParameters.isChanneled(spell)) {
            return 1.0D;
        }
        return SpecializationEffects.forWeapon(caster, ofSpell(idOf(spell, caster.level()), spell)).castTime();
    }

    public static double cooldownFactor(LivingEntity caster, Holder<Spell> spell) {
        if (!(caster instanceof Player)) {
            return 1.0D;
        }
        return SpecializationEffects.forWeapon(caster, ofSpell(spell, caster.level())).spellCooldown();
    }

    public static void onSpellCast(SpellEvents.SpellCastEvent.Args args) {
        if (!(args.caster() instanceof ServerPlayer player) || !listed(args.spell().value())) {
            return;
        }
        ResolvedWeapon weapon = ofSpell(args.spell(), player.level());
        if (weapon != null) {
            SpellEngineCasts.record(player, weapon);
        }
    }

    public static void onProjectileShoot(SpellEvents.ProjectileLaunchEvent event) {
        if (!(event.caster() instanceof Player player) || player.level().isClientSide()) {
            return;
        }
        double factor = SpecializationEffects.forWeapon(player, ofSpell(event.spellEntry(), player.level()))
                .bulletSpeed();
        if (factor != 1.0D) {
            event.mutableLaunchProperties().velocity *= (float) factor;
        }
    }

    public static void catalog(MinecraftServer server, List<WeaponCatalog.Entry> out) {
        SpellRegistry.stream(server.overworld())
                .filter(ref -> listed(ref.value()))
                .sorted(Comparator.comparing(ref -> ref.key().location().toString()))
                .forEach(ref -> {
                    ResolvedWeapon weapon = ofSpell(ref.key().location(), ref.value());
                    if (weapon != null) {
                        out.add(new WeaponCatalog.Entry(weapon, List::of));
                    }
                });
    }
}
