package com.flameforge.albionmastery.client.weapon;

import com.flameforge.albionmastery.platform.Platform;
import com.flameforge.albionmastery.AmMod;
import com.flameforge.albionmastery.client.ClientMasteryCache;
import com.flameforge.albionmastery.weapon.compat.SlashBladeStates;
import com.flameforge.albionmastery.weapon.compat.SlashBladeSupport;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.WeaponResolver;
import com.flameforge.albionmastery.weapon.source.SourceGate;
import mods.flammpfeil.slashblade.SlashBlade;
import mods.flammpfeil.slashblade.registry.slashblade.SlashBladeDefinition;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

// 类型层用命名空间（哪个附属包出的刀）：定义文件里没有通用的分类字段，creativeGroup 八成的刀没填，sword_type 是状态不是分类
// 形态刀：有的附属包让一把刀切形态（直接改翻译键），getBladeId 解析出的 ID 定义表里没有，专精照它记，树上却没节点；所以定义表之外，玩家身上带的刀、专精记录里有的刀也列进来
// 本类直接引用拔刀剑的类型，只有 WeaponResolver.isSlashBladeLoaded() 为真时才能加载和调用
public final class SlashBladeProvider implements IWeaponProvider {

    public static final SlashBladeProvider INSTANCE = new SlashBladeProvider();

    private Set<String> listedKeys = Set.of();

    private SlashBladeProvider() {
    }

    @Override
    public String providerId() {
        return WeaponKeys.PROVIDER_SLASHBLADE;
    }

    @Override
    public boolean isAvailable() {
        return WeaponResolver.isSlashBladeLoaded();
    }

    @Override
    public Component sourceName() {
        return Component.translatable("albionmastery.source.slashblade");
    }

    @Override
    public void collect(List<WeaponEntry> out) {
        if (!isAvailable()) {
            return;
        }
        // 版本不对时缺类缺方法抛的是 LinkageError，外面的清单只接 Exception
        try {
            collectBlades(out);
        } catch (Exception | LinkageError error) {
            AmMod.LOGGER.warn("列出拔刀剑的武器失败", error);
        }
    }

    private void collectBlades(List<WeaponEntry> out) {
        // 数据包注册表要从世界拿，没进世界时读不到——界面本来也只在游戏里打开
        Level level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        Registry<SlashBladeDefinition> registry;
        try {
            registry = SlashBlade.getSlashBladeDefinitionRegistry(level);
        } catch (Exception | LinkageError exception) {
            AmMod.LOGGER.debug("读取拔刀剑定义注册表失败", exception);
            return;
        }
        if (registry == null) {
            return;
        }

        for (SlashBladeDefinition definition : registry) {
            if (definition == null) {
                continue;
            }
            ResourceLocation id = definition.getName();
            if (id == null || id.getPath().isEmpty()) {
                continue;
            }
            String type = id.getNamespace();
            ItemStack icon = createIcon(definition);

            out.add(new WeaponEntry(
                    WeaponKeys.weaponKey(providerId(), id),
                    WeaponKeys.typeKey(providerId(), type),
                    WeaponKeys.overallKey(providerId()),
                    id,
                    type,
                    resolveDisplayName(icon, definition),
                    type,
                    0,
                    icon
            ));
        }

        Set<String> listed = new HashSet<>();
        for (WeaponEntry entry : out) {
            listed.add(entry.key());
        }
        for (Map.Entry<ResourceLocation, ItemStack> extra : extraBlades(registry).entrySet()) {
            ResourceLocation id = extra.getKey();
            String key = WeaponKeys.weaponKey(providerId(), id);
            if (!listed.add(key)) {
                continue;
            }
            String type = id.getNamespace();
            ItemStack icon = extra.getValue();
            String langKey = translationKeyOf(id);
            Component name = I18n.exists(langKey) ? Component.translatable(langKey)
                    : icon.isEmpty() ? Component.literal(id.getPath()) : icon.getHoverName();
            out.add(new WeaponEntry(
                    key,
                    WeaponKeys.typeKey(providerId(), type),
                    WeaponKeys.overallKey(providerId()),
                    id,
                    type,
                    name,
                    type,
                    0,
                    icon
            ));
        }
        this.listedKeys = Set.copyOf(listed);
    }

