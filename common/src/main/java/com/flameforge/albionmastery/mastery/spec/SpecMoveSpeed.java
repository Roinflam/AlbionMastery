package com.flameforge.albionmastery.mastery.spec;

import com.flameforge.albionmastery.AmMod;
import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.config.SpecializationValues;
import com.flameforge.albionmastery.mastery.MasteryData;
import com.flameforge.albionmastery.mastery.MasteryHelper;
import com.flameforge.albionmastery.platform.PlatformAttributes;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.WeaponResolver;
import com.flameforge.albionmastery.weapon.source.SourceAdapter;
import com.flameforge.albionmastery.weapon.source.SourceRegistry;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.UUID;
import com.flameforge.albionmastery.weapon.compat.BowSupport;
import net.minecraft.world.item.ItemStack;

// 挂在玩家的属性实例上而不是物品上：物品的属性修饰符和玩家无关，而特化是玩家选的，同一把枪在两个人手里移速可能不一样。
// 只在服务端做：MOVEMENT_SPEED 会自动同步给客户端，不用再发包；固定 UUID、刷新先摘旧的再挂新的，不会叠加；用 MULTIPLY_TOTAL，和其它模组的加减速相乘而不是相加
public final class SpecMoveSpeed {

    private static final UUID MODIFIER_ID = UUID.fromString("7c1d3a2e-5b6f-4e8a-9d0c-1f2e3d4c5b6a");

    private static final String MODIFIER_NAME = "albionmastery:spec_move_speed";

    private static final UUID ATTACK_SPEED_ID = UUID.fromString("3e9f7a1c-2d4b-4c6e-8f0a-5b7d9e1f3a2c");

    private static final String ATTACK_SPEED_NAME = "albionmastery:spec_attack_speed";

    private static final UUID REACH_ID = UUID.fromString("5a8c2e4f-7b1d-4f3a-9c6e-2d8b4a0f6e13");

    private static final String REACH_NAME = "albionmastery:spec_entity_reach";

    private static final UUID DRAW_SPEED_ID = UUID.fromString("b4f1c6a9-3e27-4d58-8a1b-6c9d0e5f7a24");

    private static final String DRAW_SPEED_NAME = "albionmastery:visual_draw_speed";

    private static final UUID MELEE_SPEED_ID = UUID.fromString("1d6e8b03-5a4c-42f7-9e1d-83b5c7a0f6d2");

    private static final String MELEE_SPEED_NAME = "albionmastery:visual_melee_speed";

    private static final UUID RELOAD_SPEED_ID = UUID.fromString("8c2a5f16-9b70-4e3d-a45c-0f1e6d8b2937");

    private static final String RELOAD_SPEED_NAME = "albionmastery:visual_reload_speed";

    private static final UUID CAST_SPEED_ID = UUID.fromString("6b3d9e42-0c85-4a17-b2f6-7d4e1a8c30b5");

    private static final String CAST_SPEED_NAME = "albionmastery:visual_cast_speed";

    private SpecMoveSpeed() {
    }

