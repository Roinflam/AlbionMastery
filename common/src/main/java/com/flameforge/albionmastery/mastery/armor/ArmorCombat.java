package com.flameforge.albionmastery.mastery.armor;

import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.config.SpecializationValues;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 防具特化在战斗里的效果。受击方这一侧的伤害在护甲减免之前改，和武器的「受到伤害」同一处。
 */
public final class ArmorCombat {

    private static final int SCAR_DECAY_TICKS = 120;
    private static final int EMBER_DELAY_TICKS = 160;
    private static final int REVENGE_WINDOW_TICKS = 60;
    private static final int QUAKE_COOLDOWN_TICKS = 400;
    private static final double QUAKE_FORCE = 1.5D;
    private static final double QUAKE_RADIUS = 5.0D;
    private static final int UNDYING_RESIST_TICKS = 60;
    private static final int REFRESH_INTERVAL = 20;

    private static final class State {
        int scars;
        long lastScarTick;
        long lastCombatTick = Long.MIN_VALUE / 2;
        long lastHurtTick = Long.MIN_VALUE / 2;
        long undyingReadyTick;
        long quakeReadyTick;
        long dodgedTick = -1L;
        boolean shieldUp;
    }

    private static final Map<UUID, State> STATES = new HashMap<>();

    private ArmorCombat() {
    }

    private static State state(ServerPlayer player) {
        return STATES.computeIfAbsent(player.getUUID(), id -> new State());
    }

    /** 受到伤害（护甲减免之前）：闪避、磐石、元素护体、受到伤害倍率、荆棘回响、战痕。 */
    public static float onHurtTaken(LivingEntity victim, DamageSource source, float amount) {
        if (amount <= 0.0F || !(victim instanceof ServerPlayer player) || player.isSpectator()
                || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return amount;
        }
        long now = player.level().getGameTime();
        State state = state(player);
        Entity attacker = source.getEntity();
        if (attacker != null && attacker != player) {
            state.lastCombatTick = now;
        }
        SpecializationValues values = ArmorSpecs.values(player);
        if (values == SpecializationValues.NEUTRAL) {
            return amount;
        }

        if (attacker != null && attacker != player && values.dodgeChance() > 0.0D
                && (values.dodgeArmorLimit() <= 0.0D || player.getArmorValue() < values.dodgeArmorLimit())
                && player.getRandom().nextDouble() < values.dodgeChance()) {
            state.dodgedTick = now;
            dodgeFeedback(player);
            return 0.0F;
        }

        float result = amount;
        if (values.guardReduction() > 0.0D && isGuarding(player)) {
            result *= (float) (1.0D - values.guardReduction());
        }
        if (values.elementalTaken() != 1.0D && isElemental(source)) {
            result *= (float) values.elementalTaken();
        }
        if (values.damageTaken() != 1.0D) {
            result *= (float) values.damageTaken();
        }

        if (attacker != null && attacker != player) {
            state.lastHurtTick = now;
            if (values.thornsReflect() > 0.0D && attacker instanceof LivingEntity living
                    && source.getDirectEntity() == attacker && !source.is(DamageTypes.THORNS) && living.isAlive()) {
                living.hurt(player.damageSources().thorns(player), (float) (result * values.thornsReflect()));
            }
            int max = (int) Math.round(values.scarMax());
            if (values.scarArmor() > 0.0D && max > 0) {
                state.scars = Math.min(max, state.scars + 1);
                state.lastScarTick = now;
                ArmorBonus.setScarArmor(player, state.scars * values.scarArmor());
            }
        }
        return result;
    }

