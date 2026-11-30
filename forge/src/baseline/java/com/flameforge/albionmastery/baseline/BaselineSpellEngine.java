package com.flameforge.albionmastery.baseline;

import com.flameforge.albionmastery.compat.spellengine.SpellEngineCasts;
import com.flameforge.albionmastery.compat.spellengine.SpellEngineDamage;
import com.flameforge.albionmastery.compat.spellengine.SpellEngineFrames;
import com.flameforge.albionmastery.compat.spellengine.SpellEngineSourceAdapter;
import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.mastery.MasteryAdmin;
import com.flameforge.albionmastery.mastery.MasteryData;
import com.flameforge.albionmastery.mastery.MasteryHelper;
import com.flameforge.albionmastery.mastery.spec.MeleeSwingTracker;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.WeaponResolver;
import com.flameforge.albionmastery.weapon.source.Attribution;
import com.flameforge.albionmastery.weapon.source.DamageVerdict;
import com.flameforge.albionmastery.weapon.source.KillXpGroup;
import com.flameforge.albionmastery.weapon.source.SourceAdapter;
import com.flameforge.albionmastery.weapon.source.SourceRegistry;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.eventbus.api.Event;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Spell Engine 的伤害归属表。开发环境里没装 Spell Engine，这里模拟 {@code SpellImpacts} 里那一次 hurt：
 * 推一层施法现场、按它乘倍率，再把受伤事件交给本模组的全部监听。伤害源照 {@code SpellDamageSource} 的样子
 * （直接实体、来源实体都是施法者）；物理学派的近战、远程技能用原版「玩家攻击」「箭」两种伤害类型，
 * 魔法学派的伤害类型开发环境里没有，用原版「魔法」代替。主手武器和法术都先设到 20 级。
 */
final class BaselineSpellEngine {

    private static final float AMOUNT = 10.0F;
    private static final int LEVEL = 20;

    private enum Frame {
        /** 没有施法现场：对照，和主表同一格应当相同。 */
        NONE,
        /** 这一下就是法术伤害本身。 */
        SELF,
        /** 法术伤害结算期间、别的模组以施法者名义打出的另一下（另一个伤害源）。 */
        OTHER_SOURCE,
        /** 同一个伤害源落在了别的目标上。 */
        OTHER_TARGET
    }

    private record Kind(String label, ResourceKey<DamageType> type, String school, Frame frame, boolean click) {
    }

    private BaselineSpellEngine() {
    }

    static List<String> table(MinecraftServer server) throws Exception {
        if (!SourceRegistry.isRegistered(WeaponKeys.PROVIDER_SPELL_ENGINE)) {
            SourceRegistry.register(new SpellEngineSourceAdapter());
        }
        double perDamage = MasteryConfig.COMMON.xpPerDamage.get();
        MasteryConfig.COMMON.xpPerDamage.set(1.0D);
        try {
            return rows(server);
        } finally {
            MasteryConfig.COMMON.xpPerDamage.set(perDamage);
        }
    }

    private static List<Kind> kinds() {
        List<Kind> kinds = new ArrayList<>();
        kinds.add(new Kind("se:physical_melee/direct=player", DamageTypes.PLAYER_ATTACK, "physical_melee", Frame.SELF, false));
        kinds.add(new Kind("se:physical_melee/direct=player/clicked", DamageTypes.PLAYER_ATTACK, "physical_melee", Frame.SELF, true));
        kinds.add(new Kind("se:physical_ranged/direct=player", DamageTypes.ARROW, "physical_ranged", Frame.SELF, false));
        kinds.add(new Kind("se:magic/direct=player", DamageTypes.MAGIC, "fire", Frame.SELF, false));
        kinds.add(new Kind("se:physical_melee/other_source", DamageTypes.PLAYER_ATTACK, "physical_melee", Frame.OTHER_SOURCE, false));
        kinds.add(new Kind("se:physical_melee/other_target", DamageTypes.PLAYER_ATTACK, "physical_melee", Frame.OTHER_TARGET, false));
        kinds.add(new Kind("player_attack/direct=player/no_frame", DamageTypes.PLAYER_ATTACK, "physical_melee", Frame.NONE, true));
        kinds.add(new Kind("player_attack/direct=player/no_frame/skill", DamageTypes.PLAYER_ATTACK, "physical_melee", Frame.NONE, false));
        return kinds;
    }

    private static List<ItemStack> hands() {
        return List.of(ItemStack.EMPTY, new ItemStack(Items.IRON_SWORD), new ItemStack(Items.BOW));
    }

    private static List<String> rows(MinecraftServer server) throws ReflectiveOperationException {
        ServerLevel level = server.overworld();
        FakePlayer player = FakePlayerFactory.get(level, new GameProfile(BaselineData.PLAYER, "am_baseline"));
        player.setPos(0.5, 200, 0.5);
        MasteryData data = Objects.requireNonNull(MasteryHelper.get(player), "no mastery data on fake player");
        List<BaselineListeners.Own> hurt = BaselineListeners.forEvent(LivingHurtEvent.class);
        List<BaselineListeners.Own> attack = BaselineListeners.forEvent(AttackEntityEvent.class);

        List<String> out = new ArrayList<>();
        out.add("# row: kind | hand | attribution provider=weapon | handledBy[...] | se: x<SpellImpacts 处乘的倍率>"
                + " | listeners: x<LivingHurtEvent 全部监听之后> xp[...] | total: x<两者相乘>");
        for (Kind kind : kinds()) {
            for (ItemStack hand : hands()) {
                out.add(row(level, player, data, hurt, attack, kind, hand));
            }
        }
        out.add("# kill xp groups from Spell Engine (main / off hand groups are the usual ones and not listed)");
        SourceAdapter adapter = Objects.requireNonNull(SourceRegistry.get(WeaponKeys.PROVIDER_SPELL_ENGINE));
        out.add("kill: no cast | " + killGroups(adapter, player));
        SpellEngineCasts.record(player, ResolvedWeapon.of(WeaponKeys.PROVIDER_SPELL_ENGINE,
                new ResourceLocation("rogues", "baseline_physical_melee"), "physical_melee"));
        out.add("kill: cast this tick | " + killGroups(adapter, player));
        data.clear();
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        return out;
    }