    @Override
    public boolean isStale() {
        Level level = Minecraft.getInstance().level;
        if (level == null) {
            return false;
        }
        try {
            Registry<SlashBladeDefinition> registry = SlashBlade.getSlashBladeDefinitionRegistry(level);
            if (registry == null) {
                return false;
            }
            for (ResourceLocation id : extraBlades(registry).keySet()) {
                if (!this.listedKeys.contains(WeaponKeys.weaponKey(providerId(), id))) {
                    return true;
                }
            }
        } catch (Exception | LinkageError error) {
            return false;
        }
        return false;
    }

    // 身上带着的直接拿那件物品当图标；只在记录里的借定义刀的图标（见 borrowIcon）
    private Map<ResourceLocation, ItemStack> extraBlades(Registry<SlashBladeDefinition> registry) {
        Map<ResourceLocation, ItemStack> found = new LinkedHashMap<>();
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            for (ItemStack stack : player.getInventory().items) {
                addCarried(found, registry, stack);
            }
            for (ItemStack stack : player.getInventory().offhand) {
                addCarried(found, registry, stack);
            }
        }
        String prefix = providerId() + WeaponKeys.WEAPON_SEPARATOR;
        for (String key : ClientMasteryCache.data().getWeaponsView().keySet()) {
            if (!key.startsWith(prefix)) {
                continue;
            }
            ResourceLocation id = ResourceLocation.tryParse(key.substring(prefix.length()));
            if (id == null || found.containsKey(id) || registry.containsKey(id)) {
                continue;
            }
            // 卸掉的附属包留下的记录不列：没有语言文件也没有刀模，挂上去只是一个光秃秃的 ID
            if (!SourceGate.isModPresent(id.getNamespace()) || !I18n.exists(translationKeyOf(id))) {
                continue;
            }
            found.put(id, borrowIcon(registry, id));
        }
        return found;
    }

    private static void addCarried(Map<ResourceLocation, ItemStack> found,
                                   Registry<SlashBladeDefinition> registry, ItemStack stack) {
        ResourceLocation id = SlashBladeSupport.bladeId(stack);
        if (id != null && !registry.containsKey(id) && !found.containsKey(id)) {
            found.put(id, stack.copyWithCount(1));
        }
    }

    // 按下划线从后往前截，找同包里最长的那把定义刀（clear_dream_samsara → clear_dream），换上形态刀的翻译键，名字和刀模就都对了；形态刀和本体共用一个物品类
    private static ItemStack borrowIcon(Registry<SlashBladeDefinition> registry, ResourceLocation id) {
        String path = id.getPath();
        for (int cut = path.lastIndexOf('_'); cut > 0; cut = path.lastIndexOf('_', cut - 1)) {
            SlashBladeDefinition base = registry.get(new ResourceLocation(id.getNamespace(), path.substring(0, cut)));
            if (base == null) {
                continue;
            }
            ItemStack icon = createIcon(base);
            if (!icon.isEmpty()) {
                String langKey = translationKeyOf(id);
                SlashBladeStates.setTranslationKey(icon, langKey);
            }
            return icon;
        }
        return ItemStack.EMPTY;
    }

    // 和拔刀剑的 parseBladeID 互逆：ns:path ↔ item.ns.path
    private static String translationKeyOf(ResourceLocation id) {
        return "item." + id.getNamespace() + "." + id.getPath();
    }

    @Override
    public Component typeName(String type) {
        String overrideKey = "albionmastery.type." + providerId() + "." + type;
        if (I18n.exists(overrideKey)) {
            return Component.translatable(overrideKey);
        }
        Optional<String> modName = Platform.get().modDisplayName(type);
        if (modName.isPresent() && !modName.get().isBlank()) {
            return Component.literal(modName.get());
        }
        return Component.literal(type);
    }

    // SlashBladeDefinition.getBlade() 直接给出配置好的成品刀，不用自己拼 NBT
    private static ItemStack createIcon(SlashBladeDefinition definition) {
        try {
            ItemStack stack = definition.getBlade();
            return stack == null ? ItemStack.EMPTY : stack;
        } catch (Exception | LinkageError exception) {
            AmMod.LOGGER.debug("构建拔刀剑图标失败: {}", definition.getName(), exception);
            return ItemStack.EMPTY;
        }
    }

    private static Component resolveDisplayName(ItemStack icon, SlashBladeDefinition definition) {
        if (!icon.isEmpty()) {
            return icon.getHoverName();
        }
        String key = definition.getTranslationKey();
        if (key != null && !key.isBlank()) {
            return Component.translatable(key);
        }
        return Component.literal(definition.getName().getPath());
    }
}
