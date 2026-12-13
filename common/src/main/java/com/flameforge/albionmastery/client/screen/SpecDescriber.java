package com.flameforge.albionmastery.client.screen;

import com.flameforge.albionmastery.config.SpecializationValues;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.source.SourceGate;
import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.flameforge.albionmastery.weapon.source.rules.SuperbWarfareRules;
import net.minecraft.ChatFormatting;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

// 按服务端下发的数值生成，显示的永远是实际生效的数（服主改了配置也跟着变），加维度只要在这里登记一行
// 同一维度在不同来源上用各自模组的叫法：先找 spec_stat.<来源>.<项>，没有再用通用的 spec_stat.<项>；倍率小于 2 写百分比，2 倍及以上写「×2.5」，比「+150%」好读
public final class SpecDescriber {

    private static final String STAT = "gui.albionmastery.spec_stat.";

    private static final String DESC = "gui.albionmastery.spec_desc.";

    private static final String SHORT = "gui.albionmastery.spec_short.";

    private static final Set<String> LOWER_IS_BETTER = Set.of(
            "reloadTime", "attackInterval", "durability", "manaCost", "spellCooldown", "castTime",
            "gunVolume", "recoil", "adsTime", "hipSpread", "aimSpread", "drawTime", "boltTime", "sprintTime",
            "damageTaken", "abilityCooldown", "elementalTaken");

    // 不直接遍历 SpecializationValues.KEYS：那张表的顺序是网络协议，只能往后追加，新加的枪械项全挤在最后
    // 这里按伤害、条件伤害、弹药、手感、其他的顺序排
    private static final List<String> MULTIPLIERS = List.of(
            "damage", "summonedDamage", "directDamage", "saDamage",
            "vsPlayerDamage", "vsMobDamage", "armoredDamage", "unarmoredDamage",
            "headShotDamage", "bodyShotDamage", "firstShotDamage", "ricochetDamage", "effectDamage",
            "abilityDamage",
            "fireRate", "magazine", "reloadTime", "bulletSpeed",
            "recoil", "adsTime", "hipSpread", "aimSpread", "drawTime", "boltTime", "sprintTime",
            "attackInterval", "reach", "knockback", "drawSpeed", "castTime", "spellCooldown", "abilityCooldown", "manaCost",
            "damageTaken", "elementalTaken", "armorBase", "moveSpeed", "gunVolume", "durability", "soulGain", "xpGain");

    private static final double EPSILON = 1.0E-6D;

    // Superb Warfare 的手感类项靠 Mixin，只在 0.8.9.2 档应用；别的版本上照写数值，另标一句不生效
    private static final Set<String> SW_HANDLING = Set.of(
            "fireRate", "magazine", "reloadTime", "boltTime", "recoil", "hipSpread", "aimSpread", "gunVolume");

    private static final String INACTIVE = STAT + "inactive_version";
    private static final String INACTIVE_FALLBACK = "(not active in this version)";

    private SpecDescriber() {
    }

