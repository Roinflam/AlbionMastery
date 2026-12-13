package com.flameforge.albionmastery.config;

import net.minecraft.network.FriendlyByteBuf;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToDoubleFunction;

// 倍率类乘在原值上，1.0 表示不变；时间类（换弹、攻击间隔）小于 1 才是变快，容易记反。
// 读写和取值都走 KEYS 顺序表，新项只能追加在 KEYS 末尾：中间插会让老客户端把后面所有项错位读掉
public record SpecializationValues(double magazine,
                                   double reloadTime,
                                   double damage,
                                   double attackInterval,
                                   double summonedDamage,
                                   double directDamage,
                                   double vsPlayerDamage,
                                   double vsMobDamage,
                                   double armoredDamage,
                                   double unarmoredDamage,
                                   double headShotDamage,
                                   double bodyShotDamage,
                                   double executeDamage,
                                   double executeThreshold,
                                   double freshDamage,
                                   double desperationDamage,
                                   double desperationThreshold,
                                   double desperationFloor,
                                   double critChance,
                                   double critDamage,
                                   double lifeSteal,
                                   double moveSpeed,
                                   double xpGain,
                                   double killRefill,
                                   double comboStep,
                                   double comboMax,
                                   double durability,
                                   double manaCost,
                                   double spellCooldown,
                                   double spellLevel,
                                   double gunVolume,
                                   double bulletSpeed,
                                   double recoil,
                                   double castTime,
                                   double drawSpeed,
                                   double doubleCast,
                                   double fireRate,
                                   double adsTime,
                                   double hipSpread,
                                   double aimSpread,
                                   double drawTime,
                                   double boltTime,
                                   double sprintTime,
                                   double ammoSave,
                                   double pierce,
                                   double knockback,
                                   double reach,
                                   double backstabDamage,
                                   double damageTaken,
                                   double saDamage,
                                   double soulGain,
                                   double killHeal,
                                   double frenzyStep,
                                   double frenzyMax,
                                   double nearDamage,
                                   double farDamage,
                                   double igniteChance,
                                   double slowChance,
                                   double weakenChance,
                                   double lastRoundDamage,
                                   double ricochet,
                                   double seeking,
                                   double blowback,
                                   double firstShotDamage,
                                   double ricochetDamage,
                                   double effectDamage,
                                   double abilityDamage,
                                   double abilityCooldown,
                                   double armorBase,
                                   double resonance,
                                   double elementalTaken,
                                   double revengeDamage,
                                   double scarArmor,
                                   double scarMax,
                                   double guardReduction,
                                   double guardKnockback,
                                   double dodgeChance,
                                   double dodgeArmorLimit,
                                   double lastStandCooldown,
                                   double emberShield,
                                   double thornsReflect,
                                   double quakeDamage) {

    // 同时是网络传输的顺序，改动顺序会破坏兼容，新项只能追加在末尾
    public static final List<String> KEYS = List.of(
            "magazine", "reloadTime", "damage", "attackInterval",
            "summonedDamage", "directDamage",
            "vsPlayerDamage", "vsMobDamage",
            "armoredDamage", "unarmoredDamage",
            "headShotDamage", "bodyShotDamage",
            "executeDamage", "executeThreshold",
            "freshDamage", "desperationDamage", "desperationThreshold", "desperationFloor",
            "critChance", "critDamage", "lifeSteal", "moveSpeed", "xpGain",
            "killRefill", "comboStep", "comboMax", "durability",
            "manaCost", "spellCooldown", "spellLevel",
            "gunVolume", "bulletSpeed", "recoil", "castTime", "drawSpeed", "doubleCast",
            "fireRate", "adsTime", "hipSpread", "aimSpread", "drawTime", "boltTime", "sprintTime",
            "ammoSave", "pierce",
            "knockback", "reach", "backstabDamage", "damageTaken", "saDamage", "soulGain",
            "killHeal", "frenzyStep", "frenzyMax", "nearDamage", "farDamage",
            "igniteChance", "slowChance", "weakenChance", "lastRoundDamage",
            "ricochet", "seeking", "blowback", "firstShotDamage", "ricochetDamage", "effectDamage",
            "abilityDamage", "abilityCooldown",
            "armorBase", "resonance", "elementalTaken", "revengeDamage",
            "scarArmor", "scarMax", "guardReduction", "guardKnockback", "dodgeChance", "dodgeArmorLimit",
            "lastStandCooldown", "emberShield", "thornsReflect", "quakeDamage");

    public static final SpecializationValues NEUTRAL = of(SpecializationValues::defaultOf);

    // 阈值类各有各的默认值，不能一律给 1：阈值给 1 等于任何血量都算低血，条件就永远成立了
    public static double defaultOf(String key) {
        return switch (key) {
            case "executeThreshold" -> 0.3D;
            case "desperationThreshold" -> 0.5D;
            case "desperationFloor" -> 0.3D;
            case "critChance", "lifeSteal", "killRefill", "comboStep", "comboMax", "spellLevel", "doubleCast",
                    "ammoSave", "pierce", "killHeal", "frenzyStep", "frenzyMax",
                    "igniteChance", "slowChance", "weakenChance",
                    "ricochet", "seeking", "blowback",
                    "scarArmor", "scarMax", "guardReduction", "guardKnockback", "dodgeChance", "dodgeArmorLimit",
                    "lastStandCooldown", "emberShield", "thornsReflect", "quakeDamage" -> 0.0D;
            case "critDamage" -> 1.5D;
            default -> 1.0D;
        };
    }

    public double value(String key) {
        return switch (key) {
            case "magazine" -> this.magazine;
            case "reloadTime" -> this.reloadTime;
            case "damage" -> this.damage;
            case "attackInterval" -> this.attackInterval;
            case "summonedDamage" -> this.summonedDamage;
            case "directDamage" -> this.directDamage;
            case "vsPlayerDamage" -> this.vsPlayerDamage;
            case "vsMobDamage" -> this.vsMobDamage;
            case "armoredDamage" -> this.armoredDamage;
            case "unarmoredDamage" -> this.unarmoredDamage;
            case "headShotDamage" -> this.headShotDamage;
            case "bodyShotDamage" -> this.bodyShotDamage;
            case "executeDamage" -> this.executeDamage;
            case "executeThreshold" -> this.executeThreshold;
            case "freshDamage" -> this.freshDamage;
            case "desperationDamage" -> this.desperationDamage;
            case "desperationThreshold" -> this.desperationThreshold;
            case "desperationFloor" -> this.desperationFloor;
            case "critChance" -> this.critChance;
            case "critDamage" -> this.critDamage;
            case "lifeSteal" -> this.lifeSteal;
            case "moveSpeed" -> this.moveSpeed;
            case "xpGain" -> this.xpGain;
            case "killRefill" -> this.killRefill;
            case "comboStep" -> this.comboStep;
            case "comboMax" -> this.comboMax;
            case "durability" -> this.durability;
            case "manaCost" -> this.manaCost;
            case "spellCooldown" -> this.spellCooldown;
            case "spellLevel" -> this.spellLevel;
            case "gunVolume" -> this.gunVolume;
            case "bulletSpeed" -> this.bulletSpeed;
            case "recoil" -> this.recoil;
            case "castTime" -> this.castTime;
            case "drawSpeed" -> this.drawSpeed;
            case "doubleCast" -> this.doubleCast;
            case "fireRate" -> this.fireRate;
            case "adsTime" -> this.adsTime;
            case "hipSpread" -> this.hipSpread;
            case "aimSpread" -> this.aimSpread;
            case "drawTime" -> this.drawTime;
            case "boltTime" -> this.boltTime;
            case "sprintTime" -> this.sprintTime;
            case "ammoSave" -> this.ammoSave;
            case "pierce" -> this.pierce;
            case "knockback" -> this.knockback;
            case "reach" -> this.reach;
            case "backstabDamage" -> this.backstabDamage;
            case "damageTaken" -> this.damageTaken;
            case "saDamage" -> this.saDamage;
            case "soulGain" -> this.soulGain;
            case "killHeal" -> this.killHeal;
            case "frenzyStep" -> this.frenzyStep;
            case "frenzyMax" -> this.frenzyMax;
            case "nearDamage" -> this.nearDamage;
            case "farDamage" -> this.farDamage;
            case "igniteChance" -> this.igniteChance;
            case "slowChance" -> this.slowChance;
            case "weakenChance" -> this.weakenChance;
            case "lastRoundDamage" -> this.lastRoundDamage;
            case "ricochet" -> this.ricochet;
            case "seeking" -> this.seeking;
            case "blowback" -> this.blowback;
            case "firstShotDamage" -> this.firstShotDamage;
            case "ricochetDamage" -> this.ricochetDamage;
            case "effectDamage" -> this.effectDamage;
            case "abilityDamage" -> this.abilityDamage;
            case "abilityCooldown" -> this.abilityCooldown;
            case "armorBase" -> this.armorBase;
            case "resonance" -> this.resonance;
            case "elementalTaken" -> this.elementalTaken;
            case "revengeDamage" -> this.revengeDamage;
            case "scarArmor" -> this.scarArmor;
            case "scarMax" -> this.scarMax;
            case "guardReduction" -> this.guardReduction;
            case "guardKnockback" -> this.guardKnockback;
            case "dodgeChance" -> this.dodgeChance;
            case "dodgeArmorLimit" -> this.dodgeArmorLimit;
            case "lastStandCooldown" -> this.lastStandCooldown;
            case "emberShield" -> this.emberShield;
            case "thornsReflect" -> this.thornsReflect;
            case "quakeDamage" -> this.quakeDamage;
            default -> defaultOf(key);
        };
    }

    public static SpecializationValues of(ToDoubleFunction<String> lookup) {
        return new SpecializationValues(
                lookup.applyAsDouble("magazine"),
                lookup.applyAsDouble("reloadTime"),
                lookup.applyAsDouble("damage"),
                lookup.applyAsDouble("attackInterval"),
                lookup.applyAsDouble("summonedDamage"),
                lookup.applyAsDouble("directDamage"),
                lookup.applyAsDouble("vsPlayerDamage"),
                lookup.applyAsDouble("vsMobDamage"),
                lookup.applyAsDouble("armoredDamage"),
                lookup.applyAsDouble("unarmoredDamage"),
                lookup.applyAsDouble("headShotDamage"),
                lookup.applyAsDouble("bodyShotDamage"),
                lookup.applyAsDouble("executeDamage"),
                lookup.applyAsDouble("executeThreshold"),
                lookup.applyAsDouble("freshDamage"),
                lookup.applyAsDouble("desperationDamage"),
                lookup.applyAsDouble("desperationThreshold"),
                lookup.applyAsDouble("desperationFloor"),
                lookup.applyAsDouble("critChance"),
                lookup.applyAsDouble("critDamage"),
                lookup.applyAsDouble("lifeSteal"),
                lookup.applyAsDouble("moveSpeed"),
                lookup.applyAsDouble("xpGain"),
                lookup.applyAsDouble("killRefill"),
                lookup.applyAsDouble("comboStep"),
                lookup.applyAsDouble("comboMax"),
                lookup.applyAsDouble("durability"),
                lookup.applyAsDouble("manaCost"),
                lookup.applyAsDouble("spellCooldown"),
                lookup.applyAsDouble("spellLevel"),
                lookup.applyAsDouble("gunVolume"),
                lookup.applyAsDouble("bulletSpeed"),
                lookup.applyAsDouble("recoil"),
                lookup.applyAsDouble("castTime"),
                lookup.applyAsDouble("drawSpeed"),
                lookup.applyAsDouble("doubleCast"),
                lookup.applyAsDouble("fireRate"),
                lookup.applyAsDouble("adsTime"),
                lookup.applyAsDouble("hipSpread"),
                lookup.applyAsDouble("aimSpread"),
                lookup.applyAsDouble("drawTime"),
                lookup.applyAsDouble("boltTime"),
                lookup.applyAsDouble("sprintTime"),
                lookup.applyAsDouble("ammoSave"),
                lookup.applyAsDouble("pierce"),
                lookup.applyAsDouble("knockback"),
                lookup.applyAsDouble("reach"),
                lookup.applyAsDouble("backstabDamage"),
                lookup.applyAsDouble("damageTaken"),
                lookup.applyAsDouble("saDamage"),
                lookup.applyAsDouble("soulGain"),
                lookup.applyAsDouble("killHeal"),
                lookup.applyAsDouble("frenzyStep"),
                lookup.applyAsDouble("frenzyMax"),
                lookup.applyAsDouble("nearDamage"),
                lookup.applyAsDouble("farDamage"),
                lookup.applyAsDouble("igniteChance"),
                lookup.applyAsDouble("slowChance"),
                lookup.applyAsDouble("weakenChance"),
                lookup.applyAsDouble("lastRoundDamage"),
                lookup.applyAsDouble("ricochet"),
                lookup.applyAsDouble("seeking"),
                lookup.applyAsDouble("blowback"),
                lookup.applyAsDouble("firstShotDamage"),
                lookup.applyAsDouble("ricochetDamage"),
                lookup.applyAsDouble("effectDamage"),
                lookup.applyAsDouble("abilityDamage"),
                lookup.applyAsDouble("abilityCooldown"),
                lookup.applyAsDouble("armorBase"),
                lookup.applyAsDouble("resonance"),
                lookup.applyAsDouble("elementalTaken"),
                lookup.applyAsDouble("revengeDamage"),
                lookup.applyAsDouble("scarArmor"),
                lookup.applyAsDouble("scarMax"),
                lookup.applyAsDouble("guardReduction"),
                lookup.applyAsDouble("guardKnockback"),
                lookup.applyAsDouble("dodgeChance"),
                lookup.applyAsDouble("dodgeArmorLimit"),
                lookup.applyAsDouble("lastStandCooldown"),
                lookup.applyAsDouble("emberShield"),
                lookup.applyAsDouble("thornsReflect"),
                lookup.applyAsDouble("quakeDamage"));
    }

    public void write(FriendlyByteBuf buf) {
        for (String key : KEYS) {
            buf.writeDouble(value(key));
        }
    }

    // 夹取是必须的：缓冲区里出现异常值（比如换弹倍率 0）会让后面的除法或循环出问题，宁可在入口处挡掉
    public static SpecializationValues read(FriendlyByteBuf buf) {
        Map<String, Double> values = new HashMap<>();
        for (String key : KEYS) {
            values.put(key, clampOf(key, buf.readDouble()));
        }
        return of(key -> values.getOrDefault(key, defaultOf(key)));
    }

    // 配置文件的取值区间和网络包的夹取都用它，两边不会各写一套
    public static double minOf(String key) {
        return switch (key) {
            // 时间类和容量不能是 0，否则「间隔为零」会变成无限连击、容量 0 会永远装不满
            case "reloadTime", "attackInterval", "magazine", "manaCost", "spellCooldown", "castTime",
                    "adsTime", "drawTime", "boltTime", "abilityCooldown" -> 0.05D;
            // 射速再低也得能开枪；0.2 = 原射速的五分之一
            case "fireRate" -> 0.2D;
            // 弹速夹得紧：太快子弹一 tick 飞穿好几个区块，碰撞会漏
            case "bulletSpeed" -> 0.2D;
            // 移速倍率再低也得能走，否则玩家被钉在原地
            case "moveSpeed" -> 0.2D;
            // 暴击倍率低于 1 就不叫暴击了
            case "critDamage" -> 1.0D;
            // 攻击距离砍到一半已经很难用了，再低就摸不到人
            case "reach" -> 0.5D;
            // 受到伤害至少一成：不能做成无敌
            case "damageTaken", "elementalTaken" -> 0.1D;
            // 铁枪的人物反冲是加法，软垫枪托要往下减；减到 0 以下铁枪自己按 0 算
            case "blowback" -> -5.0D;
            // 追踪力度也是加法，留出负数给服主做「子弹更难拐弯」的特化
            case "seeking" -> -1.0D;
            default -> 0.0D;
        };
    }

    public static double maxOf(String key) {
        return switch (key) {
            case "executeThreshold", "desperationThreshold", "desperationFloor",
                    "critChance", "lifeSteal", "killRefill", "doubleCast",
                    "killHeal", "frenzyStep", "igniteChance", "slowChance", "weakenChance" -> 1.0D;
            case "frenzyMax", "scarMax" -> 20.0D;
            case "scarArmor", "guardKnockback", "emberShield" -> 1.0D;
            // 减伤、闪避都留口子：到 100% 就是无敌
            case "guardReduction" -> 0.9D;
            case "dodgeChance" -> 0.75D;
            case "dodgeArmorLimit" -> 100.0D;
            case "lastStandCooldown" -> 3600.0D;
            case "thornsReflect" -> 2.0D;
            case "quakeDamage" -> 2.0D;
            case "armorBase", "resonance", "elementalTaken", "revengeDamage" -> 5.0D;
            case "reloadTime", "attackInterval", "magazine", "durability", "critDamage",
                    "manaCost", "spellCooldown", "abilityCooldown" -> 20.0D;
            case "spellLevel" -> 10.0D;
            case "moveSpeed", "gunVolume", "recoil", "castTime",
                    "adsTime", "hipSpread", "aimSpread", "drawTime", "boltTime", "sprintTime" -> 5.0D;
            case "bulletSpeed" -> 2.5D;
            // 射速上限 3 倍：TACZ 客户端按 tick 开火，一秒最多 20 发，再高也打不出来
            case "fireRate" -> 3.0D;
            // 免耗弹封顶 90%：给到 100% 就是无限子弹，弹匣和换弹整套玩法都没了
            case "ammoSave" -> 0.9D;
            case "pierce", "ricochet" -> 10.0D;
            // 追踪力度：铁枪一个追踪火药改装件给 0.1，到 1 就是子弹几乎一 tick 拐到目标身上
            case "seeking" -> 1.0D;
            case "blowback" -> 5.0D;
            case "knockback", "damageTaken" -> 5.0D;
            // 攻击距离最多翻倍：再远就成了隔空砍人，服务端的距离校验也会拦
            case "reach" -> 2.0D;
            case "comboStep" -> 10.0D;
            default -> 100.0D;
        };
    }

    public static double clampOf(String key, double value) {
        if (Double.isNaN(value)) {
            return defaultOf(key);
        }
        return Math.max(minOf(key), Math.min(maxOf(key), value));
    }

    // 倍率类相乘，概率、比例、每层加成相加；层数上限和暴击倍率取大（相加相乘都没道理，暴击倍率相乘会爆炸）。
    // 斩杀、背水的阈值只认真带这个机制的那一侧，见 mechanismThreshold
    public static SpecializationValues combine(SpecializationValues first, SpecializationValues second) {
        return of(key -> {
            double a = first.value(key);
            double b = second.value(key);
            return switch (key) {
                case "critChance", "lifeSteal", "killRefill", "comboStep", "spellLevel", "doubleCast",
                        "ammoSave", "pierce", "killHeal", "frenzyStep",
                        "igniteChance", "slowChance", "weakenChance",
                        "ricochet", "seeking", "blowback",
                        "scarArmor", "guardReduction", "guardKnockback", "dodgeChance",
                        "emberShield", "thornsReflect", "quakeDamage" ->
                        clampOf(key, a + b);
                case "comboMax", "frenzyMax", "critDamage", "scarMax", "dodgeArmorLimit" -> Math.max(a, b);
                // 冷却：0 是没有这个机制，两边都有时取短的
                case "lastStandCooldown" -> a <= 0.0D ? b : b <= 0.0D ? a : Math.min(a, b);
                // 阈值默认值不是中性的（背水下限、斩杀阈值默认都是 0.3），无脑取大会让毫无关系的另一槽拿默认值去压掉真带机制那一侧的过渡区间；
                // 只有真带这个机制的那一侧说了算
                case "executeThreshold" ->
                        mechanismThreshold(first.executeDamage(), second.executeDamage(), a, b);
                case "desperationThreshold", "desperationFloor" ->
                        mechanismThreshold(first.desperationDamage(), second.desperationDamage(), a, b);
                default -> clampOf(key, a * b);
            };
        });
    }

    // 两边都带就取大，只有一边带就听那一边的，谁都没带时取大（没有机制会读它）
    private static double mechanismThreshold(double firstDamage, double secondDamage, double a, double b) {
        boolean firstHas = firstDamage != 1.0D;
        boolean secondHas = secondDamage != 1.0D;
        if (firstHas == secondHas) {
            return Math.max(a, b);
        }
        return firstHas ? a : b;
    }

    // 配置里写的是参考值，每一级从「不变」往参考值走同样的比例，正负面一起缩；穿透、弹射四舍五入，参考值至少 1 时最低给 1，招牌效果不会在低级时整个没了。
    // 层数上限、暴击倍率、斩杀和背水的血线不缩放：缩这些等于改机制本身
    public static SpecializationValues scaled(SpecializationValues reference, double scale) {
        if (scale == 1.0D) {
            return reference;
        }
        return of(key -> {
            double ref = reference.value(key);
            return switch (key) {
                case "comboMax", "frenzyMax", "critDamage",
                        "executeThreshold", "desperationThreshold", "desperationFloor",
                        "scarMax", "dodgeArmorLimit" -> ref;
                // 等级越高冷却越短：系数 0.2 时是参考值的 5 倍
                case "lastStandCooldown" -> ref <= 0.0D || scale <= 0.0D ? 0.0D : clampOf(key, ref / scale);
                case "pierce", "ricochet" -> {
                    double value = Math.round(ref * scale);
                    yield clampOf(key, ref >= 1.0D && scale > 0.0D ? Math.max(1.0D, value) : value);
                }
                case "critChance", "lifeSteal", "killRefill", "comboStep", "spellLevel", "doubleCast",
                        "ammoSave", "killHeal", "frenzyStep",
                        "igniteChance", "slowChance", "weakenChance",
                        "seeking", "blowback",
                        "scarArmor", "guardReduction", "guardKnockback", "dodgeChance",
                        "emberShield", "thornsReflect", "quakeDamage" -> clampOf(key, ref * scale);
                default -> clampOf(key, 1.0D + (ref - 1.0D) * scale);
            };
        });
    }

    public boolean hasFrenzy() {
        return this.frenzyMax >= 1.0D && this.frenzyStep > 0.0D;
    }

    public boolean hasCombo() {
        return this.comboMax >= 1.0D && this.comboStep > 0.0D;
    }
}
