package com.flameforge.albionmastery.mastery.spec;

import com.flameforge.albionmastery.AmMod;
import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.config.SpecializationValues;
import com.flameforge.albionmastery.mastery.MasteryData;
import com.flameforge.albionmastery.mastery.MasteryHelper;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.WeaponResolver;
import com.flameforge.albionmastery.weapon.compat.BowSupport;
import com.flameforge.albionmastery.weapon.source.SourceAdapter;
import com.flameforge.albionmastery.weapon.source.SourceRegistry;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;

// 挂在玩家身上而不是物品上：物品的属性修饰符和玩家无关，而特化是玩家选的，同一把枪在两个人手里移速可能不一样。
// 只在服务端做：MOVEMENT_SPEED 会自动同步给客户端，不用再发包；用 ADD_MULTIPLIED_TOTAL 和其它模组的加减速相乘而不是相加；固定 ID，每次先摘旧的再挂新的，不会叠出两个。
public final class SpecMoveSpeed {

    private static final ResourceLocation MODIFIER_ID = id("spec_move_speed");

    private static final ResourceLocation ATTACK_SPEED_ID = id("spec_attack_speed");

    private static final ResourceLocation REACH_ID = id("spec_entity_reach");

    private static final ResourceLocation DRAW_SPEED_ID = id("visual_draw_speed");

    private static final ResourceLocation MELEE_SPEED_ID = id("visual_melee_speed");

    private static final ResourceLocation RELOAD_SPEED_ID = id("visual_reload_speed");

    private static final ResourceLocation CAST_SPEED_ID = id("visual_cast_speed");

    private SpecMoveSpeed() {
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(AmMod.MOD_ID, path);
    }

    public static void refresh(ServerPlayer player) {
        ItemStack main = player.getMainHandItem();
        ResolvedWeapon weapon = currentWeapon(player, main);
        SpecializationValues values = currentValues(player, weapon);
        String provider = weapon == null ? "" : weapon.providerId();
        apply(player, Attributes.MOVEMENT_SPEED, MODIFIER_ID, values.moveSpeed());
        // 攻击间隔倍率 0.75 = 攻速 ×(1/0.75)。
        // 哪些来源吃原版攻速属性由各来源的适配器说了算，加来源时登记一次即可，免得漏掉某个来源让攻速特化成了空操作
        SourceAdapter adapter = SourceRegistry.get(provider);
        boolean vanillaMelee = adapter != null ? adapter.usesVanillaMeleeAttributes()
                : WeaponKeys.usesVanillaMeleeAttributes(provider);
        apply(player, Attributes.ATTACK_SPEED, ATTACK_SPEED_ID,
                vanillaMelee ? speedOf(values.attackInterval()) : 1.0D);
        // 攻击距离同理只给吃原版属性的来源：近战附属用自己的判定盒，拔刀剑有自己的斩击范围，都不看这个属性。
        // 原版的实体交互距离属性会同步给客户端，准星选中实体的距离跟着变
        apply(player, Attributes.ENTITY_INTERACTION_RANGE, REACH_ID,
                vanillaMelee ? values.reach() : 1.0D);

        // 下面三个是「画面该放多快」，会同步给所有看得见这个玩家的客户端（见 SpecVisualAttributes）；
        // 拉弓那条同时也是拉弦计时的倍速，所以两端读的是同一个数
        apply(player, SpecVisualAttributes.DRAW_SPEED.get(), DRAW_SPEED_ID,
                BowSupport.isBowOrCrossbow(main) ? positive(values.drawSpeed()) : 1.0D);
        apply(player, SpecVisualAttributes.MELEE_SPEED.get(), MELEE_SPEED_ID,
                WeaponKeys.PROVIDER_LRTACTICAL_MELEE.equals(provider)
                        ? speedOf(values.attackInterval()) : 1.0D);
        apply(player, SpecVisualAttributes.RELOAD_SPEED.get(), RELOAD_SPEED_ID,
                WeaponKeys.PROVIDER_TACZ_GUN.equals(provider) ? speedOf(values.reloadTime()) : 1.0D);
        // 正在拉的那把弓说了算：主手是剑、副手在拉弓时，上面那条会把倍速按主手写成 1.0，
        // 而刷新随时可能被别的事（涨经验、物品耐久变化）触发，拉到一半就变回原速
        if (player.isUsingItem()) {
            refreshDrawSpeed(player, player.getUseItem());
        }
    }