    public static Lines describe(SpecializationValues values, String sourceId) {
        List<Component> gains = new ArrayList<>();
        List<Component> costs = new ArrayList<>();

        for (String key : MULTIPLIERS) {
            double value = values.value(key);
            if (isNeutral(value, 1.0D)) {
                continue;
            }
            boolean better = LOWER_IS_BETTER.contains(key) ? value < 1.0D : value > 1.0D;
            MutableComponent line = Component.translatable(localized(STAT, sourceId, key))
                    .append(" " + formatMultiplier(value));
            if (inactiveHere(sourceId, key)) {
                line.append(" ").append(Component.translatableWithFallback(INACTIVE, INACTIVE_FALLBACK)
                        .withStyle(ChatFormatting.GRAY));
            }
            (better ? gains : costs).add(line);
        }

        if (values.critChance() > EPSILON && values.critDamage() > 1.0D + EPSILON) {
            gains.add(Component.translatable(localized(DESC, sourceId, "crit"),
                    formatPercent(values.critChance()), "×" + formatNumber(values.critDamage())));
        }
        addConditional(gains, costs, sourceId, "near", values.nearDamage());
        addConditional(gains, costs, sourceId, "far", values.farDamage());
        addConditional(gains, costs, sourceId, "last_round", values.lastRoundDamage());
        if (!isNeutral(values.executeDamage(), 1.0D)) {
            (values.executeDamage() > 1.0D ? gains : costs).add(Component.translatable(DESC + "execute",
                    formatPercent(values.executeThreshold()), formatMultiplier(values.executeDamage())));
        }
        if (!isNeutral(values.backstabDamage(), 1.0D)) {
            (values.backstabDamage() > 1.0D ? gains : costs).add(Component.translatable(DESC + "backstab",
                    formatMultiplier(values.backstabDamage())));
        }
        if (!isNeutral(values.freshDamage(), 1.0D)) {
            (values.freshDamage() > 1.0D ? gains : costs).add(Component.translatable(DESC + "fresh",
                    formatMultiplier(values.freshDamage())));
        }
        if (!isNeutral(values.desperationDamage(), 1.0D)) {
            double floor = Math.min(values.desperationFloor(), values.desperationThreshold());
            (values.desperationDamage() > 1.0D ? gains : costs).add(Component.translatable(DESC + "desperation",
                    formatPercent(values.desperationThreshold()), formatPercent(floor),
                    formatMultiplier(values.desperationDamage())));
        }
        if (values.hasCombo()) {
            gains.add(Component.translatable(DESC + "combo",
                    formatPercent(values.comboStep()), (int) Math.round(values.comboMax())));
        }
        if (values.hasFrenzy()) {
            gains.add(Component.translatable(DESC + "frenzy",
                    formatPercent(values.frenzyStep()), (int) Math.round(values.frenzyMax())));
        }
        if (values.killHeal() > EPSILON) {
            gains.add(Component.translatable(DESC + "kill_heal", formatPercent(values.killHeal())));
        }
        addChance(gains, sourceId, "ignite", values.igniteChance());
        addChance(gains, sourceId, "slow", values.slowChance());
        addChance(gains, sourceId, "weaken", values.weakenChance());
        if (values.lifeSteal() > EPSILON) {
            gains.add(Component.translatable(DESC + "life_steal", formatPercent(values.lifeSteal())));
        }
        if (values.killRefill() > EPSILON) {
            gains.add(Component.translatable(DESC + "kill_refill", formatPercent(values.killRefill())));
        }
        if (values.ammoSave() > EPSILON) {
            gains.add(Component.translatable(localized(DESC, sourceId, "ammo_save"), formatPercent(values.ammoSave())));
        }
        int pierce = (int) Math.round(values.pierce());
        if (pierce > 0) {
            gains.add(Component.translatable(localized(DESC, sourceId, "pierce"), pierce));
        }
        int ricochet = (int) Math.round(values.ricochet());
        if (ricochet > 0) {
            gains.add(Component.translatable(localized(DESC, sourceId, "ricochet"), ricochet));
        }
        if (!isNeutral(values.seeking(), 0.0D)) {
            (values.seeking() > 0.0D ? gains : costs).add(Component.translatable(localized(DESC, sourceId, "seeking"),
                    formatSigned(values.seeking())));
        }
        if (!isNeutral(values.blowback(), 0.0D)) {
            (values.blowback() < 0.0D ? gains : costs).add(Component.translatable(localized(DESC, sourceId, "blowback"),
                    formatSigned(values.blowback())));
        }
        int spellLevel = (int) Math.round(values.spellLevel());
        if (spellLevel > 0) {
            gains.add(Component.translatable(DESC + "spell_level", spellLevel));
        }
        if (values.doubleCast() > EPSILON) {
            gains.add(Component.translatable(DESC + "double_cast", formatPercent(values.doubleCast())));
        }
        for (Entry entry : armorEntries(values)) {
            if (entry.full() != null && !gains.contains(entry.full())) {
                gains.add(entry.full());
            }
        }
        return new Lines(gains, costs);
    }