    private static String killGroups(SourceAdapter adapter, FakePlayer player) {
        List<KillXpGroup> groups = new ArrayList<>();
        adapter.killXpGroups(player, 0.5D, groups);
        List<String> parts = new ArrayList<>();
        for (KillXpGroup group : groups) {
            parts.add(group.weapons().stream().map(ResolvedWeapon::weaponKey).toList() + "x" + group.ratio());
        }
        return parts.toString();
    }

    private static String row(ServerLevel level, FakePlayer player, MasteryData data,
                              List<BaselineListeners.Own> hurt, List<BaselineListeners.Own> attack,
                              Kind kind, ItemStack hand) {
        String head = kind.label() + " | " + (hand.isEmpty() ? "empty" : String.valueOf(hand.getItem()));
        player.setItemInHand(InteractionHand.MAIN_HAND, hand.copy());
        Zombie victim = Objects.requireNonNull(EntityType.ZOMBIE.create(level));
        victim.setPos(1.5, 200, 0.5);
        Zombie bystander = Objects.requireNonNull(EntityType.ZOMBIE.create(level));
        bystander.setPos(2.5, 200, 0.5);
        DamageSource source = new DamageSource(
                level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(kind.type()), player);
        ResolvedWeapon spell = ResolvedWeapon.of(WeaponKeys.PROVIDER_SPELL_ENGINE,
                new ResourceLocation("rogues", "baseline_" + kind.school()), kind.school());

        // 前面几张表和前几行都在同一 tick 里点过别的目标，不清掉的话没点的那几行会被当成横扫余伤
        MeleeSwingTracker.forget(player);
        data.clear();
        List<ResolvedWeapon> levelled = new ArrayList<>(WeaponResolver.resolveAll(player.getMainHandItem()));
        levelled.add(spell);
        for (ResolvedWeapon w : levelled) {
            MasteryAdmin.setWeaponLevel(data, w.weaponKey(), w.typeKey(), LEVEL);
            MasteryAdmin.setTypeLevel(data, w.typeKey(), LEVEL);
            MasteryAdmin.setSourceLevel(data, w.overallKey(), LEVEL);
        }
        data.clearDirty();
        Map<String, Long> before = xpTable(data);

        SpellEngineFrames.Frame frame = switch (kind.frame()) {
            case NONE -> null;
            case SELF -> SpellEngineFrames.push(player, victim, source, spell);
            case OTHER_SOURCE -> SpellEngineFrames.push(player, victim, new DamageSource(source.typeHolder(), player), spell);
            case OTHER_TARGET -> SpellEngineFrames.push(player, bystander, source, spell);
        };
        try {
            if (kind.click()) {
                invokeAll(attack, new AttackEntityEvent(player, victim));
            }
            float se = kind.frame() == Frame.SELF ? SpellEngineDamage.scale(frame, AMOUNT) : AMOUNT;
            Attribution a = DamageVerdict.attribution(source, victim, player);
            List<String> handled = new ArrayList<>();
            for (SourceAdapter adapter : SourceRegistry.adapters()) {
                if (DamageVerdict.handledBy(adapter.providerId(), source, victim, player)) {
                    handled.add(adapter.providerId());
                }
            }
            LivingHurtEvent event = new LivingHurtEvent(victim, source, se);
            String error = "";
            try {
                invokeAll(hurt, event);
            } catch (Throwable t) {
                error = " !" + t.getClass().getSimpleName();
            }
            List<String> changed = new ArrayList<>();
            xpTable(data).forEach((k, v) -> {
                long d = v - before.getOrDefault(k, 0L);
                if (d != 0L) {
                    changed.add(k + "+" + d);
                }
            });
            return head
                    + " | " + (a == null ? "-" : a.providerId() + "=" + (a.weapon() == null ? "-" : a.weapon().weaponKey()))
                    + " | handledBy" + handled
                    + " | se: " + mul(se / AMOUNT)
                    + " | listeners: " + mul(event.getAmount() / se) + (changed.isEmpty() ? "" : " xp" + changed) + error
                    + " | total: " + mul(event.getAmount() / AMOUNT);
        } finally {
            if (frame != null) {
                SpellEngineFrames.pop(frame);
            }
            victim.discard();
            bystander.discard();
        }
    }

    private static String mul(double m) {
        return Math.abs(m - 1.0D) < 1.0E-6D ? "x1" : String.format("x%.4f", m);
    }

    private static Map<String, Long> xpTable(MasteryData data) {
        Map<String, Long> m = new TreeMap<>();
        data.getWeaponsView().forEach((k, r) -> m.put("w:" + k, data.getWeaponXp(k)));
        data.getTypesView().keySet().forEach(k -> m.put("t:" + k, data.getTypeXp(k)));
        data.getOverallsView().keySet().forEach(k -> m.put("o:" + k, data.getOverallXp(k)));
        return m;
    }

    private static void invokeAll(List<BaselineListeners.Own> listeners, Event event) {
        for (BaselineListeners.Own l : listeners) {
            l.listener().invoke(event);
        }
    }
}
