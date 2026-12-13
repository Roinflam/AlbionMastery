package com.flameforge.albionmastery.mastery.spec;

import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.config.SpecRules;
import com.flameforge.albionmastery.config.SpecializationValues;
import com.flameforge.albionmastery.mastery.MasteryData;
import com.flameforge.albionmastery.mastery.MasteryHelper;
import com.flameforge.albionmastery.mastery.rank.MasteryRank;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.WeaponResolver;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;

// 两端的数据不在同一处：服务端的专精数据在玩家 Capability 上，客户端的 Capability 是空的，数据在 ClientMasteryCache。
// 客户端那条路径经 ClientView 走，由客户端入口登记，专用服务端不会加载到客户端类。
public final class SpecializationEffects {

    public interface ClientView {
        boolean isLocalPlayer(Player player);

        @Nullable
        MasteryData data();

        @Nullable
        MasteryConfig.Snapshot snapshot();
    }

    @Nullable
    private static volatile ClientView clientView;

    private SpecializationEffects() {
    }

    public static void setClientView(@Nullable ClientView view) {
        clientView = view;
    }

    public static SpecializationValues forStack(@Nullable LivingEntity entity,
                                                @Nullable ItemStack stack) {
        if (!(entity instanceof Player player) || stack == null || stack.isEmpty()) {
            return SpecializationValues.NEUTRAL;
        }
        boolean client = player.level().isClientSide();
        if (client && !isLocalPlayer(player)) {
            return SpecializationValues.NEUTRAL;
        }
        MasteryConfig.Snapshot snapshot = client ? clientSnapshot() : MasteryConfig.serverSnapshot();
        ResolvedWeapon weapon = WeaponResolver.resolve(stack, snapshot.splitMeleeByPack);
        if (weapon == null) {
            return SpecializationValues.NEUTRAL;
        }
        MasteryData data = client ? clientData() : MasteryHelper.get(player);
        return forData(data, weapon, snapshot);
    }

    // 客户端只有本机玩家的专精数据，别人的一律算不出（返回中性值）；要退回同步属性的地方靠它分流。
    public static boolean hasLocalData(@Nullable LivingEntity entity) {
        return entity instanceof Player player
                && (!player.level().isClientSide() || isLocalPlayer(player));
    }

    // 法术不是物品，施法、冷却、法术等级这些事件里只有法术本身、没有物品堆可解析，走这个入口。
    public static SpecializationValues forWeapon(@Nullable LivingEntity entity,
                                                 @Nullable ResolvedWeapon weapon) {
        if (!(entity instanceof Player player) || weapon == null) {
            return SpecializationValues.NEUTRAL;
        }
        boolean client = player.level().isClientSide();
        if (client && !isLocalPlayer(player)) {
            return SpecializationValues.NEUTRAL;
        }
        MasteryConfig.Snapshot snapshot = client ? clientSnapshot() : MasteryConfig.serverSnapshot();
        MasteryData data = client ? clientData() : MasteryHelper.get(player);
        return forData(data, weapon, snapshot);
    }

    // 一个法术里好几个符文属于同一份配置时，靠它去重。
    public static String configKeyFor(@Nullable LivingEntity entity, ResolvedWeapon weapon) {
        if (!(entity instanceof Player player)) {
            return weapon.typeKey();
        }
        boolean client = player.level().isClientSide();
        MasteryData data = client ? (isLocalPlayer(player) ? clientData() : null) : MasteryHelper.get(player);
        return data == null ? weapon.typeKey() : data.specConfigKey(weapon.typeKey(), weapon.weaponKey());
    }

    @Nullable
    public static MasteryHelper.Bonus bonusFor(@Nullable LivingEntity entity,
                                               @Nullable ResolvedWeapon weapon) {
        if (!(entity instanceof Player player) || weapon == null) {
            return null;
        }
        boolean client = player.level().isClientSide();
        if (client && !isLocalPlayer(player)) {
            return null;
        }
        MasteryConfig.Snapshot snapshot = client ? clientSnapshot() : MasteryConfig.serverSnapshot();
        MasteryData data = client ? clientData() : MasteryHelper.get(player);
        if (data == null) {
            return null;
        }
        return MasteryHelper.computeBonus(data, weapon, snapshot);
    }