    // 合成句拆成几项短名字（暴击拆成「暴击率」「暴击伤害」，斩杀只留「斩杀伤害」），血线这类机制参数放进 Entry.full() 的整句里，悬停时再看
    // 项的顺序和 describe 一致
    public static Entries entries(SpecializationValues values, String sourceId) {
        List<Entry> gains = new ArrayList<>();
        List<Entry> costs = new ArrayList<>();
        for (String key : MULTIPLIERS) {
            double value = values.value(key);
            if (isNeutral(value, 1.0D)) {
                continue;
            }
            boolean better = LOWER_IS_BETTER.contains(key) ? value < 1.0D : value > 1.0D;
            // 不生效的项在详情的整句区补一句，卡片上的名字和数值不变
            Component full = inactiveHere(sourceId, key)
                    ? Component.translatable(localized(STAT, sourceId, key))
                            .append(" " + formatMultiplier(value) + " ")
                            .append(Component.translatableWithFallback(INACTIVE, INACTIVE_FALLBACK))
                    : null;
            (better ? gains : costs).add(new Entry(I18n.get(localized(STAT, sourceId, key)),
                    formatMultiplier(value), full));
        }
        if (values.critChance() > EPSILON && values.critDamage() > 1.0D + EPSILON) {
            Component full = Component.translatable(localized(DESC, sourceId, "crit"),
                    formatPercent(values.critChance()), "×" + formatNumber(values.critDamage()));
            gains.add(new Entry(shortName(sourceId, "crit_chance"), formatPercent(values.critChance()), full));
            gains.add(new Entry(shortName(sourceId, "crit_damage"), "×" + formatNumber(values.critDamage()), full));
        }
        addConditionalEntry(gains, costs, sourceId, "near", values.nearDamage());
        addConditionalEntry(gains, costs, sourceId, "far", values.farDamage());
        addConditionalEntry(gains, costs, sourceId, "last_round", values.lastRoundDamage());
        if (!isNeutral(values.executeDamage(), 1.0D)) {
            (values.executeDamage() > 1.0D ? gains : costs).add(new Entry(shortName(sourceId, "execute"),
                    formatMultiplier(values.executeDamage()), Component.translatable(DESC + "execute",
                    formatPercent(values.executeThreshold()), formatMultiplier(values.executeDamage()))));
        }
        if (!isNeutral(values.backstabDamage(), 1.0D)) {
            (values.backstabDamage() > 1.0D ? gains : costs).add(new Entry(shortName(sourceId, "backstab"),
                    formatMultiplier(values.backstabDamage()), Component.translatable(DESC + "backstab",
                    formatMultiplier(values.backstabDamage()))));
        }
        if (!isNeutral(values.freshDamage(), 1.0D)) {
            (values.freshDamage() > 1.0D ? gains : costs).add(new Entry(shortName(sourceId, "fresh"),
                    formatMultiplier(values.freshDamage()), Component.translatable(DESC + "fresh",
                    formatMultiplier(values.freshDamage()))));
        }
        if (!isNeutral(values.desperationDamage(), 1.0D)) {
            double floor = Math.min(values.desperationFloor(), values.desperationThreshold());
            (values.desperationDamage() > 1.0D ? gains : costs).add(new Entry(shortName(sourceId, "desperation"),
                    formatMultiplier(values.desperationDamage()), Component.translatable(DESC + "desperation",
                    formatPercent(values.desperationThreshold()), formatPercent(floor),
                    formatMultiplier(values.desperationDamage()))));
        }
        if (values.hasCombo()) {
            Component full = Component.translatable(DESC + "combo",
                    formatPercent(values.comboStep()), (int) Math.round(values.comboMax()));
            gains.add(new Entry(shortName(sourceId, "combo_step"), "+" + formatPercent(values.comboStep()), full));
            gains.add(new Entry(shortName(sourceId, "combo_max"), stacks(values.comboMax()), full));
        }
        if (values.hasFrenzy()) {
            Component full = Component.translatable(DESC + "frenzy",
                    formatPercent(values.frenzyStep()), (int) Math.round(values.frenzyMax()));
            gains.add(new Entry(shortName(sourceId, "frenzy_step"), "+" + formatPercent(values.frenzyStep()), full));
            gains.add(new Entry(shortName(sourceId, "frenzy_max"), stacks(values.frenzyMax()), full));
        }
        addRatioEntry(gains, sourceId, "kill_heal", values.killHeal());
        addRatioEntry(gains, sourceId, "ignite", values.igniteChance());
        addRatioEntry(gains, sourceId, "slow", values.slowChance());
        addRatioEntry(gains, sourceId, "weaken", values.weakenChance());
        addRatioEntry(gains, sourceId, "life_steal", values.lifeSteal());
        addRatioEntry(gains, sourceId, "kill_refill", values.killRefill());
        addRatioEntry(gains, sourceId, "ammo_save", values.ammoSave());
        int pierce = (int) Math.round(values.pierce());
        if (pierce > 0) {
            gains.add(new Entry(shortName(sourceId, "pierce"), "+" + pierce,
                    Component.translatable(localized(DESC, sourceId, "pierce"), pierce)));
        }
        int ricochet = (int) Math.round(values.ricochet());
        if (ricochet > 0) {
            gains.add(new Entry(shortName(sourceId, "ricochet"), "+" + ricochet,
                    Component.translatable(localized(DESC, sourceId, "ricochet"), ricochet)));
        }
        // 追踪力度、人物反冲是加在枪自己的数上的，写成带符号的数而不是百分比；反冲是越小越好
        if (!isNeutral(values.seeking(), 0.0D)) {
            (values.seeking() > 0.0D ? gains : costs).add(new Entry(shortName(sourceId, "seeking"),
                    formatSigned(values.seeking()),
                    Component.translatable(localized(DESC, sourceId, "seeking"), formatSigned(values.seeking()))));
        }
        if (!isNeutral(values.blowback(), 0.0D)) {
            (values.blowback() < 0.0D ? gains : costs).add(new Entry(shortName(sourceId, "blowback"),
                    formatSigned(values.blowback()),
                    Component.translatable(localized(DESC, sourceId, "blowback"), formatSigned(values.blowback()))));
        }
        int spellLevel = (int) Math.round(values.spellLevel());
        if (spellLevel > 0) {
            gains.add(new Entry(shortName(sourceId, "spell_level"), "+" + spellLevel, null));
        }
        addRatioEntry(gains, sourceId, "double_cast", values.doubleCast());
        gains.addAll(armorEntries(values));
        return new Entries(gains, costs);
    }

