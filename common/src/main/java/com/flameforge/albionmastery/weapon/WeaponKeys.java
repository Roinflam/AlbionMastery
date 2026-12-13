package com.flameforge.albionmastery.weapon;

import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Set;

// 键直接存进 NBT，格式不能改：总体键只有来源 ID，类型键 <来源>#<类型>，武器键 <来源>/<命名空间>:<路径>
// 三种分隔符不同，解析时不会混淆
public final class WeaponKeys {

    public static final String PROVIDER_TACZ_GUN = "tacz_gun";

    public static final String PROVIDER_LRTACTICAL_MELEE = "lrtactical_melee";

    public static final String PROVIDER_SLASHBLADE = "slashblade";

    public static final String PROVIDER_IRONS_SPELLS = "irons_spellbooks";

    public static final String PROVIDER_ARS_NOUVEAU = "ars_nouveau";

    public static final String PROVIDER_VANILLA_MELEE = "vanilla_melee";

    public static final String PROVIDER_TCONSTRUCT = "tconstruct";

    public static final String PROVIDER_SWEETMAGIC = "sweetmagic";

    public static final String PROVIDER_BOW = "bow";

    public static final String PROVIDER_IRONS_ARTIFICE = "irons_artifice";

    public static final String PROVIDER_SPELL_ENGINE = "spell_engine";

    public static final String PROVIDER_SIMPLY_SWORDS = "simply_swords";

    public static final String PROVIDER_SUPERBWARFARE_GUN = "superbwarfare_gun";

    public static final String PROVIDER_POINTBLANK_GUN = "pointblank_gun";

    public static final String PROVIDER_ARMOR = "armor";

    // 增加来源时必须往这张表加一行：
    // 配置里的来源伤害倍率、指令补全都照它生成，不加就只吃「未知来源按 1.0」的兜底，没法单独调这个来源
    public static final List<String> ALL_PROVIDERS = List.of(
            PROVIDER_TACZ_GUN, PROVIDER_LRTACTICAL_MELEE, PROVIDER_SLASHBLADE,
            PROVIDER_IRONS_SPELLS, PROVIDER_ARS_NOUVEAU, PROVIDER_VANILLA_MELEE,
            PROVIDER_TCONSTRUCT, PROVIDER_SWEETMAGIC, PROVIDER_BOW, PROVIDER_IRONS_ARTIFICE,
            PROVIDER_SPELL_ENGINE, PROVIDER_SIMPLY_SWORDS, PROVIDER_SUPERBWARFARE_GUN, PROVIDER_POINTBLANK_GUN,
            PROVIDER_ARMOR);

    // 增加近战来源时必须加进来：左键那一下的专精加成、经验，以及吸血 / 点燃 / 连杀这些命中特效都要先过这张表
    // 漏了的来源伤害那条路照走、特效那条路直接 return，特化的减伤代价照吃、好处拿不到
    // 法术书、法杖、弓弩、枪、魔法卷轴拿在手里抡人不算近战，不在表里
    public static final Set<String> MELEE_PROVIDERS = Set.of(
            PROVIDER_VANILLA_MELEE, PROVIDER_LRTACTICAL_MELEE,
            PROVIDER_TCONSTRUCT, PROVIDER_SLASHBLADE, PROVIDER_SIMPLY_SWORDS);

    // 增加这类近战来源时必须加进来：不在表里的来源，attackInterval 和 reach 两维是空操作，而同一个特化的伤害、移速几维照常生效，代价照扣、好处拿不到
    // 近战附属有自己的出手间隔逻辑（MeleeAttackSpeedMixin），拔刀剑有自己的斩击范围，都不吃原版属性，所以不在表里
    public static final Set<String> VANILLA_ATTRIBUTE_MELEE_PROVIDERS = Set.of(
            PROVIDER_VANILLA_MELEE, PROVIDER_TCONSTRUCT, PROVIDER_SIMPLY_SWORDS);

    public static boolean usesVanillaMeleeAttributes(@Nullable String providerId) {
        return providerId != null && VANILLA_ATTRIBUTE_MELEE_PROVIDERS.contains(providerId);
    }