    // 客户端缓存里只有本机玩家的数据。别人在屏幕上开枪、开镜时 TACZ 也会走进被特化改过的方法，
    // 拿本机的特化去套他会让动画、射速预测全乱，所以一律按中性值，他的真实效果在服务端算。
    private static boolean isLocalPlayer(Player player) {
        ClientView view = clientView;
        return view != null && view.isLocalPlayer(player);
    }

    @Nullable
    private static MasteryData clientData() {
        ClientView view = clientView;
        return view == null ? null : view.data();
    }

    private static MasteryConfig.Snapshot clientSnapshot() {
        ClientView view = clientView;
        MasteryConfig.Snapshot snapshot = view == null ? null : view.snapshot();
        return snapshot == null ? MasteryConfig.Snapshot.createDefault() : snapshot;
    }

    // 显示的价格和实际扣的价格必须一致的地方都走这个方法：
    // COMMON 配置在专用服务端和客户端是两份独立文件，直接读本端配置，轮盘上写的法力和真正扣的法力可能不是一个数。
    @Nullable
    public static MasteryData dataFor(Player player) {
        if (!player.level().isClientSide()) {
            return MasteryHelper.get(player);
        }
        return isLocalPlayer(player) ? clientData() : null;
    }

    public static MasteryConfig.Snapshot snapshotFor(Player player) {
        return player.level().isClientSide() ? clientSnapshot() : MasteryConfig.serverSnapshot();
    }

    // 特化按类型选，不按来源：枪械底下的步枪和霰弹枪玩法差得远，共用一个特化没有意义。
    public static SpecializationValues forData(@Nullable MasteryData data, String typeKey,
                                               MasteryConfig.Snapshot snapshot) {
        return forData(data, typeKey, null, snapshot);
    }

    public static SpecializationValues forData(@Nullable MasteryData data, ResolvedWeapon weapon,
                                               MasteryConfig.Snapshot snapshot) {
        return forData(data, weapon.typeKey(), weapon.weaponKey(), snapshot);
    }

    // 槽 1 的武器门槛没过就一个槽都不生效；weaponKey 为 null（只问类型）时，类型里有一件武器过了门槛就算过。
    public static SpecializationValues forData(@Nullable MasteryData data, String typeKey,
                                               @Nullable String weaponKey,
                                               MasteryConfig.Snapshot snapshot) {
        if (data == null || !snapshot.enableSpecialization) {
            return SpecializationValues.NEUTRAL;
        }
        if (weaponKey != null ? !weaponPassesGate(data, typeKey, weaponKey, snapshot)
                : !anyWeaponPassesGate(data, typeKey, snapshot)) {
            return SpecializationValues.NEUTRAL;
        }
        SpecRules rules = snapshot.specRules;
        String configKey = data.specConfigKey(typeKey, weaponKey);
        String providerId = WeaponKeys.providerOf(typeKey);
        SpecializationValues result = null;
        Specialization[] applied = new Specialization[rules.slotCount];
        int appliedCount = 0;
        for (int slot = 1; slot <= rules.slotCount; slot++) {
            if (!slotConditionMet(data, typeKey, slot, snapshot)) {
                continue;
            }
            Specialization spec = configuredSpec(data, configKey, providerId, slot);
            if (spec == null || clashes(spec, applied, appliedCount)) {
                // 同系的只吃前面那个槽：旧存档里「扩容弹匣 + 弹鼓」这类组合照样留在存档里，只是不生效，界面上会标出来
                continue;
            }
            boolean breakthrough = usesBreakthrough(data, typeKey, spec, slot, rules);
            int level = breakthrough ? data.getBreakthrough(typeKey, spec.key()) : data.getSpecLevel(spec.key());
            if (level <= 0) {
                continue;
            }
            SpecializationValues values = snapshot.specValues(spec, breakthrough, level);
            result = result == null ? values : SpecializationValues.combine(result, values);
            applied[appliedCount++] = spec;
        }
        return result == null ? SpecializationValues.NEUTRAL : result;
    }

