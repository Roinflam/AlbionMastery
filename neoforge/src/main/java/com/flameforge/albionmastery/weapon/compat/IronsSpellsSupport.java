package com.flameforge.albionmastery.weapon.compat;

import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.config.SpecializationValues;
import com.flameforge.albionmastery.mastery.MasteryHelper;
import com.flameforge.albionmastery.mastery.spec.SpecializationEffects;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponCatalog;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import io.redspace.ironsspellbooks.api.item.ISpellbook;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.magic.SpellSelectionManager;
import io.redspace.ironsspellbooks.api.spells.SpellData;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.SpellSlot;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.api.spells.SchoolType;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.damage.SpellDamageSource;
import io.redspace.ironsspellbooks.registries.ItemRegistry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

// 和别的来源不同，一件物品里可能装着好几个法术，所以除了 resolve 还有 resolveAll，击杀经验按后者发
// 附属的法术和学派都在铁魔法自己的 Forge 注册表里，不用单独写；只有这个类碰铁魔法的类，调用方先问 WeaponResolver.isIronsLoaded()
public final class IronsSpellsSupport {

    private IronsSpellsSupport() {
    }

    public static boolean isContainer(ItemStack stack) {
        return !stack.isEmpty() && ISpellContainer.isSpellContainer(stack);
    }

    // 不能按进不进法术转盘认：铁魔法给附了法术的武器建的容器也进转盘，剑在手里会被当成书，拿不到手持经验
    public static boolean isSpellbook(ItemStack stack) {
        if (!isContainer(stack)) {
            return false;
        }
        if (stack.getItem() instanceof ISpellbook) {
            return true;
        }
        try {
            ISpellContainer container = ISpellContainer.get(stack);
            return container != null && container.mustEquip();
        } catch (Exception | LinkageError exception) {
            return false;
        }
    }

    @Nullable
    public static ResolvedWeapon resolve(ItemStack stack) {
        List<ResolvedWeapon> all = resolveAll(stack);
        return all.isEmpty() ? null : all.get(0);
    }

    public static List<ResolvedWeapon> resolveAll(ItemStack stack) {
        if (!isContainer(stack)) {
            return List.of();
        }
        ISpellContainer container = ISpellContainer.get(stack);
        if (container == null || container.isEmpty()) {
            return List.of();
        }
        List<SpellSlot> slots = container.getActiveSpells();
        List<ResolvedWeapon> result = new ArrayList<>(slots.size());
        for (SpellSlot slot : slots) {
            AbstractSpell spell = slot.getSpell();
            ResolvedWeapon weapon = ofSpell(spell);
            if (weapon != null) {
                result.add(weapon);
            }
        }
        return result;
    }

    // 铁魔法的书放在饰品栏里，发击杀经验时手里查不到；用铁魔法自己的工具方法取，不直接碰 Curios 的 API
    public static ItemStack equippedSpellbook(Player player) {
        try {
            ItemStack stack = Utils.getPlayerSpellbookStack(player);
            return stack == null ? ItemStack.EMPTY : stack;
        } catch (Exception | LinkageError exception) {
            return ItemStack.EMPTY;
        }
    }

    // 铁魔法几乎所有数值（伤害、治疗、控制时长、提示框显示）都从 getSpellPower 长出来，专精加成乘在它上面就不用一处处去接
    // 两端都调：客户端算显示、服务端算实际；客户端关了 overrideDamageDisplay 时返回 1
    public static double powerMultiplier(Player player, @Nullable AbstractSpell spell) {
        if (player.level().isClientSide() && !MasteryConfig.CLIENT.overrideDamageDisplay.get()) {
            return 1.0D;
        }
        ResolvedWeapon weapon = ofSpell(spell);
        if (weapon == null) {
            return 1.0D;
        }
        MasteryHelper.Bonus bonus = SpecializationEffects.bonusFor(player, weapon);
        SpecializationValues spec = SpecializationEffects.forWeapon(player, weapon);
        double multiplier = (bonus == null ? 1.0D : bonus.multiplier()) * spec.damage();
        return multiplier <= 0.0D ? 1.0D : multiplier;
    }

    // 传送、净化、召唤末影箱这类法术没有数值可乘，练满专精也看不到变化，所以专精加成再按比例折一份到冷却和法力上
    public static double masteryReductionFactor(Player player, @Nullable ResolvedWeapon weapon,
                                                double share) {
        if (weapon == null || share <= 0.0D) {
            return 1.0D;
        }
        MasteryHelper.Bonus bonus = SpecializationEffects.bonusFor(player, weapon);
        if (bonus == null || bonus.total() <= 0.0D) {
            return 1.0D;
        }
        // 按端取：客户端读服务端下发的快照，不读自己那份 COMMON 配置
        double cap = SpecializationEffects.snapshotFor(player).spellMasteryReductionCap;
        double reduction = Math.min(cap, bonus.total() * share);
        return Math.max(0.05D, 1.0D - reduction);
    }

    // 击杀经验只给选中的那个法术，不管书里塞了多少；否则拿一本满书随便杀点东西，十来个法术一起蹭经验
    @Nullable
    public static ResolvedWeapon selectedSpell(Player player) {
        try {
            SpellData data = new SpellSelectionManager(player).getSelectedSpellData();
            return data == null ? null : ofSpell(data.getSpell());
        } catch (Exception | LinkageError exception) {
            return null;
        }
    }

