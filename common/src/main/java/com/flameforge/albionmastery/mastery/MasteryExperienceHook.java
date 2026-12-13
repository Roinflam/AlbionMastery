package com.flameforge.albionmastery.mastery;

import com.flameforge.albionmastery.platform.Platform;
import com.flameforge.albionmastery.AmMod;
import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponResolver;
import com.flameforge.albionmastery.weapon.source.KillXpGroup;
import com.flameforge.albionmastery.weapon.source.SourceAdapter;
import com.flameforge.albionmastery.weapon.source.SourceRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import javax.annotation.Nullable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Set;

// 专精经验只认最终掉落值：Mixin 注入在 ForgeEventFactory.getExperienceDrop 的返回处（ForgeEventFactoryMixin），所有监听器都跑完了才轮到它
// 事件监听（LOWEST）只兜底：LOWEST 同桶内按注册顺序，别的模组也用时先后不定，读到的不保证是最终值，所以监听器只暂存
// Mixin 跑到时发放并置位 mixinActive，监听器之后直接跳过；Mixin 没生效（比如 Forge 改了方法签名）则在服务端 tick 末尾兜底发放
public final class MasteryExperienceHook {

    private static volatile boolean mixinActive = false;

    private static final Map<Integer, Pending> PENDING = new ConcurrentHashMap<>();

    private static final String CUSTOM_NPCS_MOD_ID = "customnpcs";

    private MasteryExperienceHook() {
    }

    public static void record(int entityId, Player player, int originalExperience, int droppedExperience) {
        if (mixinActive || !(player instanceof ServerPlayer)) {
            return;
        }
        PENDING.put(entityId, new Pending(player, originalExperience, droppedExperience));
    }

    public static void commitFinal(int entityId, Player player, int originalExperience, int droppedExperience) {
        mixinActive = true;
        PENDING.remove(entityId);
        award(player, originalExperience, droppedExperience);
    }

    // 击杀者得是真人：自动击杀机器的假玩家不算，不然站在刷怪塔旁边就能挂机分经验
    // 旁观者不算，自己把自己弄死不算，杀玩家要看 xpFromPlayerDamage
    // Mixin 和兜底监听两条路都先过这一关，规则只写一份
    public static boolean isEligibleKill(LivingEntity victim, @Nullable Player killer) {
        if (!(killer instanceof ServerPlayer player) || Platform.get().isFakePlayer(player) || player.isSpectator()) {
            return false;
        }
        if (victim == killer) {
            return false;
        }
        return !(victim instanceof Player) || MasteryConfig.COMMON.xpFromPlayerDamage.get();
    }

    // 正常情况下这里永远是空的：Mixin 会在同一次调用里就把暂存项取走
    public static void flushPending() {
        if (PENDING.isEmpty()) {
            return;
        }
        List<Pending> pending = new ArrayList<>(PENDING.values());
        PENDING.clear();
        for (Pending entry : pending) {
            award(entry.player, entry.originalExperience, entry.droppedExperience);
        }
    }

    public static void clear() {
        PENDING.clear();
    }

    // 每个还练得动的玩家都是一份，每人比例按参与人数查表（参考 LoL 的共享经验曲线）：一个人吃满，人越多每人越少，但队伍总收益是上升的
    // 「练得动」是主副手至少有一件可专精武器还没三层全满；全满的人不占人头，不然一个满级大佬站旁边会白白把队友的收益压下去一档
    // 按实体类型的命名空间认，不引用它的任何类，没装也能编译、能跑
    public static boolean isCustomNpc(@Nullable Entity entity) {
        if (entity == null) {
            return false;
        }
        ResourceLocation typeId = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        return typeId != null && CUSTOM_NPCS_MOD_ID.equals(typeId.getNamespace());
    }

    // 走 LivingDeathEvent：NPC 掉经验是自己生成经验球，不走原版那条路，掉落经验事件根本不会触发
    // 区分「明确配置为 0」和「反射读取失败」：最小 / 最大经验都为 0 就是 0，不给专精经验；读不到 NPC 配置才回退到 npcFallbackMobExperience
    // 原始经验大于 1 且倍率大于 0 时，折算后最低按 1 计算
    public static void awardNpcKill(Player killer, LivingEntity npc) {
        var configured = NpcExperienceReader.read(npc);
        double experience = configured.isPresent()
                ? configured.getAsDouble()
                : MasteryConfig.COMMON.npcFallbackMobExperience.get();

        if (experience <= 0.0D) {
            return;
        }

        double multiplier = MasteryConfig.COMMON.npcExperienceMultiplier.get();
        double adjusted = experience * multiplier;
        if (experience > 1.0D && multiplier > 0.0D) {
            adjusted = Math.max(1.0D, adjusted);
        }
        if (adjusted <= 0.0D) {
            return;
        }
        award(killer, adjusted, adjusted);
    }