    public static boolean usesBreakthrough(MasteryData data, String typeKey, Specialization spec, int slot,
                                           SpecRules rules) {
        if (rules.singleSlot()) {
            return data.getBreakthrough(typeKey, spec.key()) > 0;
        }
        return rules.isBreakthroughSlot(slot);
    }

    public static int levelInSlot(MasteryData data, String typeKey, Specialization spec, int slot,
                                  SpecRules rules) {
        return usesBreakthrough(data, typeKey, spec, slot, rules)
                ? data.getBreakthrough(typeKey, spec.key()) : data.getSpecLevel(spec.key());
    }

    private static boolean clashes(Specialization spec, Specialization[] applied, int count) {
        for (int i = 0; i < count; i++) {
            if (applied[i] == spec || spec.conflictsWith(applied[i])) {
                return true;
            }
        }
        return false;
    }

    @Nullable
    private static Specialization configuredSpec(MasteryData data, String configKey, @Nullable String providerId,
                                                 int slot) {
        Specialization spec = Specialization.byKey(data.getSpecialization(configKey, slot));
        // 特化归属的来源要和类型键的来源对得上，否则是存档里的脏数据（比如类型被重新分过组）
        if (spec == null || spec.isStandard() || !spec.sourceId().equals(providerId)) {
            return null;
        }
        return spec;
    }

    // 不管同系冲突，冲突在 forData 里按槽位顺序处理。
    @Nullable
    public static Specialization activeSpec(MasteryData data, String typeKey, @Nullable String weaponKey,
                                            int slot, MasteryConfig.Snapshot snapshot) {
        if (!isSlotActive(data, typeKey, weaponKey, slot, snapshot)) {
            return null;
        }
        Specialization spec = configuredSpec(data, data.specConfigKey(typeKey, weaponKey),
                WeaponKeys.providerOf(typeKey), slot);
        if (spec == null || levelInSlot(data, typeKey, spec, slot, snapshot.specRules) <= 0) {
            return null;
        }
        return spec;
    }

    public static boolean isSlotActive(MasteryData data, String typeKey, @Nullable String weaponKey,
                                       int slot, MasteryConfig.Snapshot snapshot) {
        return isSlotUnlocked(data, typeKey, weaponKey, slot, snapshot);
    }

    public static boolean isSlotUnlocked(@Nullable MasteryData data, String typeKey, int slot,
                                         MasteryConfig.Snapshot snapshot) {
        return isSlotUnlocked(data, typeKey, null, slot, snapshot);
    }

    public static boolean isSlotUnlocked(@Nullable MasteryData data, String typeKey, @Nullable String weaponKey,
                                         int slot, MasteryConfig.Snapshot snapshot) {
        if (data == null || !snapshot.enableSpecialization || WeaponKeys.providerOf(typeKey) == null) {
            return false;
        }
        if (!slotConditionMet(data, typeKey, slot, snapshot)) {
            return false;
        }
        return weaponKey != null ? weaponPassesGate(data, typeKey, weaponKey, snapshot)
                : anyWeaponPassesGate(data, typeKey, snapshot);
    }

    public enum SlotNeed {
        NONE,
        TYPE,
        SOURCE
    }

    public static SlotNeed slotNeed(int slot) {
        return switch (slot) {
            case 2, 4 -> SlotNeed.TYPE;
            case 3 -> SlotNeed.SOURCE;
            default -> SlotNeed.NONE;
        };
    }

    public static int slotNeedLevel(int slot, MasteryConfig.Snapshot snapshot) {
        SpecRules rules = snapshot.specRules;
        int percent = switch (slot) {
            case 2 -> rules.slot2TypePercent;
            case 3 -> rules.slot3SourcePercent;
            case 4 -> rules.slot4TypePercent;
            default -> 0;
        };
        return SpecRules.levelOf(percent, snapshot.maxLevel);
    }

    public static boolean slotConditionMet(MasteryData data, String typeKey, int slot,
                                           MasteryConfig.Snapshot snapshot) {
        if (slot < 1 || slot > snapshot.specRules.slotCount) {
            return false;
        }
        int need = slotNeedLevel(slot, snapshot);
        return switch (slotNeed(slot)) {
            case TYPE -> data.getTypeLevel(typeKey) >= need;
            case SOURCE -> {
                String providerId = WeaponKeys.providerOf(typeKey);
                yield providerId != null && data.getOverallLevel(WeaponKeys.overallKey(providerId)) >= need;
            }
            case NONE -> true;
        };
    }

