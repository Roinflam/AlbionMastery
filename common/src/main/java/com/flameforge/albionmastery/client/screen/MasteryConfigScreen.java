package com.flameforge.albionmastery.client.screen;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.flameforge.albionmastery.config.ConfigRanges;
import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.mastery.spec.Specialization;
import com.flameforge.albionmastery.platform.ClientPlatform;
import me.shedaniel.clothconfig2.api.AbstractConfigListEntry;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigCategory;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

// 配置项有几百个，不逐项手写：遍历两份 ModConfigSpec 生成，以后加了配置项自动多出来。
// COMMON 配置改的是本机文件，连着别人的服务器时服务器按它自己的配置算，这里改了不影响服务器。
public final class MasteryConfigScreen {

    private static final String PREFIX = "config.albionmastery.";

    private static final Set<String> HIDDEN = Set.of("mastery.specialization.specBalanceVersion",
            "client.specGuideVersion");

    // 特化小节按来源再分一层，一百多个小节平铺在一页里没法找
    private static final String SPEC_SECTION = "mastery.specialization";

    private MasteryConfigScreen() {
    }

    // 只在客户端、本模组构造期间调用：本类引用 Cloth Config 和客户端类，专用服务端不加载
    public static void register() {
        ClientPlatform.get().registerConfigScreen(MasteryConfigScreen::create);
    }

    public static Screen create(Screen parent) {
        ConfigBuilder builder = ConfigBuilder.create()
                .setParentScreen(parent)
                .setTitle(Component.translatable(PREFIX + "title"))
                .setSavingRunnable(() -> {
                    // save() 写完文件就在当前线程上发配置重载事件，主类的重载处理会马上跑一遍（可重入，多跑无副作用）；
                    // 文件监视线程之后多半还会再发一次
                    MasteryConfig.CLIENT_SPEC.save();
                    MasteryConfig.COMMON_SPEC.save();
                });
        Labels labels = Labels.collect();
        new Walker(builder, labels, MasteryConfig.COMMON_SPEC, true).run();
        new Walker(builder, labels, MasteryConfig.CLIENT_SPEC, false).run();
        return builder.build();
    }

    // 按配置值对象认，不按路径拼
    private record Labels(Map<Object, Component> byValue, Map<String, Specialization> specBySection,
                          Map<Object, String> sourceByValue) {

        static Labels collect() {
            Map<Object, Component> byValue = new IdentityHashMap<>();
            Map<String, Specialization> specBySection = new HashMap<>();
            Map<Object, String> sourceByValue = new IdentityHashMap<>();
            MasteryConfig.COMMON.sourceMasteryMultipliers.forEach((source, value) -> {
                byValue.put(value, Component.translatable("albionmastery.source." + source));
                sourceByValue.put(value, source);
            });
            for (Specialization spec : Specialization.values()) {
                MasteryConfig.SpecEntry entry = MasteryConfig.specEntry(spec);
                if (entry == null) {
                    continue;
                }
                specBySection.put(spec.configSection(), spec);
                entry.values().forEach((key, value) -> {
                    String stat = "gui.albionmastery.spec_stat." + key;
                    if (I18n.exists(stat)) {
                        byValue.put(value, Component.translatable(stat));
                    }
                });
            }
            return new Labels(byValue, specBySection, sourceByValue);
        }
    }

    private static final class Walker {

        private final ConfigBuilder builder;
        private final ConfigEntryBuilder entries;
        private final Labels labels;
        private final ModConfigSpec spec;
        private final boolean common;

        Walker(ConfigBuilder builder, Labels labels, ModConfigSpec spec, boolean common) {
            this.builder = builder;
            this.entries = builder.entryBuilder();
            this.labels = labels;
            this.spec = spec;
            this.common = common;
        }

        void run() {
            if (!this.spec.isLoaded()) {
                return;
            }
            for (Map.Entry<String, Object> top : this.spec.getValues().valueMap().entrySet()) {
                List<String> topPath = List.of(top.getKey());
                if (!(top.getValue() instanceof UnmodifiableConfig section)) {
                    continue;
                }
                // 直接挂着的项那一页排在它的子小节前面，Cloth 按第一次建页的先后排分页
                if (section.valueMap().values().stream().anyMatch(v -> !(v instanceof UnmodifiableConfig))) {
                    category(topPath);
                }
                List<AbstractConfigListEntry> direct = new ArrayList<>();
                for (Map.Entry<String, Object> child : section.valueMap().entrySet()) {
                    List<String> path = append(topPath, child.getKey());
                    if (child.getValue() instanceof UnmodifiableConfig sub) {
                        fillCategory(path, sub);
                    } else {
                        addIfPresent(direct, valueEntry(path, child.getValue()));
                    }
                }
                if (!direct.isEmpty()) {
                    ConfigCategory category = category(topPath);
                    direct.forEach(category::addEntry);
                }
            }
        }