    // 副手也能拉弓，而 refresh 按主手算；开始使用那一刻按真正在用的那把重挂一次
    public static void refreshDrawSpeed(ServerPlayer player, ItemStack using) {
        if (!BowSupport.isBowOrCrossbow(using)) {
            return;
        }
        SpecializationValues values = currentValues(player, currentWeapon(player, using));
        apply(player, SpecVisualAttributes.DRAW_SPEED.get(), DRAW_SPEED_ID,
                positive(values.drawSpeed()));
    }

    // 不在 refresh 里按主手算：法术可能是副手的卷轴放的，每个法术的配置也不同，只有开始施法那一刻才知道是哪个
    public static void refreshCastSpeed(ServerPlayer player, double timeFactor) {
        apply(player, SpecVisualAttributes.CAST_SPEED.get(), CAST_SPEED_ID, speedOf(timeFactor));
    }

    private static double speedOf(double timeFactor) {
        return timeFactor > 0.0D && Double.isFinite(timeFactor) ? 1.0D / timeFactor : 1.0D;
    }

    private static double positive(double value) {
        return value > 0.0D && Double.isFinite(value) ? value : 1.0D;
    }

    private static void apply(ServerPlayer player, Holder<Attribute> attribute,
                              ResourceLocation id, double multiplier) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        AttributeModifier existing = instance.getModifier(id);
        double wanted = multiplier - 1.0D;

        // 已经挂着同样的值就什么都不做：主手 NBT 每次变化都会调到这里，枪械开一枪就变一次，不能每次摘了重挂
        if (existing != null && Math.abs(existing.amount() - wanted) < 1.0E-9D) {
            return;
        }
        if (existing != null) {
            instance.removeModifier(id);
        }
        if (Math.abs(wanted) < 1.0E-9D) {
            return;
        }
        // 不用 addOrUpdateTransientModifier：它按引用比新旧修饰符，新建的对象永远算「变了」，
        // 每次都会标脏、向客户端同步属性；上面两段提前返回也就白写了
        instance.addTransientModifier(new AttributeModifier(
                id, wanted, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        AmMod.LOGGER.debug("玩家 {} 的特化修饰符 {} 更新为 x{}",
                player.getGameProfile().getName(), id, multiplier);
    }

    public static void remove(ServerPlayer player) {
        AttributeInstance move = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (move != null && move.getModifier(MODIFIER_ID) != null) {
            move.removeModifier(MODIFIER_ID);
        }
        AttributeInstance attack = player.getAttribute(Attributes.ATTACK_SPEED);
        if (attack != null && attack.getModifier(ATTACK_SPEED_ID) != null) {
            attack.removeModifier(ATTACK_SPEED_ID);
        }
        AttributeInstance reach = player.getAttribute(Attributes.ENTITY_INTERACTION_RANGE);
        if (reach != null && reach.getModifier(REACH_ID) != null) {
            reach.removeModifier(REACH_ID);
        }
        removeOne(player, SpecVisualAttributes.DRAW_SPEED.get(), DRAW_SPEED_ID);
        removeOne(player, SpecVisualAttributes.MELEE_SPEED.get(), MELEE_SPEED_ID);
        removeOne(player, SpecVisualAttributes.RELOAD_SPEED.get(), RELOAD_SPEED_ID);
        removeOne(player, SpecVisualAttributes.CAST_SPEED.get(), CAST_SPEED_ID);
    }

    private static void removeOne(ServerPlayer player, Holder<Attribute> attribute, ResourceLocation id) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance != null && instance.getModifier(id) != null) {
            instance.removeModifier(id);
        }
    }

    private static SpecializationValues currentValues(ServerPlayer player,
                                                      @javax.annotation.Nullable ResolvedWeapon weapon) {
        MasteryConfig.Snapshot snapshot = MasteryConfig.serverSnapshot();
        if (!snapshot.enableSpecialization || weapon == null) {
            return SpecializationValues.NEUTRAL;
        }
        MasteryData data = MasteryHelper.get(player);
        return SpecializationEffects.forData(data, weapon, snapshot);
    }

    @javax.annotation.Nullable
    private static ResolvedWeapon currentWeapon(ServerPlayer player, ItemStack stack) {
        MasteryConfig.Snapshot snapshot = MasteryConfig.serverSnapshot();
        if (!snapshot.enableSpecialization) {
            return null;
        }
        return WeaponResolver.resolve(stack, snapshot.splitMeleeByPack);
    }
}