    public static boolean typeBypassesGate(MasteryData data, String typeKey, MasteryConfig.Snapshot snapshot) {
        int percent = snapshot.specRules.typeBypassPercent;
        return percent > 0 && data.getTypeLevel(typeKey) >= SpecRules.levelOf(percent, snapshot.maxLevel);
    }

    public static int rankOf(MasteryData data, MasteryConfig.Snapshot snapshot) {
        return MasteryRank.rankFor(MasteryRank.rankXpForLevelSum(data.getTotalWeaponLevels(),
                snapshot.rankXpPerWeaponLevel));
    }

    public static int rankReduction(MasteryData data, String typeKey, MasteryConfig.Snapshot snapshot) {
        SpecRules rules = snapshot.specRules;
        if (rules.rankReductionPercentPerStep <= 0
                || data.getMaxedWeaponCount(typeKey) < rules.rankReductionMaxedWeaponsInType) {
            return 0;
        }
        return rules.rankReductionLevels(rankOf(data, snapshot), snapshot.maxLevel);
    }

    public static int baseWeaponGate(MasteryConfig.Snapshot snapshot) {
        return SpecRules.levelOf(snapshot.specRules.slot1WeaponPercent, snapshot.maxLevel);
    }

    public static int weaponGate(MasteryData data, String typeKey, MasteryConfig.Snapshot snapshot) {
        return Math.max(1, baseWeaponGate(snapshot) - rankReduction(data, typeKey, snapshot));
    }

    // 开火、命中每次都会走到，先查便宜的条件，段位最后才算。
    public static boolean weaponPassesGate(MasteryData data, String typeKey, String weaponKey,
                                           MasteryConfig.Snapshot snapshot) {
        int level = data.getWeaponLevel(weaponKey);
        if (level >= baseWeaponGate(snapshot) || typeBypassesGate(data, typeKey, snapshot)) {
            return true;
        }
        return level > 0 && level >= weaponGate(data, typeKey, snapshot);
    }

    // 要遍历武器表，不要放到热路径上。
    public static boolean anyWeaponPassesGate(MasteryData data, String typeKey, MasteryConfig.Snapshot snapshot) {
        if (typeBypassesGate(data, typeKey, snapshot) || data.getMaxedWeaponCount(typeKey) > 0) {
            return true;
        }
        int gate = weaponGate(data, typeKey, snapshot);
        for (MasteryData.WeaponRecord record : data.getWeaponsView().values()) {
            if (typeKey.equals(record.typeKey) && record.level >= gate) {
                return true;
            }
        }
        return false;
    }

    // 不用严格的 100%：怪物身上挂个中毒、掉一格血就不算满血了，那条件几乎永远不成立。
    private static final double FRESH_RATIO = 0.95D;

    // 所有「看情况」的倍率放在一起算，三个来源的战斗处理器只调一次，不会出现枪械支持残血斩杀、近战忘了加这种漏。
    // 用不到的维度是中性值，乘上去等于没乘。
    public static double conditionalMultiplier(SpecializationValues values,
                                               @Nullable LivingEntity attacker,
                                               @Nullable LivingEntity target,
                                               @Nullable Boolean headShot) {
        double multiplier = 1.0D;

        if (target != null) {
            multiplier *= targetMultiplier(values, attacker, target);
        }

        if (headShot != null) {
            multiplier *= headShot ? values.headShotDamage() : values.bodyShotDamage();
        }

        multiplier *= selfMultiplier(values, attacker);
        return Math.max(0.0D, multiplier);
    }

