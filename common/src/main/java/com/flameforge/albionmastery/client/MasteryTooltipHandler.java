package com.flameforge.albionmastery.client;

import com.flameforge.albionmastery.client.screen.MasteryScreen;
import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.mastery.MasteryHelper;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.mastery.spec.SpecTerms;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.client.weapon.ClientWeaponRegistry;
import com.flameforge.albionmastery.client.weapon.WeaponEntry;
import com.flameforge.albionmastery.client.weapon.ClientSources;
import com.flameforge.albionmastery.weapon.source.ClientSourceAdapter;
import com.flameforge.albionmastery.mastery.armor.ArmorSpecs;
import com.flameforge.albionmastery.weapon.compat.ArmorSupport;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import com.flameforge.albionmastery.platform.Platform;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import java.util.Map;
import javax.annotation.Nullable;
import java.util.Set;
import java.util.HashSet;
import java.util.LinkedHashMap;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

// 拔刀剑的锚点靠语言键前缀认，不匹配中文文本：玩家换语言、附属包改措辞就失灵。TACZ 枪械不走这里，提示是自绘组件，专精信息由 ClientGunTooltipMixin 单独画。
// 不缩进、不加装饰符号：字体不等宽，空格凑不齐列，「▍」「◆」要走 unifont 回退、宽度对不上。配色不用 ChatFormatting，用和专精界面同一套金褐色系。
public final class MasteryTooltipHandler {

    private static final String SEPARATOR = " · ";

    private static final int COLOR_LABEL = 0x9C8E70;

    private static final int COLOR_MUTED = 0x7A6E56;

    private static final int COLOR_WARN = 0xE08A3C;

    // 拔刀剑（Resharped）的 appendSwordType 按刀的状态往提示里加 slashblade.sword_type.bewitched（妖）/ .enchanted（印）/ .noname（封）之一，
    // 封印状态（SEALED）的刀什么都不加。
    private static final String SLASHBLADE_SWORD_TYPE_PREFIX = "slashblade.sword_type.";

    private MasteryTooltipHandler() {
    }

    public static void appendTooltip(ItemStack stack, List<Component> lines) {
        if (!MasteryConfig.CLIENT.showMasteryTooltip.get()) {
            return;
        }
        if (stack.isEmpty()) {
            return;
        }

        ResolvedWeapon weapon = MasteryClientBonus.resolve(stack);
        if (weapon == null || WeaponKeys.PROVIDER_TACZ_GUN.equals(weapon.providerId())) {
            return;
        }

        MasteryConfig.Snapshot snapshot = ClientMasteryCache.snapshot();
        MasteryHelper.Bonus bonus = MasteryHelper.computeBonus(
                ClientMasteryCache.data(), weapon, snapshot);
        boolean trained = isTrained(bonus);

        List<ResolvedWeapon> parts = List.of();
        boolean ars = false;
        for (ClientSourceAdapter source : ClientSources.all()) {
            List<ResolvedWeapon> found = source.tooltipParts(stack);
            if (found != null) {
                parts = found;
                ars = source.tooltipPartsAreGlyphs();
                break;
            }
        }
        List<Component> spellBlock = new ArrayList<>(parts.size());
        boolean spellTrained = false;
        for (ResolvedWeapon part : parts) {
            MasteryHelper.Bonus partBonus = MasteryClientBonus.bonusFor(part);
            if (partBonus == null) {
                continue;
            }
            spellTrained |= isTrained(partBonus);
            spellBlock.add(ars ? partLine(part, partBonus, snapshot.maxLevel)
                    : spellLine(part, partBonus, snapshot.maxLevel));
        }

        if (isSpellProvider(weapon.providerId())) {
            // 纯魔法书、卷轴、法杖：resolve 拿到的是第一个法术，它没练过就整块不显示
            if (trained && !spellBlock.isEmpty()) {
                lines.addAll(Math.min(1, lines.size()), spellBlock);
            }
            return;
        }

        // 先攒成一小块再整体插入：逐行 add(index) 要自己维护偏移量，容易插错位置
        List<Component> block = new ArrayList<>(4 + spellBlock.size());
        if (trained) {
            addWeaponLines(block, bonus, snapshot.maxLevel, weapon.providerId());
            if (WeaponKeys.PROVIDER_ARMOR.equals(weapon.providerId())) {
                addArmorLines(lines, block, stack, weapon, snapshot);
            }
        }
        // 奥术铁砧附过法术的剑、魔艺的附魔师之剑：击杀经验武器和法术两边都发，
        // 武器自己那几行在前、法术行接在后面。只显示法术的话，玩家会以为武器不涨经验
        if (spellTrained) {
            block.addAll(spellBlock);
        }
        if (!block.isEmpty()) {
            lines.addAll(insertIndex(lines, weapon.providerId()), block);
        }
    }