    // 防具特化的机制项，都是好处；代价走上面的倍率表（受到伤害、耐久消耗、基础加成）
    private static List<Entry> armorEntries(SpecializationValues values) {
        List<Entry> out = new ArrayList<>();
        int scarMax = (int) Math.round(values.scarMax());
        if (values.scarArmor() > EPSILON && scarMax > 0) {
            Component full = Component.translatable(DESC + "scars", formatPercent(values.scarArmor()), scarMax);
            out.add(new Entry(I18n.get(SHORT + "scar_step"), "+" + formatPercent(values.scarArmor()), full));
            out.add(new Entry(I18n.get(SHORT + "scar_max"), stacks(scarMax), full));
        }
        if (values.guardReduction() > EPSILON) {
            out.add(new Entry(I18n.get(SHORT + "guard"), "−" + formatPercent(values.guardReduction()),
                    Component.translatable(DESC + "guard", formatPercent(values.guardReduction()))));
        }
        if (values.guardKnockback() > EPSILON) {
            out.add(new Entry(I18n.get(SHORT + "guard_knockback"), "−" + formatPercent(values.guardKnockback()),
                    Component.translatable(DESC + "guard_knockback", formatPercent(values.guardKnockback()))));
        }
        if (values.dodgeChance() > EPSILON) {
            Component full = values.dodgeArmorLimit() > EPSILON
                    ? Component.translatable(DESC + "dodge_limited", formatNumber(values.dodgeArmorLimit()),
                            formatPercent(values.dodgeChance()))
                    : Component.translatable(DESC + "dodge", formatPercent(values.dodgeChance()));
            out.add(new Entry(I18n.get(SHORT + "dodge"), formatPercent(values.dodgeChance()), full));
        }
        if (values.lastStandCooldown() > EPSILON) {
            String seconds = formatNumber(values.lastStandCooldown());
            out.add(new Entry(I18n.get(SHORT + "last_stand"), I18n.get(SHORT + "seconds", seconds),
                    Component.translatable(DESC + "last_stand", seconds)));
        }
        if (values.emberShield() > EPSILON) {
            out.add(new Entry(I18n.get(SHORT + "ember_shield"), I18n.get(SHORT + "of_health", formatPercent(values.emberShield())),
                    Component.translatable(DESC + "ember_shield", formatPercent(values.emberShield()))));
        }
        if (values.thornsReflect() > EPSILON) {
            out.add(new Entry(I18n.get(SHORT + "thorns"), formatPercent(values.thornsReflect()),
                    Component.translatable(DESC + "thorns", formatPercent(values.thornsReflect()))));
        }
        if (values.quakeDamage() > EPSILON) {
            out.add(new Entry(I18n.get(SHORT + "quake"), I18n.get(SHORT + "of_health", formatPercent(values.quakeDamage())),
                    Component.translatable(DESC + "quake", formatPercent(values.quakeDamage()))));
        }
        if (!isNeutral(values.revengeDamage(), 1.0D) && values.revengeDamage() > 1.0D) {
            out.add(new Entry(I18n.get(SHORT + "revenge"), formatMultiplier(values.revengeDamage()),
                    Component.translatable(DESC + "revenge", formatMultiplier(values.revengeDamage()))));
        }
        if (!isNeutral(values.resonance(), 1.0D) && values.resonance() > 1.0D) {
            out.add(new Entry(I18n.get(SHORT + "resonance"), formatMultiplier(values.resonance()),
                    Component.translatable(DESC + "resonance", formatMultiplier(values.resonance()))));
        }
        return out;
    }

