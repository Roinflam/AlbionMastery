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

/**
 * 物品提示文本处理器：给所有可专精的武器加同一块专精信息。
 *
 * <p><b>插在哪一行是按武器种类挑的</b>，不是一律塞在物品名下面：
 * <ul>
 *     <li>拔刀剑：紧跟在刀型那一行（「妖」「印」「封」）下面，
 *         也就是排在耀魂数 / 杀敌数 / SA 这些行的前面；</li>
 *     <li>近战附属等其它武器：紧跟在物品名下面。</li>
 * </ul>
 * 锚点靠<b>语言键前缀</b>认，不是靠匹配中文文本——
 * 玩家换个语言、附属包改个措辞，按文本匹配立刻就失灵了。
 *
 * <p>TACZ 枪械不走这里：它的提示是一个自绘组件，文本行里根本没有伤害那一行，
 * 专精信息由 {@code ClientGunTooltipMixin} 单独画在伤害那一行的下面。
 *
 * <p><b>不做缩进、不加装饰符号。</b>
 * Minecraft 的字体不是等宽的，用空格去凑列对齐必然歪；「▍」「◆」这类字符要走 unifont 回退，
 * 宽度和普通字符对不上，行首放一个就会让整块看起来斜了一点。
 * 所以每一行都从最左边开始，靠颜色分层次而不是靠位置。
 *
 * <p>配色不用 {@code ChatFormatting}：那 16 个是原版聊天用的高饱和纯色，
 * 几种混在一起就是一股记事本味。这里用和专精界面同一套的金—褐色系，靠明度分主次。
 * 满级时主行的颜色特效由 {@link MasteryFlair} 负责。
 */
public final class MasteryTooltipHandler {

    /** 同一行里几段信息之间的分隔符。 */
    private static final String SEPARATOR = " · ";

    /** 标签色：压暗的金褐，用于「专精」这类说明字。 */
    private static final int COLOR_LABEL = 0x9C8E70;

    /** 明细色：最暗的一档，明细行整体退到背景里。 */
    private static final int COLOR_MUTED = 0x7A6E56;

    /** 警告色：橙而不是纯红，不至于在提示里炸眼。 */
    private static final int COLOR_WARN = 0xE08A3C;

    /**
     * 拔刀剑刀型那一行用的语言键前缀。
     *
     * <p>拔刀剑（Resharped）的 {@code appendSwordType} 会按刀的状态往提示里加
     * {@code slashblade.sword_type.bewitched}（妖）/ {@code .enchanted}（印）/
     * {@code .noname}（封）三者之一；封印状态（SEALED）的刀什么都不加。
     */
    private static final String SLASHBLADE_SWORD_TYPE_PREFIX = "slashblade.sword_type.";

    private MasteryTooltipHandler() {
    }

    /**
     * 插入专精提示文本。在原版把行表生成完之后调。
     *
     * @param stack 物品
     * @param lines 提示行表，直接往里插
     */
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

        // 铁魔法的法术容器：几个法术就几行「法术名 · Lv · 加成」；新生魔艺的施法物品：当前法术用到的每个符文一行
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
        // 没练过的武器什么都不加，别挂一行全是 0 的字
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
        // 主行：专精 Lv.12/100 · +18.5%，满级特效（三圈各一段、全满彩虹）在 MasteryFlair 里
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
    // 别的模组改过提示框、找不到原版那行时，单独补一行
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

    /**
     * 法术容器里一个法术的那一行：法术名 · 专精 Lv.x/上限 · 加成。
     *
     * <p>名字用法术自己的语言键，和铁魔法书里显示的一致；满级特效沿用主行那一套。
     *
     * @param spell    法术
     * @param bonus    加成
     * @param maxLevel 等级上限
     * @return 一行
     */
    private static Component spellLine(ResolvedWeapon spell, MasteryHelper.Bonus bonus, int maxLevel) {
        String nameKey = "spell." + spell.weaponId().getNamespace() + "." + spell.weaponId().getPath();
        return namedLine(Component.translatable(nameKey), bonus, maxLevel);
    }