    // 配置注释里的来源清单由它生成，写死的话加了来源会忘了改
    public static String vanillaAttributeProviderList() {
        StringBuilder text = new StringBuilder();
        for (String providerId : ALL_PROVIDERS) {
            if (!VANILLA_ATTRIBUTE_MELEE_PROVIDERS.contains(providerId)) {
                continue;
            }
            if (text.length() > 0) {
                text.append('、');
            }
            text.append(providerId);
        }
        return text.toString();
    }

    // 不在总表里的来源没有自己的伤害倍率配置键，调不到；增加来源时忘了登记要能立刻发现
    public static boolean isKnownProvider(@Nullable String providerId) {
        return providerId != null && ALL_PROVIDERS.contains(providerId);
    }

    public static boolean isMeleeProvider(@Nullable String providerId) {
        return providerId != null && MELEE_PROVIDERS.contains(providerId);
    }

    // 第一槽就是类型键本身；最早只有 @2，旧存档要原样能读
    public static final char SPEC_SLOT_MARK = '@';

    public static final String SPEC_SLOT2_SUFFIX = "@2";

    public static final int SPEC_SLOTS = 4;

    public static String specSlotKey(String typeKey, int slot) {
        int clamped = Math.max(1, Math.min(SPEC_SLOTS, slot));
        return clamped == 1 ? typeKey : typeKey + SPEC_SLOT_MARK + clamped;
    }

    public static int specSlotOf(String slotKey) {
        int length = slotKey.length();
        if (length >= 2 && slotKey.charAt(length - 2) == SPEC_SLOT_MARK) {
            int digit = slotKey.charAt(length - 1) - '0';
            if (digit >= 2 && digit <= SPEC_SLOTS) {
                return digit;
            }
        }
        return 1;
    }

    public static String specBaseKey(String slotKey) {
        return specSlotOf(slotKey) == 1 ? slotKey : slotKey.substring(0, slotKey.length() - 2);
    }

    public static final String TYPE_UNKNOWN = "unknown";

    public static final char WEAPON_SEPARATOR = '/';

    private static final char TYPE_SEPARATOR = '#';

    private WeaponKeys() {
    }

    public static String overallKey(String providerId) {
        return providerId;
    }

    public static String typeKey(String providerId, String type) {
        String safe = type == null || type.isBlank() ? TYPE_UNKNOWN : type;
        return providerId + TYPE_SEPARATOR + safe;
    }

    public static String weaponKey(String providerId, ResourceLocation weaponId) {
        return providerId + WEAPON_SEPARATOR + weaponId;
    }

    @Nullable
    public static String providerOf(@Nullable String key) {
        if (key == null || key.isEmpty()) {
            return null;
        }
        int slash = key.indexOf(WEAPON_SEPARATOR);
        int hash = key.indexOf(TYPE_SEPARATOR);
        if (slash > 0) {
            return key.substring(0, slash);
        }
        if (hash > 0) {
            return key.substring(0, hash);
        }
        return key;
    }

    public static String typeOf(String typeKey) {
        int hash = typeKey.indexOf(TYPE_SEPARATOR);
        if (hash < 0 || hash + 1 >= typeKey.length()) {
            return TYPE_UNKNOWN;
        }
        return typeKey.substring(hash + 1);
    }

    public static String packOf(String weaponKey) {
        int slash = weaponKey.indexOf(WEAPON_SEPARATOR);
        int colon = weaponKey.indexOf(':');
        if (slash < 0 || colon <= slash + 1) {
            return "";
        }
        return weaponKey.substring(slash + 1, colon);
    }

    public static boolean isValidWeaponKey(@Nullable String key) {
        if (!basicValid(key)) {
            return false;
        }
        int slash = key.indexOf(WEAPON_SEPARATOR);
        int colon = key.indexOf(':');
        return slash > 0 && colon > slash + 1 && colon + 1 < key.length();
    }

    public static boolean isValidTypeKey(@Nullable String key) {
        if (!basicValid(key)) {
            return false;
        }
        int hash = key.indexOf(TYPE_SEPARATOR);
        return hash > 0 && hash + 1 < key.length() && key.indexOf(WEAPON_SEPARATOR) < 0;
    }

    public static boolean isValidOverallKey(@Nullable String key) {
        return basicValid(key)
                && key.indexOf(WEAPON_SEPARATOR) < 0
                && key.indexOf(TYPE_SEPARATOR) < 0
                && key.indexOf(':') < 0;
    }

    private static boolean basicValid(@Nullable String key) {
        return key != null && !key.isEmpty() && key.length() <= 256;
    }
}
