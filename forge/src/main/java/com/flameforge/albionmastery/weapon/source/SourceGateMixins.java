package com.flameforge.albionmastery.weapon.source;

import javax.annotation.Nullable;
import java.util.Set;

/**
 * Mixin 插件的放行判断，各平台的插件只负责装上 {@link SourceEnvironment} 再转调这里。
 *
 * <p>两层：一是 Mixin 自己点名了版本档的（{@link SourceRule#mixinOnlyIn}），来源要启用且当前档在名单里；
 * 二是按目标类的包前缀找到来源（多条对上取最长），来源要启用、附带要求的模组也都装着。
 * 不归任何来源的目标（原版、加载器）一律放行。
 */
public final class SourceGateMixins {

    private static final String MIXIN_PACKAGE = "com.flameforge.albionmastery.mixin.";

    private SourceGateMixins() {
    }

    public static boolean shouldApply(String targetClassName, String mixinClassName) {
        String mixinName = mixinClassName.startsWith(MIXIN_PACKAGE)
                ? mixinClassName.substring(MIXIN_PACKAGE.length())
                : mixinClassName;

        for (SourceRule rule : SourceGate.rules()) {
            Set<String> tiers = rule.mixinTiers().get(mixinName);
            if (tiers == null) {
                continue;
            }
            String tier = SourceGate.tier(rule.id());
            if (tier == null || !tiers.contains(tier)) {
                return false;
            }
        }

        SourceRule.TargetPrefix match = longestPrefix(targetClassName);
        if (match == null) {
            return true;
        }
        if (!SourceGate.isEnabled(match.rule().id())) {
            return false;
        }
        for (String modId : match.alsoRequired()) {
            if (!SourceGate.isModPresent(modId)) {
                return false;
            }
        }
        return true;
    }

    @Nullable
    private static SourceRule.TargetPrefix longestPrefix(String targetClassName) {
        SourceRule.TargetPrefix best = null;
        for (SourceRule rule : SourceGate.rules()) {
            for (SourceRule.TargetPrefix prefix : rule.targetPrefixes()) {
                if (targetClassName.startsWith(prefix.prefix())
                        && (best == null || prefix.prefix().length() > best.prefix().length())) {
                    best = prefix;
                }
            }
        }
        return best;
    }
}