    // 补放要沿用第一次施放的槽，铁魔法靠它找施法物品和播动画；取不到就退回法术栏选中项的槽
    @Nullable
    public static String castingSlot(Player player) {
        try {
            MagicData magicData = MagicData.getPlayerMagicData(player);
            String slot = magicData == null ? null : magicData.getCastingEquipmentSlot();
            if (slot != null && !slot.isEmpty()) {
                return slot;
            }
            SpellSelectionManager.SelectionOption selection = new SpellSelectionManager(player).getSelection();
            return selection == null ? null : selection.slot;
        } catch (Exception | LinkageError exception) {
            return null;
        }
    }

    // 效果加到身上那一刻，铁魔法的施法状态里还记着正在放哪个法术，靠它把效果和法术对上号
    @Nullable
    public static AbstractSpell castingSpell(@Nullable LivingEntity caster) {
        if (caster == null) {
            return null;
        }
        try {
            MagicData magicData = MagicData.getPlayerMagicData(caster);
            if (magicData == null || !magicData.isCasting() || magicData.getCastingSpell() == null) {
                return null;
            }
            return magicData.getCastingSpell().getSpell();
        } catch (Exception | LinkageError exception) {
            return null;
        }
    }

    @Nullable
    public static ResolvedWeapon resolveDamage(DamageSource source) {
        if (source instanceof SpellDamageSource spellSource) {
            return ofSpell(spellSource.spell());
        }
        return null;
    }

    // 只有铁魔法本体的法术乘：本体每个用强度算半径、距离、数量的地方都核过，由 mixin.range 下的 Mixin 改成不含专精加成的强度
    // 附属法术没法一个个核，乘进去范围、召唤数量会跟着放大，所以它们改在受伤事件里只乘伤害（SpellCombatHandler.onSpellHurt）
    public static boolean scalesSpellPower(@Nullable AbstractSpell spell) {
        if (spell == null) {
            return false;
        }
        ResourceLocation id = spell.getSpellResource();
        return id != null && IRONS_NAMESPACE.equals(id.getNamespace());
    }

    private static final String IRONS_NAMESPACE = "irons_spellbooks";

    @Nullable
    public static ResolvedWeapon ofSpell(@Nullable AbstractSpell spell) {
        if (spell == null || spell == SpellRegistry.none()) {
            return null;
        }
        ResourceLocation id = spell.getSpellResource();
        if (id == null) {
            return null;
        }
        return ResolvedWeapon.of(WeaponKeys.PROVIDER_IRONS_SPELLS, id, typeOf(spell.getSchoolType()));
    }

    // 学派 ID 的冒号在武器键里有别的含义，换成点号；客户端反过来解析时把第一个点换回冒号
    public static String typeOf(@Nullable SchoolType school) {
        if (school == null || school.getId() == null) {
            return WeaponKeys.TYPE_UNKNOWN;
        }
        return school.getId().getNamespace() + "." + school.getId().getPath();
    }

    @Nullable
    public static ResourceLocation schoolIdOf(String type) {
        int dot = type.indexOf('.');
        if (dot <= 0 || dot + 1 >= type.length()) {
            return null;
        }
        return ResourceLocation.tryParse(type.substring(0, dot) + ":" + type.substring(dot + 1));
    }

    public static void catalog(List<WeaponCatalog.Entry> out) {
        // 直接遍历注册表：按注册编号的顺序，和武器清单其余部分同一个口径
        for (AbstractSpell spell : SpellRegistry.REGISTRY) {
            if (spell == null || spell == SpellRegistry.none() || !spell.isEnabled()) {
                continue;
            }
            ResolvedWeapon weapon = ofSpell(spell);
            if (weapon == null) {
                continue;
            }
            out.add(new WeaponCatalog.Entry(weapon, () -> {
                ItemStack scroll = new ItemStack(ItemRegistry.SCROLL.get());
                ISpellContainer.createScrollContainer(spell, spell.getMaxLevel(), scroll);
                return List.of(scroll);
            }));
        }
    }

    // 够不够蓝的判断和显示都要用这个值；按原价判断的话，省蓝的特化付得起折后价却放不出，加价的特化则免掉了多出来的代价
    public static int effectiveManaCost(@Nullable Player player, @Nullable AbstractSpell spell, int base) {
        if (player == null || spell == null || base <= 0) {
            return base;
        }
        ResolvedWeapon weapon = ofSpell(spell);
        double factor = SpecializationEffects.forWeapon(player, weapon).manaCost()
                * masteryReductionFactor(player, weapon,
                        SpecializationEffects.snapshotFor(player).spellMasteryManaShare);
        return factor == 1.0D ? base : Math.max(1, (int) Math.round(base * factor));
    }

    // 真正挂冷却走 SpellCombatHandler.cooldownFor（新版经冷却事件、旧版经 Mixin），提示和轮盘上的秒数是另算的，不补这一条界面数字就和实际对不上
    public static int effectiveCooldown(@Nullable Player player, @Nullable AbstractSpell spell, int base) {
        if (player == null || spell == null || base <= 0) {
            return base;
        }
        ResolvedWeapon weapon = ofSpell(spell);
        double factor = SpecializationEffects.forWeapon(player, weapon).spellCooldown()
                * masteryReductionFactor(player, weapon,
                        SpecializationEffects.snapshotFor(player).spellMasteryCooldownShare);
        return factor == 1.0D ? base : Math.max(1, (int) Math.round(base * factor));
    }
}
