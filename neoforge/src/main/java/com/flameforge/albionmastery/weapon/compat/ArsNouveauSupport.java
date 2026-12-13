package com.flameforge.albionmastery.weapon.compat;

import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.config.SpecializationValues;
import com.flameforge.albionmastery.mastery.MasteryHelper;
import com.flameforge.albionmastery.mastery.spec.SpecializationEffects;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponCatalog;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.hollingsworth.arsnouveau.api.item.ICasterTool;
import com.hollingsworth.arsnouveau.api.registry.GlyphRegistry;
import com.hollingsworth.arsnouveau.api.registry.SpellCasterRegistry;
import com.hollingsworth.arsnouveau.api.spell.AbstractAugment;
import com.hollingsworth.arsnouveau.api.spell.AbstractCastMethod;
import com.hollingsworth.arsnouveau.api.spell.AbstractCaster;
import com.hollingsworth.arsnouveau.api.spell.AbstractEffect;
import com.hollingsworth.arsnouveau.api.spell.AbstractSpellPart;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.api.spell.SpellSchool;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// 新生魔艺的法术是玩家用符文拼的，没有固定法术表，所以拿符文当武器；效果按学派分大类，形态、增幅各一类，没学派的归 misc
// 法术的加成取它所有符文的平均；只有这个类碰魔艺的类，调用方先问 WeaponResolver.isArsLoaded()
public final class ArsNouveauSupport {

    public static final String TYPE_FORM = "form";

    public static final String TYPE_AUGMENT = "augment";

    public static final String TYPE_MISC = "misc";

    private ArsNouveauSupport() {
    }

    public static boolean isCaster(ItemStack stack) {
        // 看接口就够，不必去取施法器：魔艺自带的法术书、法杖、卷轴、施法书都实现了 ICasterTool
        return !stack.isEmpty() && stack.getItem() instanceof ICasterTool;
    }

    @Nullable
    public static ResolvedWeapon resolve(ItemStack stack) {
        List<ResolvedWeapon> all = resolveAll(stack);
        return all.isEmpty() ? null : all.get(0);
    }

    // 只看当前选中的法术，书里别的槽位不算，不然拿着塞满法术的书随便杀只怪，几十个符文一起涨经验
    public static List<ResolvedWeapon> resolveAll(ItemStack stack) {
        Spell spell = currentSpell(stack);
        return spell == null ? List.of() : partsOf(spell);
    }

    @Nullable
    public static Spell currentSpell(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        try {
            // 施法物品走它自己的取法（附属可以覆写），其余物品按登记表取
            AbstractCaster<?> caster = stack.getItem() instanceof ICasterTool tool
                    ? tool.getSpellCaster(stack)
                    : SpellCasterRegistry.from(stack);
            if (caster == null) {
                return null;
            }
            Spell spell = caster.getSpell();
            return spell == null || spell.isEmpty() ? null : spell;
        } catch (Exception exception) {
            return null;
        }
    }

    public static List<ResolvedWeapon> partsOf(@Nullable Spell spell) {
        if (spell == null || spell.isEmpty()) {
            return List.of();
        }
        Set<ResolvedWeapon> parts = new LinkedHashSet<>();
        for (AbstractSpellPart part : spell.recipe()) {
            ResolvedWeapon weapon = ofPart(part);
            if (weapon != null) {
                parts.add(weapon);
            }
        }
        return new ArrayList<>(parts);
    }

    @Nullable
    public static ResolvedWeapon ofPart(@Nullable AbstractSpellPart part) {
        if (part == null) {
            return null;
        }
        ResourceLocation id = part.getRegistryName();
        if (id == null) {
            return null;
        }
        return ResolvedWeapon.of(WeaponKeys.PROVIDER_ARS_NOUVEAU, id, typeOf(part));
    }

    public static String typeOf(AbstractSpellPart part) {
        if (part instanceof AbstractCastMethod) {
            return TYPE_FORM;
        }
        if (part instanceof AbstractAugment) {
            return TYPE_AUGMENT;
        }
        List<SpellSchool> schools = part.spellSchools;
        if (schools != null) {
            for (SpellSchool school : schools) {
                if (school != null && school.getId() != null && !school.getId().isEmpty()) {
                    return school.getId();
                }
            }
        }
        return TYPE_MISC;
    }

    // 同一份配置只算一次，不同配置按特化叠加的规则合并（倍率相乘、概率相加）
    // 不按符文平均：平均会稀释一个类型的特化，装在形态、增幅类型上的特化还会白付代价、完全不生效
    public static SpecializationValues spellSpec(@Nullable LivingEntity caster, @Nullable Spell spell) {
        SpecializationValues result = SpecializationValues.NEUTRAL;
        Set<String> seen = new java.util.HashSet<>();
        for (ResolvedWeapon part : partsOf(spell)) {
            if (seen.add(SpecializationEffects.configKeyFor(caster, part))) {
                result = SpecializationValues.combine(result, SpecializationEffects.forWeapon(caster, part));
            }
        }
        return result;
    }