    private static void addWeaponLines(List<Component> block, MasteryHelper.Bonus bonus, int maxLevel,
                                       String providerId) {
        block.add(MasteryFlair.titleLine(bonus, maxLevel));

        if (MasteryConfig.CLIENT.detailedTooltip.get()) {
            // 明细两行，每行两项。四项各占一行会把提示拉得老长，挤成一行又看不清
            block.add(detailPair(
                    "tooltip.albionmastery.detail_overall", bonus.overallLevel(), bonus.fromOverall(),
                    SpecTerms.bySource("tooltip.albionmastery.detail_type", providerId), bonus.typeLevel(), bonus.fromType()));
            block.add(detailPair(
                    SpecTerms.bySource("tooltip.albionmastery.detail_self", providerId), bonus.weaponLevel(), bonus.fromSelf(),
                    SpecTerms.bySource("tooltip.albionmastery.detail_others", providerId), bonus.typeLevelSum(), bonus.fromOthers()));
        }
        if (bonus.capped()) {
            block.add(text("tooltip.albionmastery.capped", COLOR_WARN));
        }
    }

    // raw 是放大的原始量，显示成什么单位看并进去的那一行
    private record ArmorExtra(Holder<Attribute> attribute, int operation, double raw) {

        double shown(boolean percent) {
            if (percent) {
                return this.raw * 100.0D;
            }
            // 原版提示框里击退抗性按 ×10 显示
            return this.raw * (this.attribute.is(Attributes.KNOCKBACK_RESISTANCE) ? 10.0D : 1.0D);
        }
    }

    // 专精放大的量直接并进原版那行（「+6 护甲值」→「+10.1 护甲值（专精 +4.1）」）；
    // 原版那行找不到（提示框被改过）时单独补一行
    private static void addArmorLines(List<Component> lines, List<Component> block, ItemStack stack,
                                      ResolvedWeapon piece, MasteryConfig.Snapshot snapshot) {
        LocalPlayer player = Minecraft.getInstance().player;
        EquipmentSlot slot = ArmorSupport.slotOf(stack);
        if (player == null || slot == null) {
            return;
        }
        double ratio = ArmorSpecs.bonusRatio(player, ClientMasteryCache.data(), snapshot, piece,
                ArmorSpecs.values(player));
        if (ratio <= 0.0D) {
            return;
        }
        Map<String, ArmorExtra> extras = new LinkedHashMap<>();
        for (ItemAttributeModifiers.Entry entry : Platform.get().attributeModifiers(stack).modifiers()) {
            AttributeModifier modifier = entry.modifier();
            if (!entry.slot().test(slot) || ArmorSupport.isSpeed(entry.attribute()) || modifier.amount() <= 0.0D) {
                continue;
            }
            int operation = modifier.operation().id();
            extras.merge(entry.attribute().value().getDescriptionId() + "#" + operation,
                    new ArmorExtra(entry.attribute(), operation, modifier.amount() * ratio),
                    (x, y) -> new ArmorExtra(x.attribute(), x.operation(), x.raw() + y.raw()));
        }
        Set<Integer> used = new HashSet<>();
        for (ArmorExtra extra : extras.values()) {
            int index = findAttributeLine(lines, extra, used);
            if (index >= 0) {
                boolean percent = isPercentLine(lines.get(index), extra.operation());
                String amount = ItemAttributeModifiers.ATTRIBUTE_MODIFIER_FORMAT.format(extra.shown(percent));
                if ("0".equals(amount)) {
                    continue;
                }
                Component merged = mergedLine(lines.get(index), extra.shown(percent), bonusTag(amount, percent));
                if (merged != null) {
                    used.add(index);
                    lines.set(index, merged);
                    continue;
                }
            }
            boolean percent = extra.operation() != 0;
            String amount = ItemAttributeModifiers.ATTRIBUTE_MODIFIER_FORMAT.format(extra.shown(percent));
            if ("0".equals(amount)) {
                continue;
            }
            Component tag = bonusTag(amount, percent);
            block.add(Component.translatable("attribute.modifier.plus." + extra.operation(), amount,
                    Component.translatable(extra.attribute().value().getDescriptionId()))
                    .withStyle(ChatFormatting.BLUE).append(tag));
        }
    }