    public static void onDamageFinal(LivingEntity victim, DamageSource source, float amount) {
        if (amount <= 0.0F || !(victim instanceof ServerPlayer player) || player.isSpectator()) {
            return;
        }
        SpecializationValues values = ArmorSpecs.values(player);
        if (values.quakeDamage() <= 0.0D) {
            return;
        }
        float half = player.getMaxHealth() * 0.5F;
        float after = player.getHealth() - amount;
        if (player.getHealth() < half || after >= half || after <= 0.0F) {
            return;
        }
        long now = player.level().getGameTime();
        State state = state(player);
        if (now < state.quakeReadyTick) {
            return;
        }
        state.quakeReadyTick = now + QUAKE_COOLDOWN_TICKS;
        Entity attacker = source.getEntity();
        // 按自己的最大生命算，整合包把血量拉高了伤害跟着高
        float quakeDamage = (float) (player.getMaxHealth() * values.quakeDamage());
        for (LivingEntity target : player.level().getEntitiesOfClass(LivingEntity.class,
                player.getBoundingBox().inflate(QUAKE_RADIUS),
                entity -> entity != player && entity.isAlive() && (entity instanceof Enemy || entity == attacker))) {
            double dx = player.getX() - target.getX();
            double dz = player.getZ() - target.getZ();
            target.knockback(QUAKE_FORCE, dx, dz);
            target.hurtMarked = true;
            target.hurt(player.damageSources().playerAttack(player), quakeDamage);
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1), player);
        }
        if (player.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.EXPLOSION, player.getX(), player.getY() + 0.5D, player.getZ(),
                    6, 1.2D, 0.2D, 1.2D, 0.0D);
            level.playSound(null, player.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS,
                    0.6F, 1.4F);
        }
    }

    /** 致命伤害：不屈。返回 false 表示这次不死。 */
    public static boolean allowDeath(LivingEntity victim, DamageSource source) {
        if (!(victim instanceof ServerPlayer player) || player.isSpectator()
                || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return true;
        }
        SpecializationValues values = ArmorSpecs.values(player);
        double cooldown = values.lastStandCooldown();
        if (cooldown <= 0.0D) {
            return true;
        }
        long now = player.level().getGameTime();
        State state = state(player);
        if (now < state.undyingReadyTick) {
            return true;
        }
        state.undyingReadyTick = now + Math.round(cooldown * 20.0D);
        player.setHealth(1.0F);
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, UNDYING_RESIST_TICKS, 2));
        if (player.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, player.getX(), player.getY() + 1.0D, player.getZ(),
                    30, 0.4D, 0.6D, 0.4D, 0.3D);
            level.playSound(null, player.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.5F, 1.3F);
        }
        player.displayClientMessage(Component.translatable("msg.albionmastery.armor.undying",
                (int) Math.round(cooldown)), true);
        return false;
    }

    /** 击退：闪避掉的那一下不吃击退，磐石减击退。 */
    public static float onKnockback(LivingEntity entity, float strength) {
        if (!(entity instanceof ServerPlayer player)) {
            return strength;
        }
        State state = STATES.get(player.getUUID());
        if (state != null && state.dodgedTick == player.level().getGameTime()) {
            return 0.0F;
        }
        SpecializationValues values = ArmorSpecs.values(player);
        if (values.guardKnockback() > 0.0D && isGuarding(player)) {
            return (float) (strength * Math.max(0.0D, 1.0D - values.guardKnockback()));
        }
        return strength;
    }

    public static float onHurtDealt(LivingEntity victim, DamageSource source, float amount) {
        if (amount <= 0.0F || !(source.getEntity() instanceof ServerPlayer player) || victim == player) {
            return amount;
        }
        long now = player.level().getGameTime();
        State state = state(player);
        state.lastCombatTick = now;
        SpecializationValues values = ArmorSpecs.values(player);
        if (values.revengeDamage() == 1.0D || now - state.lastHurtTick > REVENGE_WINDOW_TICKS) {
            return amount;
        }
        state.lastHurtTick = Long.MIN_VALUE / 2;
        if (player.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.ANGRY_VILLAGER, victim.getX(), victim.getY() + victim.getBbHeight(),
                    victim.getZ(), 3, 0.3D, 0.2D, 0.3D, 0.0D);
        }
        return (float) (amount * values.revengeDamage());
    }

    public static void onKill(LivingEntity victim, DamageSource source) {
        if (!(source.getEntity() instanceof ServerPlayer player) || victim == player || player.isSpectator()) {
            return;
        }
        SpecializationValues values = ArmorSpecs.values(player);
        if (values.killHeal() > 0.0D && player.getHealth() < player.getMaxHealth()) {
            player.heal((float) (player.getMaxHealth() * values.killHeal()));
        }
    }

    public static void onEquipmentChange(LivingEntity entity, EquipmentSlot slot) {
        if (slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR && entity instanceof ServerPlayer player) {
            ArmorBonus.markDirty(player, slot);
        }
    }

    public static void onServerTickEnd(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        boolean periodic = now % REFRESH_INTERVAL == 0;
        boolean cached = MasteryConfig.COMMON.armorBonusCache.get();
        int fullEvery = MasteryConfig.COMMON.armorBonusFullRefreshSeconds.get();
        long round = now / REFRESH_INTERVAL;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            int dirty = ArmorBonus.consumeDirty(player);
            if (dirty != 0 || periodic) {
                // 完整重算按玩家错开，不让全服挤在同一刻
                boolean full = !cached
                        || periodic && Math.floorMod(round + player.getUUID().hashCode(), fullEvery) == 0;
                ArmorBonus.refresh(player, full ? ArmorBonus.ALL_SLOTS : dirty);
            }
            State state = STATES.get(player.getUUID());
            if (state == null || !player.isAlive()) {
                continue;
            }
            long tick = player.level().getGameTime();
            if (state.scars > 0 && tick - state.lastScarTick >= SCAR_DECAY_TICKS) {
                state.scars = 0;
                ArmorBonus.setScarArmor(player, 0.0D);
            }
            if (tick % 10 == 0) {
                emberShield(player, state, tick);
            }
        }
    }

    private static void emberShield(ServerPlayer player, State state, long tick) {
        SpecializationValues values = ArmorSpecs.values(player);
        if (values.emberShield() <= 0.0D) {
            state.shieldUp = false;
            ArmorBonus.setEmberCap(player, 0.0D);
            return;
        }
        float target = (float) (player.getMaxHealth() * values.emberShield());
        ArmorBonus.setEmberCap(player, target);
        if (tick - state.lastCombatTick < EMBER_DELAY_TICKS) {
            state.shieldUp = false;
            return;
        }
        if (player.getAbsorptionAmount() + 0.01F >= target) {
            return;
        }
        player.setAbsorptionAmount(target);
        if (!state.shieldUp && player.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.SMALL_FLAME, player.getX(), player.getY() + 1.0D, player.getZ(),
                    16, 0.4D, 0.6D, 0.4D, 0.02D);
            level.playSound(null, player.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.4F, 1.6F);
        }
        state.shieldUp = true;
    }

    // 登录、重生后余烬护盾也要等满脱战时间，不能一进来就白拿一层
    public static void onLogin(ServerPlayer player) {
        state(player).lastCombatTick = player.level().getGameTime();
        ArmorBonus.markDirty(player);
    }

    public static void forget(Player player) {
        STATES.remove(player.getUUID());
        ArmorBonus.forget(player.getUUID());
        ArmorSpecs.forget(player.getUUID());
    }

    public static void clear() {
        STATES.clear();
        ArmorBonus.clear();
        ArmorSpecs.clear();
    }

    private static boolean isGuarding(Player player) {
        return player.isShiftKeyDown() || player.isBlocking();
    }

    private static boolean isElemental(DamageSource source) {
        return source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypeTags.IS_EXPLOSION)
                || source.is(DamageTypes.MAGIC) || source.is(DamageTypes.INDIRECT_MAGIC)
                || source.is(DamageTypes.DRAGON_BREATH) || source.is(DamageTypes.WITHER);
    }

    private static void dodgeFeedback(ServerPlayer player) {
        if (player.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.8D, player.getZ(),
                    8, 0.3D, 0.4D, 0.3D, 0.02D);
            level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_NODAMAGE, SoundSource.PLAYERS,
                    0.8F, 1.6F);
        }
    }
}
