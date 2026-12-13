package com.flameforge.albionmastery.weapon;

import com.flameforge.albionmastery.config.MasteryConfig;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import com.flameforge.albionmastery.weapon.source.SourceGate;
import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.flameforge.albionmastery.weapon.source.SourceAdapter;
import com.flameforge.albionmastery.weapon.source.SourceRegistry;

import javax.annotation.Nullable;
import java.util.List;
import com.flameforge.albionmastery.weapon.compat.WeaponOverrides;

// 可选依赖：先问 SourceGate 这个来源启没启用，确认了才碰对应的 compat 类
// compat 类直接引用第三方模组的类型，模组缺失时被加载会抛 NoClassDefFoundError，这层守卫不能省
public final class WeaponResolver {

    public static final String LRTACTICAL_MOD_ID = "lrtactical";

    public static final String SLASHBLADE_MOD_ID = "slashblade";

    public static final String IRONS_MOD_ID = "irons_spellbooks";

    public static final String TACZ_MOD_ID = "tacz";

    public static final String ARS_MOD_ID = "ars_nouveau";

    public static final String TCONSTRUCT_MOD_ID = "tconstruct";

    public static final String SWEETMAGIC_MOD_ID = "sweetmagic";

    public static final String IRONS_ARTIFICE_MOD_ID = "irons_artifice";

    private WeaponResolver() {
    }

    public static boolean isLrTacticalLoaded() {
        return SourceGate.isEnabled(SourceGateRules.LRTACTICAL);
    }

    public static boolean isSweetMagicLoaded() {
        return SourceGate.isEnabled(SourceGateRules.SWEETMAGIC);
    }

    public static boolean isTinkersLoaded() {
        return SourceGate.isEnabled(SourceGateRules.TINKERS);
    }

    public static boolean isSlashBladeLoaded() {
        return SourceGate.isEnabled(SourceGateRules.SLASHBLADE);
    }

    public static boolean isArsLoaded() {
        return SourceGate.isEnabled(SourceGateRules.ARS_NOUVEAU);
    }

    public static boolean isTaczLoaded() {
        return SourceGate.isEnabled(SourceGateRules.TACZ);
    }

    public static boolean isIronsArtificeLoaded() {
        return SourceGate.isEnabled(SourceGateRules.IRONS_ARTIFICE);
    }

    public static boolean isIronsLoaded() {
        return SourceGate.isEnabled(SourceGateRules.IRONS);
    }

    // 铁魔法的法术容器（魔法书、卷轴）里可能装好几个法术，击杀经验要每个都发
    public static List<ResolvedWeapon> resolveAll(ItemStack stack) {
        return resolveAll(stack, MasteryConfig.serverSnapshot().splitMeleeByPack);
    }

    public static List<ResolvedWeapon> resolveAll(ItemStack stack, boolean splitMeleeByPack) {
        if (stack.isEmpty()) {
            return List.of();
        }
        List<ResolvedWeapon> spells = containerParts(stack);
        if (spells.isEmpty()) {
            ResolvedWeapon single = resolve(stack, splitMeleeByPack);
            return single == null ? List.of() : List.of(single);
        }
        // 已经拿到法术了，这一趟只问它自己是不是近战 / 弓弩武器，要跳过法术那两个分支：
        // 它们内部会把整份法术 NBT 重新解析一遍，结果还是被丢掉；这是击杀经验的热路径，群体击杀会被乘上去
        ResolvedWeapon single = resolve(stack, splitMeleeByPack, true);
        // 这件物品自己也是近战 / 弓弩武器时（奥术铁砧附过法术的剑）：近战伤害按它那个键放大，经验必须发到同一个键上；
        // 口径不一致的话，武器节点永远涨不了，伤害却按它的等级算
        if (single == null) {
            return spells;
        }
        List<ResolvedWeapon> all = new java.util.ArrayList<>(spells.size() + 1);
        all.add(single);
        all.addAll(spells);
        return List.copyOf(all);
    }

    @Nullable
    public static ResolvedWeapon resolve(ItemStack stack) {
        return resolve(stack, MasteryConfig.serverSnapshot().splitMeleeByPack);
    }

    // 客户端要传服务端下发快照里的值：多人游戏里本地配置和服务端可能不一样，
    // 用本地值会算出对不上的类型键，界面上的类型节点就永远是 0 级
    @Nullable
    public static ResolvedWeapon resolve(ItemStack stack, boolean splitMeleeByPack) {
        return resolve(stack, splitMeleeByPack, false);
    }

    @Nullable
    private static ResolvedWeapon resolve(ItemStack stack, boolean splitMeleeByPack,
                                          boolean skipSpellProviders) {
        if (stack.isEmpty()) {
            return null;
        }

        // 排除表在这里统一拦一道：TACZ、拔刀剑、铁魔法这些是按 NBT 认身份的，
        // 各自的 support 里不查这张表，只在这儿拦才对所有来源都成立
        if (WeaponOverrides.isExcluded(stack.getItem())) {
            return null;
        }

        List<SourceAdapter> adapters = SourceRegistry.adapters();
        for (SourceAdapter adapter : adapters) {
            if (skipSpellProviders && adapter.spellSource()) {
                continue;
            }
            ResolvedWeapon resolved = adapter.resolve(stack, splitMeleeByPack);
            if (resolved != null) {
                return resolved;
            }
        }
        for (SourceAdapter adapter : adapters) {
            ResolvedWeapon resolved = adapter.resolveFallback(stack);
            if (resolved != null) {
                return resolved;
            }
        }
        return null;
    }

    public static List<ResolvedWeapon> containerParts(ItemStack stack) {
        ContainerParts parts = containerPartsOf(stack);
        return parts == null ? List.of() : parts.parts();
    }

    @Nullable
    public static ContainerParts containerPartsOf(ItemStack stack) {
        for (SourceAdapter adapter : SourceRegistry.adapters()) {
            List<ResolvedWeapon> parts = adapter.containerParts(stack);
            if (parts != null) {
                return new ContainerParts(adapter.providerId(), parts);
            }
        }
        return null;
    }

    public record ContainerParts(String providerId, List<ResolvedWeapon> parts) {
    }
}