        private void fillCategory(List<String> path, UnmodifiableConfig section) {
            ConfigCategory category = category(path);
            String joined = String.join(".", path);
            Map<String, List<AbstractConfigListEntry>> specsBySource = new LinkedHashMap<>();
            for (Map.Entry<String, Object> child : section.valueMap().entrySet()) {
                List<String> childPath = append(path, child.getKey());
                Specialization spec = SPEC_SECTION.equals(joined)
                        ? this.labels.specBySection().get(child.getKey()) : null;
                AbstractConfigListEntry entry = node(childPath, child.getValue());
                if (entry == null) {
                    continue;
                }
                if (spec != null) {
                    specsBySource.computeIfAbsent(spec.sourceId(), k -> new ArrayList<>()).add(entry);
                } else {
                    category.addEntry(entry);
                }
            }
            specsBySource.forEach((source, list) -> category.addEntry(this.entries
                    .startSubCategory(Component.translatable("albionmastery.source." + source), list)
                    .build()));
        }

        private AbstractConfigListEntry node(List<String> path, Object node) {
            if (node instanceof UnmodifiableConfig section) {
                List<AbstractConfigListEntry> children = new ArrayList<>();
                for (Map.Entry<String, Object> child : section.valueMap().entrySet()) {
                    addIfPresent(children, node(append(path, child.getKey()), child.getValue()));
                }
                if (children.isEmpty()) {
                    return null;
                }
                return this.entries.startSubCategory(sectionName(path), children)
                        .setTooltip(sectionTooltip(path))
                        .build();
            }
            return valueEntry(path, node);
        }

        private ConfigCategory category(List<String> path) {
            ConfigCategory category = this.builder.getOrCreateCategory(sectionName(path));
            Component[] tooltip = sectionTooltip(path);
            if (tooltip != null) {
                category.setDescription(tooltip);
            }
            if (this.common && category.getEntries().isEmpty()) {
                category.addEntry(this.entries.startTextDescription(
                                Component.translatable(PREFIX + "common_note").withStyle(ChatFormatting.GRAY))
                        .build());
            }
            return category;
        }

        private Component sectionName(List<String> path) {
            String key = String.join(".", path);
            String section = path.get(path.size() - 1);
            Specialization spec = this.labels.specBySection().get(section);
            if (spec != null) {
                return Component.translatable(spec.nameKey());
            }
            if (I18n.exists(PREFIX + key)) {
                return Component.translatable(PREFIX + key);
            }
            return Component.literal(section);
        }

        private Component[] sectionTooltip(List<String> path) {
            String key = PREFIX + String.join(".", path) + ".tooltip";
            if (I18n.exists(key)) {
                return split(I18n.get(key));
            }
            String comment = this.spec.getLevelComment(path);
            return comment == null || comment.isBlank() ? null : split(comment);
        }

        @SuppressWarnings({"unchecked", "rawtypes"})
        private AbstractConfigListEntry valueEntry(List<String> path, Object node) {
            String key = String.join(".", path);
            if (HIDDEN.contains(key) || !(node instanceof ModConfigSpec.ConfigValue<?> value)) {
                return null;
            }
            ModConfigSpec.ValueSpec valueSpec = this.spec.getSpec().get(path);
            if (valueSpec == null) {
                return null;
            }
            Component name = valueName(key, path, value);
            Component[] tooltip = valueTooltip(key, valueSpec, value);
            ConfigRanges.Bounds range = ConfigRanges.of(valueSpec);

            if (value instanceof ModConfigSpec.BooleanValue v) {
                return this.entries.startBooleanToggle(name, v.get())
                        .setDefaultValue((Boolean) valueSpec.getDefault())
                        .setTooltip(tooltip).setSaveConsumer(v::set).build();
            }
            if (value instanceof ModConfigSpec.IntValue v) {
                var field = this.entries.startIntField(name, v.get())
                        .setDefaultValue((Integer) valueSpec.getDefault())
                        .setTooltip(tooltip).setSaveConsumer(v::set);
                if (range != null) {
                    field.setMin((Integer) range.min()).setMax((Integer) range.max());
                }
                return field.build();
            }
            if (value instanceof ModConfigSpec.LongValue v) {
                var field = this.entries.startLongField(name, v.get())
                        .setDefaultValue((Long) valueSpec.getDefault())
                        .setTooltip(tooltip).setSaveConsumer(v::set);
                if (range != null) {
                    field.setMin((Long) range.min()).setMax((Long) range.max());
                }
                return field.build();
            }
            if (value instanceof ModConfigSpec.DoubleValue v) {
                var field = this.entries.startDoubleField(name, v.get())
                        .setDefaultValue((Double) valueSpec.getDefault())
                        .setTooltip(tooltip).setSaveConsumer(v::set);
                if (range != null) {
                    field.setMin((Double) range.min()).setMax((Double) range.max());
                }
                return field.build();
            }
            if (value instanceof ModConfigSpec.EnumValue v) {
                return enumEntry(name, tooltip, v, valueSpec);
            }
            Object current = value.get();
            if (current instanceof String text) {
                ModConfigSpec.ConfigValue<String> v = (ModConfigSpec.ConfigValue<String>) value;
                return this.entries.startStrField(name, text)
                        .setDefaultValue((String) valueSpec.getDefault())
                        .setTooltip(tooltip)
                        .setErrorSupplier(s -> invalid(valueSpec, s))
                        .setSaveConsumer(v::set).build();
            }
            if (current instanceof List<?> list && list.stream().allMatch(e -> e instanceof String)) {
                ModConfigSpec.ConfigValue<List<String>> v = (ModConfigSpec.ConfigValue<List<String>>) value;
                return this.entries.startStrList(name, new ArrayList<>((List<String>) list))
                        .setDefaultValue(new ArrayList<>((List<String>) valueSpec.getDefault()))
                        .setTooltip(tooltip)
                        .setErrorSupplier(l -> invalid(valueSpec, l))
                        .setSaveConsumer(l -> v.set(new ArrayList<>(l)))
                        .build();
            }
            return null;
        }