    private static void addConditionalEntry(List<Entry> gains, List<Entry> costs, String sourceId, String key,
                                            double multiplier) {
        if (isNeutral(multiplier, 1.0D)) {
            return;
        }
        (multiplier > 1.0D ? gains : costs).add(new Entry(shortName(sourceId, key), formatMultiplier(multiplier),
                Component.translatable(localized(DESC, sourceId, key), formatMultiplier(multiplier))));
    }

    private static void addRatioEntry(List<Entry> gains, String sourceId, String key, double ratio) {
        if (ratio > EPSILON) {
            gains.add(new Entry(shortName(sourceId, key), formatPercent(ratio),
                    Component.translatable(localized(DESC, sourceId, key), formatPercent(ratio))));
        }
    }

    private static boolean inactiveHere(String sourceId, String key) {
        return WeaponKeys.PROVIDER_SUPERBWARFARE_GUN.equals(sourceId) && SW_HANDLING.contains(key)
                && SourceGate.isEnabled(SourceGateRules.SUPERB_WARFARE)
                && !SuperbWarfareRules.TIER_08892.equals(SourceGate.tier(SourceGateRules.SUPERB_WARFARE));
    }

    private static String shortName(String sourceId, String key) {
        return I18n.get(localized(SHORT, sourceId, key));
    }

    private static String stacks(double count) {
        return I18n.get(SHORT + "stacks", (int) Math.round(count));
    }

    private static void addConditional(List<Component> gains, List<Component> costs, String sourceId,
                                       String key, double multiplier) {
        if (isNeutral(multiplier, 1.0D)) {
            return;
        }
        (multiplier > 1.0D ? gains : costs).add(Component.translatable(localized(DESC, sourceId, key),
                formatMultiplier(multiplier)));
    }

    private static void addChance(List<Component> gains, String sourceId, String key, double chance) {
        if (chance > EPSILON) {
            gains.add(Component.translatable(localized(DESC, sourceId, key), formatPercent(chance)));
        }
    }

    private static String localized(String prefix, String sourceId, String key) {
        String specific = prefix + sourceId + "." + key;
        return I18n.exists(specific) ? specific : prefix + key;
    }

    public static String formatMultiplier(double multiplier) {
        if (multiplier >= 2.0D - EPSILON) {
            return "×" + formatNumber(multiplier);
        }
        double percent = (multiplier - 1.0D) * 100.0D;
        return (percent >= 0.0D ? "+" : "−") + formatNumber(Math.abs(percent)) + "%";
    }

    // 保留两位小数：这两项的量级在 0.1 上下，只留一位的话 Lv1 到 Lv5 全显示成同一个数
    public static String formatSigned(double amount) {
        return (amount >= 0.0D ? "+" : "−") + String.format(Locale.ROOT, "%.2f", Math.abs(amount));
    }

    public static String formatPercent(double ratio) {
        return formatNumber(ratio * 100.0D) + "%";
    }

    private static String formatNumber(double value) {
        double rounded = Math.round(value * 10.0D) / 10.0D;
        if (Math.abs(rounded - Math.rint(rounded)) < EPSILON) {
            return Long.toString(Math.round(rounded));
        }
        return String.format(Locale.ROOT, "%.1f", rounded);
    }

    private static boolean isNeutral(double value, double neutral) {
        return Math.abs(value - neutral) <= EPSILON;
    }

    public record Entry(String label, String value, @javax.annotation.Nullable Component full) {
    }

    public record Entries(List<Entry> gains, List<Entry> costs) {

        public static final Entries EMPTY = new Entries(List.of(), List.of());

        public boolean isEmpty() {
            return this.gains.isEmpty() && this.costs.isEmpty();
        }

        public int size() {
            return this.gains.size() + this.costs.size();
        }
    }

    public record Lines(List<Component> gains, List<Component> costs) {

        public boolean isEmpty() {
            return this.gains.isEmpty() && this.costs.isEmpty();
        }

        public Component gainLine() {
            return join(this.gains);
        }

        public Component costLine() {
            return join(this.costs);
        }

        private static Component join(List<Component> parts) {
            if (parts.isEmpty()) {
                return null;
            }
            MutableComponent line = Component.empty();
            for (int i = 0; i < parts.size(); i++) {
                if (i > 0) {
                    line.append(Component.translatable(DESC + "separator"));
                }
                line.append(parts.get(i));
            }
            return line;
        }
    }
}
