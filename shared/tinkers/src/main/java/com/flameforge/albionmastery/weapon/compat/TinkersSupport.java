package com.flameforge.albionmastery.weapon.compat;

import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import com.flameforge.albionmastery.AmMod;
import slimeknights.tconstruct.library.tools.item.IModifiableDisplay;

// 匠魂的武器全是 ModifiableItem extends TieredItem，不继承原版武器类；中圈按武器形态分、不按材料（材料是 NBT）
// 以 tconstruct:modifiable/melee/primary 为准，镐、挖沟机、砍刀、钓竿只在 melee/weapon 里；弓弩不归这里，已打 forge:tools/bows|crossbows
// Fabric 的 Hephaestus 没打弓弩标签，3.6.4 也没有 modifiable/broad、modifiable/small，兜底查不到就当没打，七件近战在内置表里
public final class TinkersSupport {

    public static final String TYPE_SWORD = "sword";

    public static final String TYPE_DAGGER = "dagger";

    public static final String TYPE_CLEAVER = "cleaver";

    public static final String TYPE_AXE = "axe";

    public static final String TYPE_HAMMER = "hammer";

    public static final String TYPE_POLEARM = "polearm";

    private static final TagKey<Item> MELEE_PRIMARY = tag("modifiable/melee/primary");

    private static final TagKey<Item> MELEE_SWORD = tag("modifiable/melee/sword");

    private static final TagKey<Item> MELEE_PARRY = tag("modifiable/melee/parry");

    private static final TagKey<Item> BROAD = tag("modifiable/broad");

    private static final TagKey<Item> SMALL = tag("modifiable/small");

    private static final TagKey<Item> HARVEST_PRIMARY = tag("modifiable/harvest/primary");

    private static final Map<String, String> BUILT_IN = buildBuiltIn();

    // 附属模组往匠魂的近战标签里塞了枪、法术书、弹药和拔刀剑，纯按标签会把激光枪当剑用
    private static final Set<String> EXCLUDED = Set.of(
            "sakuratinker:laser_gun",
            "sakuratinker:revolver",
            "sakuratinker:tinker_spell_book",
            "sakuratinker:shuriken",
            "sakuratinker:tinker_arrow",
            "sakuratinker:tinker_bullet",
            "sakuratinker:yoyo",
            "sakuratinker:grappling_hook",
            "sakuratinker:tinker_wand",
            // 匠魂拔刀：本体是拔刀剑，归拔刀剑来源
            "ticex:reforged_slashblade",
            "ticex:blitz_gun",
            "ticex:revival_spellbook_irons",
            "ticex:meka_tool",
            // 可堆叠的投掷物：堆叠状态下匠魂会直接取消整次攻击，收进来只会时灵时不灵
            "tconstruct:shuriken",
            "tconstruct:throwing_axe",
            "tinkersinnovation:heavy_shield",
            "tconstruct:travelers_shield",
            "tconstruct:plate_shield"
    );

    private TinkersSupport() {
    }

    public static boolean isTinkersWeapon(ItemStack stack) {
        return typeOf(stack) != null;
    }

    @Nullable
    public static String typeOf(ItemStack stack) {
        if (stack.isEmpty() || !stack.is(MELEE_PRIMARY)) {
            return null;
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (id == null || WeaponOverrides.isExcluded(id) || EXCLUDED.contains(id.toString())) {
            return null;
        }
        String known = BUILT_IN.get(id.toString());
        if (known != null) {
            return known;
        }
        if (stack.is(MELEE_PARRY) || stack.is(SMALL)) {
            return TYPE_DAGGER;
        }
        if (stack.is(MELEE_SWORD)) {
            return stack.is(BROAD) ? TYPE_CLEAVER : TYPE_SWORD;
        }
        // 挖掘工具混进近战表的不收
        if (stack.is(HARVEST_PRIMARY)) {
            return null;
        }
        return TYPE_SWORD;
    }

    @Nullable
    public static ResolvedWeapon resolve(ItemStack stack) {
        String type = typeOf(stack);
        if (type == null) {
            return null;
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (id == null) {
            return null;
        }
        return ResolvedWeapon.of(WeaponKeys.PROVIDER_TCONSTRUCT, id, type);
    }

    private static Map<String, String> buildBuiltIn() {
        Map<String, String> map = new HashMap<>();
        map.put("tconstruct:sword", TYPE_SWORD);
        map.put("tconstruct:swasher", TYPE_SWORD);
        map.put("tconstruct:battlesign", TYPE_SWORD);
        map.put("tconstruct:dagger", TYPE_DAGGER);
        map.put("tconstruct:cleaver", TYPE_CLEAVER);
        map.put("tconstruct:hand_axe", TYPE_AXE);
        map.put("tconstruct:broad_axe", TYPE_AXE);
        map.put("tconstruct:minotaur_axe", TYPE_AXE);
        map.put("tconstruct:sledge_hammer", TYPE_HAMMER);
        map.put("tconstruct:scythe", TYPE_POLEARM);
        map.put("tconstruct:javelin", TYPE_POLEARM);
        map.put("tinkersinnovation:long_sword", TYPE_SWORD);
        map.put("tinkersinnovation:skelewag_sword", TYPE_SWORD);
        map.put("tinkersinnovation:claw", TYPE_DAGGER);
        map.put("sakuratinker:great_sword", TYPE_CLEAVER);
        map.put("sakuratinker:swift_sword", TYPE_SWORD);
        map.put("sakuratinker:vampire_knife", TYPE_DAGGER);
        map.put("sakuratinker:blade_convergence", TYPE_SWORD);
        map.put("sakuratinker:first_fractal", TYPE_SWORD);
        map.put("sakuratinker:scythe", TYPE_POLEARM);
        map.put("sakuratinker:battle_flag", TYPE_POLEARM);
        map.put("tinkers_things:halberd", TYPE_POLEARM);
        return Map.copyOf(map);
    }

    // 直接 new ItemStack(item) 建出来的匠魂工具没有材料 NBT，模型渲染出来是一团黑，所以界面图标、管理指令发的武器都用它自己的展示物品
    public static ItemStack displayStack(Item item) {
        if (item instanceof IModifiableDisplay) {
            try {
                ItemStack display = IModifiableDisplay.getDisplayStack(item);
                if (display != null && !display.isEmpty()) {
                    // 必须 copy：匠魂返回的是缓存在 Item 上、全匠魂共用的渲染用 ItemStack 本体，谁改一下（堆叠数、NBT）就污染所有匠魂物品的显示
                    return display.copy();
                }
            } catch (Exception exception) {
                // 匠魂版本换了接口就退回普通物品，顶多是图标难看，不该让界面崩掉
                AmMod.LOGGER.debug("取匠魂展示物品失败：{}", item, exception);
            }
        }
        return new ItemStack(item);
    }

    private static TagKey<Item> tag(String path) {
        return TagKey.create(Registries.ITEM, new ResourceLocation("tconstruct", path));
    }
}