    public static void refresh(ServerPlayer player) {
        ItemStack main = player.getMainHandItem();
        ResolvedWeapon weapon = currentWeapon(player, main);
        SpecializationValues values = currentValues(player, weapon);
        String provider = weapon == null ? "" : weapon.providerId();
        apply(player, Attributes.MOVEMENT_SPEED, MODIFIER_ID, MODIFIER_NAME, values.moveSpeed());
        // 攻击间隔倍率 0.75 = 攻速 ×(1/0.75)。
        // 哪些来源吃原版攻速属性由各来源的适配器说了算，加来源时登记一次即可，免得漏掉某个来源让攻速特化成了空操作
        SourceAdapter adapter = SourceRegistry.get(provider);
        boolean vanillaMelee = adapter != null ? adapter.usesVanillaMeleeAttributes()
                : WeaponKeys.usesVanillaMeleeAttributes(provider);
        apply(player, Attributes.ATTACK_SPEED, ATTACK_SPEED_ID, ATTACK_SPEED_NAME,
                vanillaMelee ? speedOf(values.attackInterval()) : 1.0D);
        // 攻击距离同理只给吃原版属性的来源：近战附属用自己的判定盒，拔刀剑有自己的斩击范围，都不看这个属性；
        // Forge 的实体交互距离属性会同步给客户端，准星选中实体的距离跟着变
        apply(player, PlatformAttributes.get().entityReach(), REACH_ID, REACH_NAME,
                vanillaMelee ? values.reach() : 1.0D);

        // 下面三个是「画面该放多快」，会同步给所有看得见这个玩家的客户端（见 SpecVisualAttributes）；
        // 拉弓那条同时也是拉弦计时的倍速，所以两端读的是同一个数
        apply(player, SpecVisualAttributes.DRAW_SPEED.get(), DRAW_SPEED_ID, DRAW_SPEED_NAME,
                BowSupport.isBowOrCrossbow(main) ? positive(values.drawSpeed()) : 1.0D);
        apply(player, SpecVisualAttributes.MELEE_SPEED.get(), MELEE_SPEED_ID, MELEE_SPEED_NAME,
                WeaponKeys.PROVIDER_LRTACTICAL_MELEE.equals(provider)
                        ? speedOf(values.attackInterval()) : 1.0D);
        apply(player, SpecVisualAttributes.RELOAD_SPEED.get(), RELOAD_SPEED_ID, RELOAD_SPEED_NAME,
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
        apply(player, SpecVisualAttributes.DRAW_SPEED.get(), DRAW_SPEED_ID, DRAW_SPEED_NAME,
                positive(values.drawSpeed()));
    }

    // 不在 refresh 里按主手算：法术可能是副手的卷轴放的，每个法术的配置也不同，只有开始施法那一刻才知道是哪个
    public static void refreshCastSpeed(ServerPlayer player, double timeFactor) {
        apply(player, SpecVisualAttributes.CAST_SPEED.get(), CAST_SPEED_ID, CAST_SPEED_NAME, speedOf(timeFactor));
    }

    private static double speedOf(double timeFactor) {
        return timeFactor > 0.0D && Double.isFinite(timeFactor) ? 1.0D / timeFactor : 1.0D;
    }

    private static double positive(double value) {
        return value > 0.0D && Double.isFinite(value) ? value : 1.0D;
    }

    private static void apply(ServerPlayer player, net.minecraft.world.entity.ai.attributes.Attribute attribute,
                              UUID id, String name, double multiplier) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        AttributeModifier existing = instance.getModifier(id);
        // 交互距离在有的加载器上只能挂加值，修饰符交给平台换算
        AttributeModifier modifier = attribute == PlatformAttributes.get().entityReach()
                ? PlatformAttributes.get().reachModifier(id, name, multiplier)
                : new AttributeModifier(id, name, multiplier - 1.0D, AttributeModifier.Operation.MULTIPLY_TOTAL);
        double wanted = modifier.getAmount();

        // 已经挂着同样的值就什么都不做：主手 NBT 每次变化都会调到这里，枪械开一枪就变一次，不能每次摘了重挂
        if (existing != null && Math.abs(existing.getAmount() - wanted) < 1.0E-9D) {
            return;
        }
        if (existing != null) {
            instance.removeModifier(id);
        }
        if (Math.abs(wanted) < 1.0E-9D) {
            return;
        }
        instance.addTransientModifier(modifier);
        AmMod.LOGGER.debug("玩家 {} 的特化修饰符 {} 更新为 x{}",
                player.getGameProfile().getName(), name, multiplier);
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
        AttributeInstance reach = player.getAttribute(PlatformAttributes.get().entityReach());
        if (reach != null && reach.getModifier(REACH_ID) != null) {
            reach.removeModifier(REACH_ID);
        }
        removeOne(player, SpecVisualAttributes.DRAW_SPEED.get(), DRAW_SPEED_ID);
        removeOne(player, SpecVisualAttributes.MELEE_SPEED.get(), MELEE_SPEED_ID);
        removeOne(player, SpecVisualAttributes.RELOAD_SPEED.get(), RELOAD_SPEED_ID);
        removeOne(player, SpecVisualAttributes.CAST_SPEED.get(), CAST_SPEED_ID);
    }

    private static void removeOne(ServerPlayer player,
                                  net.minecraft.world.entity.ai.attributes.Attribute attribute, UUID id) {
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