        private <E extends Enum<E>> AbstractConfigListEntry enumEntry(Component name, Component[] tooltip,
                                                                      ModConfigSpec.EnumValue<E> value,
                                                                      ModConfigSpec.ValueSpec valueSpec) {
            E current = value.get();
            @SuppressWarnings("unchecked")
            E fallback = (E) valueSpec.getDefault();
            return this.entries.startEnumSelector(name, current.getDeclaringClass(), current)
                    .setDefaultValue(fallback)
                    .setTooltip(tooltip)
                    .setSaveConsumer(value::set)
                    .build();
        }

        private Component valueName(String key, List<String> path, ModConfigSpec.ConfigValue<?> value) {
            if (I18n.exists(PREFIX + key)) {
                return Component.translatable(PREFIX + key);
            }
            Component known = this.labels.byValue().get(value);
            return known != null ? known : Component.literal(path.get(path.size() - 1));
        }

        private Component[] valueTooltip(String key, ModConfigSpec.ValueSpec valueSpec, Object value) {
            if (I18n.exists(PREFIX + key + ".tooltip")) {
                return split(I18n.get(PREFIX + key + ".tooltip"));
            }
            // 来源倍率一个来源一行，语言文件里只有一条共用说明，把来源名填进去；
            // 不然会退回配置文件里的注释
            String source = this.labels.sourceByValue().get(value);
            if (source != null && I18n.exists(PREFIX + "source_multiplier.tooltip")) {
                return split(I18n.get(PREFIX + "source_multiplier.tooltip",
                        I18n.get("albionmastery.source." + source), source));
            }
            // 特化数值的说明按维度共用一份，同一维度在每个特化里意思都一样
            String stat = PREFIX + "spec_value." + key.substring(key.lastIndexOf('.') + 1) + ".tooltip";
            if (key.startsWith(SPEC_SECTION + ".") && I18n.exists(stat)) {
                return split(I18n.get(stat));
            }
            String comment = valueSpec.getComment();
            return comment == null || comment.isBlank() ? null : split(comment);
        }
    }

    private static Optional<Component> invalid(ModConfigSpec.ValueSpec valueSpec, Object candidate) {
        return valueSpec.test(candidate) ? Optional.empty()
                : Optional.of(Component.translatable(PREFIX + "invalid"));
    }

    // Cloth 的悬停框不会自己折行，窄窗口（如 854×480）下长说明会超出屏幕右边。
    // 中文没有空格按字折，英文按词折
    private static Component[] split(String text) {
        Minecraft minecraft = Minecraft.getInstance();
        Font font = minecraft.font;
        int width = Math.max(120, Math.min(360, minecraft.getWindow().getGuiScaledWidth() - 40));
        return text.lines()
                .flatMap(line -> line.isEmpty() ? java.util.stream.Stream.of(line)
                        : font.getSplitter().splitLines(line, width, Style.EMPTY).stream()
                                .map(FormattedText::getString))
                .map(Component::literal)
                .toArray(Component[]::new);
    }

    private static List<String> append(List<String> path, String child) {
        List<String> result = new ArrayList<>(path.size() + 1);
        result.addAll(path);
        result.add(child);
        return result;
    }

    private static void addIfPresent(List<AbstractConfigListEntry> list, AbstractConfigListEntry entry) {
        if (entry != null) {
            list.add(entry);
        }
    }
}