    private static Component bonusTag(String amount, boolean percent) {
        return Component.translatable("tooltip.albionmastery.armor_bonus_part", "+" + amount + (percent ? "%" : ""))
                .withStyle(color(COLOR_MUTED));
    }

    // NeoForge 把击退抗性这类 0~1 的加法属性也写成百分比
    private static boolean isPercentLine(Component line, int operation) {
        if (line.getContents() instanceof TranslatableContents contents && "neoforge.modifier.plus".equals(contents.getKey())
                && contents.getArgs()[0] instanceof Component value
                && value.getContents() instanceof TranslatableContents valueKey) {
            return "neoforge.value.percent".equals(valueKey.getKey());
        }
        return operation != 0;
    }

    // 原版写成 attribute.modifier.plus.N，NeoForge 改写成 neoforge.modifier.plus + neoforge.value.flat / percent
    private static int findAttributeLine(List<Component> lines, ArmorExtra extra, Set<Integer> used) {
        String vanilla = "attribute.modifier.plus." + extra.operation();
        for (int i = 0; i < lines.size(); i++) {
            if (used.contains(i) || !(lines.get(i).getContents() instanceof TranslatableContents contents)
                    || contents.getArgs().length != 2) {
                continue;
            }
            boolean match = vanilla.equals(contents.getKey())
                    || ("neoforge.modifier.plus".equals(contents.getKey())
                    && contents.getArgs()[0] instanceof Component value
                    && value.getContents() instanceof TranslatableContents valueKey
                    && (valueKey.getKey().equals("neoforge.value.percent")
                    || extra.operation() == 0 && valueKey.getKey().equals("neoforge.value.flat")));
            if (match && contents.getArgs()[1] instanceof Component name
                    && name.getContents() instanceof TranslatableContents id
                    && id.getKey().equals(extra.attribute().value().getDescriptionId())) {
                return i;
            }
        }
        return -1;
    }

    @Nullable
    private static Component mergedLine(Component line, double extra, Component tag) {
        TranslatableContents contents = (TranslatableContents) line.getContents();
        Object arg = contents.getArgs()[0];
        Object newArg;
        if (arg instanceof Component value && value.getContents() instanceof TranslatableContents valueKey
                && valueKey.getArgs().length == 1) {
            double base = parseAmount(valueKey.getArgs()[0]);
            if (Double.isNaN(base)) {
                return null;
            }
            newArg = Component.translatable(valueKey.getKey(), ItemAttributeModifiers.ATTRIBUTE_MODIFIER_FORMAT.format(base + extra))
                    .withStyle(value.getStyle());
        } else {
            double base = parseAmount(arg);
            if (Double.isNaN(base)) {
                return null;
            }
            newArg = ItemAttributeModifiers.ATTRIBUTE_MODIFIER_FORMAT.format(base + extra);
        }
        MutableComponent merged = Component.translatable(contents.getKey(), newArg, contents.getArgs()[1])
                .withStyle(line.getStyle());
        for (Component sibling : line.getSiblings()) {
            merged.append(sibling);
        }
        return merged.append(tag);
    }

