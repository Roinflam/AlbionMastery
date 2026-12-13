package com.flameforge.albionmastery.client.weapon;

import com.flameforge.albionmastery.AmMod;
import com.flameforge.albionmastery.client.ClientMasteryCache;
import com.flameforge.albionmastery.platform.Platform;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.WeaponResolver;
import com.flameforge.albionmastery.weapon.compat.LrTacticalSupport;
import me.xjqsh.lrtactical.api.LrTacticalAPI;
import me.xjqsh.lrtactical.item.index.MeleeWeaponIndex;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;

// 清单取自 LrTacticalAPI.getMeleeIndexes()，和近战创造栏是同一份
// 按刀包拆类型（splitMeleeByPack，默认开）：一个刀包一个类型节点；关掉后所有近战共用一个「近战」类型
// 拆分口径取自服务端下发的配置快照，不是客户端本地配置：类型键要和服务端算出来的一致，否则类型节点永远是 0 级
// 直接引用 lrtactical 的类，只有 WeaponResolver.isLrTacticalLoaded() 为真时才能加载和调用
public final class LrTacticalMeleeProvider implements IWeaponProvider {

    public static final LrTacticalMeleeProvider INSTANCE = new LrTacticalMeleeProvider();

    private LrTacticalMeleeProvider() {
    }

    @Override
    public String providerId() {
        return WeaponKeys.PROVIDER_LRTACTICAL_MELEE;
    }

    @Override
    public boolean isAvailable() {
        return WeaponResolver.isLrTacticalLoaded();
    }

    @Override
    public Component sourceName() {
        return Component.translatable("albionmastery.source.lrtactical_melee");
    }

    @Override
    public void collect(List<WeaponEntry> out) {
        if (!isAvailable()) {
            return;
        }
        boolean splitByPack = ClientMasteryCache.snapshot().splitMeleeByPack;
        for (MeleeWeaponIndex<?> index : LrTacticalAPI.getMeleeIndexes()) {
            if (index == null) {
                continue;
            }
            ResourceLocation id = index.getId();
            if (id == null || id.getPath().isEmpty()) {
                continue;
            }
            // 类型标识和服务端 LrTacticalSupport 用同一个函数，两边不会算出不同的键
            String type = LrTacticalSupport.typeOf(id, splitByPack);
            ItemStack icon = createIcon(index);
            out.add(new WeaponEntry(
                    WeaponKeys.weaponKey(providerId(), id),
                    WeaponKeys.typeKey(providerId(), type),
                    WeaponKeys.overallKey(providerId()),
                    id,
                    id.getNamespace(),
                    resolveDisplayName(icon, index),
                    type,
                    0,
                    icon
            ));
        }
    }

    @Override
    public Component typeName(String type) {
        String overrideKey = "albionmastery.type." + providerId() + "." + type;
        if (I18n.exists(overrideKey)) {
            return Component.translatable(overrideKey);
        }
        String plainKey = "albionmastery.type." + type;
        if (I18n.exists(plainKey)) {
            return Component.translatable(plainKey);
        }
        Optional<String> modName = Platform.get().modDisplayName(type);
        if (modName.isPresent() && !modName.get().isBlank()) {
            return Component.literal(modName.get());
        }
        return Component.literal(type);
    }

    private static ItemStack createIcon(MeleeWeaponIndex<?> index) {
        try {
            ItemStack stack = index.createItemStack();
            return stack == null ? ItemStack.EMPTY : stack;
        } catch (Exception | LinkageError exception) {
            AmMod.LOGGER.debug("构建近战武器图标失败: {}", index.getId(), exception);
            return ItemStack.EMPTY;
        }
    }

    // MeleeItem 覆写了 getDescriptionId(ItemStack)，物品堆的悬浮名就是刀包语言文件里配的名字，和创造栏一致
    private static Component resolveDisplayName(ItemStack icon, MeleeWeaponIndex<?> index) {
        if (!icon.isEmpty()) {
            return icon.getHoverName();
        }
        String name = index.getName();
        if (name != null && !name.isBlank()) {
            return Component.translatable(name);
        }
        return Component.literal("?");
    }
}