    // 两端都调：客户端算显示、服务端算实际；客户端关了 overrideDamageDisplay 时返回 1，显示保持原样
    public static double spellStrength(@Nullable LivingEntity caster, @Nullable Spell spell) {
        return spellStrength(caster, spell, null);
    }

    // 合并特化要遍历所有符文、逐个解析武器，是这条路上最贵的一步；伤害处理那边算过的传进来复用
    public static double spellStrength(@Nullable LivingEntity caster, @Nullable Spell spell,
                                       @Nullable SpecializationValues cached) {
        if (!(caster instanceof Player player)) {
            return 1.0D;
        }
        if (player.level().isClientSide() && !MasteryConfig.CLIENT.overrideDamageDisplay.get()) {
            return 1.0D;
        }
        List<ResolvedWeapon> parts = partsOf(spell);
        if (parts.isEmpty()) {
            return 1.0D;
        }
        // 专精加成按符文平均（它是练级练出来的，一个符文练得高不该让整个法术翻倍），
        // 特化的伤害倍率按合并后的完整值乘一次
        double sum = 0.0D;
        for (ResolvedWeapon part : parts) {
            MasteryHelper.Bonus bonus = SpecializationEffects.bonusFor(player, part);
            sum += bonus == null ? 1.0D : bonus.multiplier();
        }
        double strength = sum / parts.size()
                * (cached != null ? cached : spellSpec(player, spell)).damage();
        return strength <= 0.0D ? 1.0D : strength;
    }

    public static double averageBonus(@Nullable LivingEntity caster, @Nullable Spell spell) {
        if (!(caster instanceof Player player)) {
            return 0.0D;
        }
        List<ResolvedWeapon> parts = partsOf(spell);
        if (parts.isEmpty()) {
            return 0.0D;
        }
        double sum = 0.0D;
        for (ResolvedWeapon part : parts) {
            MasteryHelper.Bonus bonus = SpecializationEffects.bonusFor(player, part);
            sum += bonus == null ? 0.0D : bonus.total();
        }
        return sum / parts.size();
    }

    public static double manaFactor(@Nullable LivingEntity caster, @Nullable Spell spell) {
        if (!(caster instanceof Player player)) {
            return 1.0D;
        }
        List<ResolvedWeapon> parts = partsOf(spell);
        if (parts.isEmpty()) {
            return 1.0D;
        }
        double factor = spellSpec(player, spell).manaCost();
        // 按端取快照：客户端算显示的法力、服务端算真正扣的法力，两边必须是同一个数
        MasteryConfig.Snapshot snapshot = SpecializationEffects.snapshotFor(player);
        double reduction = Math.min(snapshot.spellMasteryReductionCap,
                averageBonus(player, spell) * snapshot.spellMasteryManaShare);
        return Math.max(0.05D, factor * (1.0D - reduction));
    }

    // 魔艺的特化按符文类型分开选。飞多快、能穿几个本是形态的事，所以形态类型上选的特化要算进来；主效果那边也叠上，让在学派上选了疾咒形态的玩家同样有感觉
    // 两边都选时效果叠加，强度、法力的代价也在两个符文上各付一次
    public static SpecializationValues projectileSpec(@Nullable LivingEntity caster, @Nullable Spell spell) {
        return spellSpec(caster, spell);
    }

    // 命中后的特化效果按主效果（第一个效果符文）算，和伤害那边一致
    @Nullable
    public static ResolvedWeapon primaryWeapon(@Nullable Spell spell) {
        if (spell == null || spell.isEmpty()) {
            return null;
        }
        for (AbstractSpellPart part : spell.recipe()) {
            if (part instanceof AbstractEffect) {
                return ofPart(part);
            }
        }
        return null;
    }

    public static SpecializationValues primarySpec(@Nullable LivingEntity caster, @Nullable Spell spell) {
        if (spell == null || spell.isEmpty()) {
            return SpecializationValues.NEUTRAL;
        }
        for (AbstractSpellPart part : spell.recipe()) {
            if (part instanceof AbstractEffect) {
                return SpecializationEffects.forWeapon(caster, ofPart(part));
            }
        }
        return SpecializationValues.NEUTRAL;
    }

    public static void catalog(List<WeaponCatalog.Entry> out) {
        for (Map.Entry<ResourceLocation, AbstractSpellPart> entry : GlyphRegistry.getSpellpartMap().entrySet()) {
            AbstractSpellPart part = entry.getValue();
            if (part == null || !part.isEnabled()) {
                continue;
            }
            ResolvedWeapon weapon = ofPart(part);
            if (weapon == null) {
                continue;
            }
            out.add(new WeaponCatalog.Entry(weapon,
                    () -> part.getGlyph() == null ? List.of() : List.of(new ItemStack(part.getGlyph()))));
        }
    }

    public static boolean isSpellDamage(net.minecraft.world.damagesource.DamageSource source) {
        return source instanceof com.hollingsworth.arsnouveau.api.util.DamageUtil.SpellDamageSource;
    }
}