    private static double parseAmount(Object arg) {
        String text = arg instanceof Component component ? component.getString() : String.valueOf(arg);
        try {
            return ItemAttributeModifiers.ATTRIBUTE_MODIFIER_FORMAT.parse(text).doubleValue();
        } catch (java.text.ParseException | RuntimeException e) {
            return Double.NaN;
        }
    }

    private static boolean isTrained(MasteryHelper.Bonus bonus) {
        return bonus.total() > 0.0D || bonus.weaponLevel() > 0;
    }

    private static boolean isSpellProvider(String providerId) {
        return WeaponKeys.PROVIDER_IRONS_SPELLS.equals(providerId)
                || WeaponKeys.PROVIDER_ARS_NOUVEAU.equals(providerId);
    }

    private static Component partLine(ResolvedWeapon part, MasteryHelper.Bonus bonus, int maxLevel) {
        WeaponEntry entry = ClientWeaponRegistry.weaponByKey(part.weaponKey());
        Component name = entry != null ? entry.displayName()
                : Component.literal(part.weaponId().toString());
        return namedLine(name, bonus, maxLevel);
    }

    private static Component spellLine(ResolvedWeapon spell, MasteryHelper.Bonus bonus, int maxLevel) {
        String nameKey = "spell." + spell.weaponId().getNamespace() + "." + spell.weaponId().getPath();
        return namedLine(Component.translatable(nameKey), bonus, maxLevel);
    }

    private static Component namedLine(Component name, MasteryHelper.Bonus bonus, int maxLevel) {
        return name.copy().withStyle(color(COLOR_LABEL))
                .append(literal(SEPARATOR, COLOR_MUTED))
                .append(MasteryFlair.titleLine(bonus, maxLevel));
    }

    private static Component detailPair(String leftKey, int leftLevel, double leftValue,
                                        String rightKey, int rightLevel, double rightValue) {
        return detailPart(leftKey, leftLevel, leftValue)
                .append(literal(SEPARATOR, COLOR_MUTED))
                .append(detailPart(rightKey, rightLevel, rightValue));
    }

    private static MutableComponent detailPart(String key, int level, double value) {
        return Component.translatable(key, level).withStyle(color(COLOR_MUTED))
                .append(literal(" " + MasteryScreen.formatPercent(value), COLOR_LABEL));
    }

    private static MutableComponent text(String key, int rgb) {
        return Component.translatable(key).withStyle(color(rgb));
    }

    private static MutableComponent literal(String value, int rgb) {
        return Component.literal(value).withStyle(color(rgb));
    }

    // 传 24 位 RGB，不是界面调色板里带透明度的 ARGB：多出来的高 8 位会被当成颜色值的一部分，算出来的颜色是错的。
    private static Style color(int rgb) {
        return Style.EMPTY.withColor(TextColor.fromRgb(rgb));
    }

    // 拔刀剑接在刀型那一行下面，封印状态的刀没有这一行就退回名字下面；其它武器一律接在名字下面。
    // 直接 add 会落到属性栏、附魔、模组名之后，按住 Shift 展开属性时更是被顶到最下面。
    private static int insertIndex(List<Component> lines, String providerId) {
        if (WeaponKeys.PROVIDER_SLASHBLADE.equals(providerId)) {
            for (int i = 0; i < lines.size(); i++) {
                if (isFrom(lines.get(i), SLASHBLADE_SWORD_TYPE_PREFIX)) {
                    return i + 1;
                }
            }
        }
        return Math.min(1, lines.size());
    }

    // 连子组件一起看：有些行是「标签 + 数值」拼起来的，只看最外层会漏掉
    private static boolean isFrom(Component component, String keyPrefix) {
        if (component.getContents() instanceof TranslatableContents translatable
                && translatable.getKey().startsWith(keyPrefix)) {
            return true;
        }
        for (Component sibling : component.getSiblings()) {
            if (isFrom(sibling, keyPrefix)) {
                return true;
            }
        }
        return false;
    }
}