    private static void award(Player killer, double originalExperience, double droppedExperience) {
        if (!(killer instanceof ServerPlayer player) || Platform.get().isFakePlayer(player)
                || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        // 默认按原版数值算：掉落经验被别的模组放大多少倍，专精经验都不跟着涨
        // 怪最终不掉经验（掉落值 0，比如被取消了）时也不给
        boolean useOriginal = MasteryConfig.COMMON.xpFromOriginalMobExperience.get();
        double dropped = Math.max(0.0D,
                useOriginal && droppedExperience > 0.0D ? originalExperience : droppedExperience);

        double base = MasteryConfig.COMMON.xpPerKill.get()
                + dropped * MasteryConfig.COMMON.xpPerMobExperience.get();
        base *= DimensionXpBonus.multiplierFor(player.level());
        if (base <= 0.0D) {
            return;
        }

        MasteryConfig.Snapshot snapshot = MasteryConfig.serverSnapshot();
        double radius = MasteryConfig.COMMON.nearbyShareRadius.get();
        double radiusSqr = radius * radius;

        // 每个参与者的武器清单只算一次：要查主副手、法术书、法杖，还要解析武器，算一次大几十微秒
        // 群体击杀（一 tick 打死十几只）时重复算会被乘成毫秒级
        List<Participant> participants = new ArrayList<>();
        for (ServerPlayer candidate : level.players()) {
            // 旁观者、假玩家、已经死了还没重生的（开了死亡不掉落时手里照样拿着武器）都不占人头
            if (candidate.isSpectator() || Platform.get().isFakePlayer(candidate) || !candidate.isAlive()) {
                continue;
            }
            if (candidate != player && (radius <= 0.0D
                    || candidate.distanceToSqr(player) > radiusSqr)) {
                continue;
            }
            MasteryData data = MasteryHelper.get(candidate);
            if (data == null) {
                continue;
            }
            List<XpGroup> groups = xpGroups(candidate);
            if (hasRoomToLevel(data, groups, snapshot)) {
                participants.add(new Participant(candidate, data, groups));
            }
        }
        if (participants.isEmpty()) {
            return;
        }

        double share = falloffFor(participants.size());
        long amount = Math.max(1L, Math.round(base * share));
        for (Participant participant : participants) {
            awardTo(participant, amount);
        }
    }

    private record Participant(ServerPlayer player, MasteryData data, List<XpGroup> groups) {
    }

    private static double falloffFor(int count) {
        List<? extends Double> table = MasteryConfig.COMMON.shareFalloff.get();
        if (table.isEmpty()) {
            return 1.0D;
        }
        // 人数超过表长就一直用最后一项，不会越查越少变成 0。
        // 按 Number 取：服主写成 [1, 0.725] 这种整数字面量时 TOML 读出来是 Integer，
        // 按 Double 取会抛 ClassCastException，而这里在击杀流程里，每杀一只都抛
        Object raw = table.get(Math.min(count, table.size()) - 1);
        if (!(raw instanceof Number number)) {
            return 0.0D;
        }
        double value = number.doubleValue();
        if (Double.isNaN(value) || value <= 0.0D) {
            return 0.0D;
        }
        return Math.min(1.0D, value);
    }

    private static boolean hasRoomToLevel(MasteryData data, List<XpGroup> groups,
                                          MasteryConfig.Snapshot snapshot) {
        int cap = snapshot.levelCap(data.getCapStage());
        for (XpGroup group : groups) {
            for (ResolvedWeapon weapon : group.weapons()) {
                if (data.getWeaponLevel(weapon.weaponKey()) < cap
                        || data.getTypeLevel(weapon.typeKey()) < cap
                        || data.getOverallLevel(weapon.overallKey()) < cap) {
                    return true;
                }
            }
        }
        return false;
    }

    private record XpGroup(List<ResolvedWeapon> weapons, double ratio) {
    }

    // 一件物品可能是一串武器（新生魔艺法术书里当前法术用到的每个符文），组内每件都拿；铁魔法的卷轴算，魔法书不算
    // 铁魔法单独一组：饰品栏里的书只给法术栏里当前选中的法术，才不会拿一本满书随便杀点东西就十来个法术一起涨
    private static List<XpGroup> xpGroups(ServerPlayer player) {
        List<XpGroup> groups = new ArrayList<>(3);
        double offhandRatio = MasteryConfig.COMMON.offhandXpRatio.get();
        groups.add(new XpGroup(handWeapons(player, player.getMainHandItem()), 1.0D));
        groups.add(new XpGroup(handWeapons(player, player.getOffhandItem()), offhandRatio));
        List<KillXpGroup> extra = new ArrayList<>(2);
        for (SourceAdapter adapter : SourceRegistry.adapters()) {
            adapter.killXpGroups(player, offhandRatio, extra);
        }
        for (KillXpGroup group : extra) {
            groups.add(new XpGroup(group.weapons(), group.ratio()));
        }
        return groups;
    }

    // 铁魔法的魔法书在这里不算：书只能装在饰品栏里用，拿在手上放不出东西，它那份走「当前选中的法术」那一组
    // 卷轴和附魔进武器里的法术照算，那是真拿在手上用的
    private static List<ResolvedWeapon> handWeapons(ServerPlayer player, ItemStack stack) {
        for (SourceAdapter adapter : SourceRegistry.adapters()) {
            if (adapter.excludeFromHandXp(stack, player)) {
                return List.of();
            }
        }
        return WeaponResolver.resolveAll(stack);
    }

    public enum TomeResult {
        USED,
        NO_TARGET,
        NO_ROOM
    }

    // 书占着一只手，经验给另一只手的武器（全额，不按副手折扣），外加各来源平时击杀也会带上的那几组（选中的法术、身上的防具）
    public static TomeResult useTome(ServerPlayer player, InteractionHand tomeHand, long xp) {
        MasteryData data = MasteryHelper.get(player);
        if (data == null) {
            return TomeResult.NO_TARGET;
        }
        MasteryConfig.Snapshot snapshot = MasteryConfig.serverSnapshot();
        InteractionHand other = tomeHand == InteractionHand.MAIN_HAND
                ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        List<XpGroup> groups = new ArrayList<>(3);
        groups.add(new XpGroup(handWeapons(player, player.getItemInHand(other)), 1.0D));
        List<KillXpGroup> extra = new ArrayList<>(2);
        for (SourceAdapter adapter : SourceRegistry.adapters()) {
            adapter.killXpGroups(player, MasteryConfig.COMMON.offhandXpRatio.get(), extra);
        }
        for (KillXpGroup group : extra) {
            groups.add(new XpGroup(group.weapons(), group.ratio()));
        }
        if (groups.stream().allMatch(group -> group.weapons().isEmpty())) {
            return TomeResult.NO_TARGET;
        }
        if (!hasRoomToLevel(data, groups, snapshot)) {
            return TomeResult.NO_ROOM;
        }
        awardTo(new Participant(player, data, groups), xp);
        return TomeResult.USED;
    }

    private static void awardTo(Participant participant, long amount) {
        MasteryData data = participant.data();
        Set<String> awarded = new HashSet<>(4);
        // 类型和总体这次已经记过的键：一个法术好几个符文、主副手同一来源时，
        // 武器各拿各的，但类型和总体只记一份，不因为手里武器多就翻倍
        Set<String> credited = new HashSet<>(4);
        double multiRatio = MasteryConfig.COMMON.multiWeaponXpRatio.get();

        for (XpGroup group : participant.groups()) {
            List<ResolvedWeapon> weapons = group.weapons();
            if (weapons.isEmpty()) {
                continue;
            }
            long give = Math.round(amount * group.ratio());
            if (weapons.size() > 1) {
                give = Math.round(give * multiRatio);
            }
            if (give <= 0L) {
                continue;
            }
            for (ResolvedWeapon weapon : weapons) {
                if (!awarded.add(weapon.weaponKey())) {
                    continue;
                }
                try {
                    MasteryHelper.awardXp(data, weapon, give, MasteryConfig.serverSnapshot(), true, credited);
                } catch (Exception exception) {
                    AmMod.LOGGER.error("发放击杀专精经验失败: {}", weapon.weaponKey(), exception);
                }
            }
        }
    }

    private record Pending(Player player, int originalExperience, int droppedExperience) {
    }
}