    /**
     * 「名字 · 专精 Lv.x/上限 · 加成」这种带名字的一行，给一件物品装着多件武器时用。
     *
     * @param name     武器名
     * @param bonus    加成
     * @param maxLevel 等级上限
     * @return 一行
     */
    private static Component namedLine(Component name, MasteryHelper.Bonus bonus, int maxLevel) {
        return name.copy().withStyle(color(COLOR_LABEL))
                .append(literal(SEPARATOR, COLOR_MUTED))
                .append(MasteryFlair.titleLine(bonus, maxLevel));
    }

    /**
     * 拼一行明细：两项并排，中间用分隔符隔开。
     *
     * @param leftKey    左项的语言键
     * @param leftLevel  左项的等级
     * @param leftValue  左项贡献的加成
     * @param rightKey   右项的语言键
     * @param rightLevel 右项的等级
     * @param rightValue 右项贡献的加成
     * @return 明细行
     */
    private static Component detailPair(String leftKey, int leftLevel, double leftValue,
                                        String rightKey, int rightLevel, double rightValue) {
        return detailPart(leftKey, leftLevel, leftValue)
                .append(literal(SEPARATOR, COLOR_MUTED))
                .append(detailPart(rightKey, rightLevel, rightValue));
    }

    /**
     * 拼明细里的一项，形如「总体 Lv.5 +5.0%」。
     *
     * @param key   语言键，参数是等级
     * @param level 等级
     * @param value 该项贡献的加成
     * @return 组件
     */
    private static MutableComponent detailPart(String key, int level, double value) {
        return Component.translatable(key, level).withStyle(color(COLOR_MUTED))
                .append(literal(" " + MasteryScreen.formatPercent(value), COLOR_LABEL));
    }

    /**
     * 造一个带颜色的可翻译组件。
     *
     * @param key   语言键
     * @param rgb   颜色
     * @return 组件
     */
    private static MutableComponent text(String key, int rgb) {
        return Component.translatable(key).withStyle(color(rgb));
    }

    /**
     * 造一个带颜色的字面组件。
     *
     * @param value 文本
     * @param rgb   颜色
     * @return 组件
     */
    private static MutableComponent literal(String value, int rgb) {
        return Component.literal(value).withStyle(color(rgb));
    }

    /**
     * 按 RGB 造一个只带颜色的样式。
     *
     * <p>注意传的是 24 位 RGB，不是界面调色板里那种带透明度的 ARGB——
     * 多出来的高 8 位会被当成颜色值的一部分，算出来的颜色是错的。
     *
     * @param rgb 颜色，形如 {@code 0xE8C25A}
     * @return 样式
     */
    private static Style color(int rgb) {
        return Style.EMPTY.withColor(TextColor.fromRgb(rgb));
    }

    /**
     * 算专精信息块该插在第几行。
     *
     * <p>第 0 行固定是物品名。拔刀剑要找刀型那一行（「妖」「印」「封」）接在它下面；
     * 找不到（封印状态的刀没有这一行）就退回到名字下面。其它武器一律接在名字下面——
     * 直接 {@code add} 会落到属性栏、附魔、模组名之后，按住 Shift 展开属性时更是被顶到最下面。
     *
     * @param lines      当前的提示行
     * @param providerId 武器来源
     * @return 插入位置
     */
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

    /**
     * 判断一行提示是不是由某个前缀的语言键渲染出来的。
     *
     * <p>会连子组件一起看：有些行是「标签 + 数值」拼起来的，
     * 只看最外层的内容类型会漏掉。
     *
     * @param component 提示行
     * @param keyPrefix 语言键前缀，例如 {@code slashblade.sword_type.}
     * @return 命中返回 true
     */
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