    // 单独拿出来给拔刀剑用：刀身斩击在挥出去之前的事件里结算，那时还不知道砍中谁，
    // 只能先乘和目标无关的部分，等真正命中时再补这一层。
    public static double targetMultiplier(SpecializationValues values, @Nullable LivingEntity attacker,
                                          LivingEntity target) {
        double multiplier = target instanceof Player ? values.vsPlayerDamage() : values.vsMobDamage();
        // 护甲为 0 的目标吃不到「贯甲」的好处，这是那个特化的代价，不是漏算
        multiplier *= target.getArmorValue() > 0.0F
                ? values.armoredDamage() : values.unarmoredDamage();

        double ratio = healthRatio(target);
        if (ratio <= values.executeThreshold()) {
            multiplier *= values.executeDamage();
        } else if (ratio >= FRESH_RATIO) {
            multiplier *= values.freshDamage();
        }

        if (attacker != null && values.backstabDamage() != 1.0D && isBehind(attacker, target)) {
            multiplier *= values.backstabDamage();
        }
        if (attacker != null && (values.nearDamage() != 1.0D || values.farDamage() != 1.0D)) {
            double distanceSq = attacker.distanceToSqr(target);
            if (distanceSq <= NEAR_DISTANCE * NEAR_DISTANCE) {
                multiplier *= values.nearDamage();
            } else if (distanceSq >= FAR_DISTANCE * FAR_DISTANCE) {
                multiplier *= values.farDamage();
            }
        }
        return Math.max(0.0D, multiplier);
    }

    public static final double NEAR_DISTANCE = 6.0D;

    public static final double FAR_DISTANCE = 24.0D;

    // 朝向用头的朝向：生物转头比转身快，看的是它在看哪。只看水平面，站高站低不影响。
    public static boolean isBehind(LivingEntity attacker, LivingEntity target) {
        double dx = attacker.getX() - target.getX();
        double dz = attacker.getZ() - target.getZ();
        double length = Math.sqrt(dx * dx + dz * dz);
        if (length < 1.0E-4D) {
            return false;
        }
        double yaw = Math.toRadians(target.getYHeadRot());
        // Minecraft 的朝向：yaw = 0 面朝 +Z，向 -X 转为正
        double lookX = -Math.sin(yaw);
        double lookZ = Math.cos(yaw);
        // 攻击者方向和目标朝向的夹角余弦 < -0.5，即夹角大于 120°，算在背后
        return (dx * lookX + dz * lookZ) / length < -0.5D;
    }

    public static double selfMultiplier(SpecializationValues values, @Nullable LivingEntity attacker) {
        double multiplier = 1.0D;
        if (attacker != null && values.desperationDamage() != 1.0D) {
            double ratio = healthRatio(attacker);
            double threshold = values.desperationThreshold();
            if (threshold > 0.0D && ratio < threshold) {
                // 在开始生效和吃满两条血线之间线性过渡：一刀切会让玩家在阈值上下反复横跳；
                // 插值到 0 血才吃满，又等于加成只在快死的那一瞬间有意义
                double floor = Math.min(values.desperationFloor(), threshold);
                double span = threshold - floor;
                double t = span <= 0.0D ? 1.0D
                        : Math.max(0.0D, Math.min(1.0D, (threshold - ratio) / span));
                multiplier *= 1.0D + (values.desperationDamage() - 1.0D) * t;
            }
        }
        // 嗜战层数只在服务端记
        if (attacker instanceof ServerPlayer player) {
            multiplier *= FrenzyTracker.multiplier(player, values);
        }
        return Math.max(0.0D, multiplier);
    }

    // 暴击和「看情况」的倍率是独立的一层：先算条件倍率再乘暴击，三个来源的战斗处理器各自在改伤害之前调一次。
    // 概率为 0 的特化直接返回 1.0，不消耗随机数。
    public static double critMultiplier(SpecializationValues values, RandomSource random) {
        double chance = values.critChance();
        if (chance <= 0.0D || values.critDamage() <= 1.0D) {
            return 1.0D;
        }
        return random.nextDouble() < chance ? values.critDamage() : 1.0D;
    }

    private static double healthRatio(LivingEntity entity) {
        float max = entity.getMaxHealth();
        if (max <= 0.0F) {
            return 1.0D;
        }
        return Math.max(0.0D, Math.min(1.0D, entity.getHealth() / max));
    }

    public static boolean isUnlocked(@Nullable MasteryData data, String typeKey,
                                     MasteryConfig.Snapshot snapshot) {
        if (data == null || !snapshot.enableSpecialization) {
            return false;
        }
        return isSlotUnlocked(data, typeKey, 1, snapshot);
    }
}
