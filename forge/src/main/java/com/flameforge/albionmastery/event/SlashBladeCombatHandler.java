package com.flameforge.albionmastery.event;

import com.flameforge.albionmastery.compat.slashblade.SlashBladeCombat;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingExperienceDropEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import javax.annotation.Nullable;

/**
 * 拔刀剑在 Forge 上的事件入口，算数在 {@link SlashBladeCombat}。
 *
 * <p>这里只听 Forge 自己的事件。拔刀剑的事件各版本有增有减，事件总线注册时会反射整个类，
 * 缺一个参数类型整类失败，所以拔刀技、刀魂的监听各在单独的类里，由
 * {@code SlashBladeRegistration} 按版本和事件类在不在分别注册。
 */
public final class SlashBladeCombatHandler {

    /** 正在掉经验、即将给刀加刀魂的那个玩家；刀魂事件本身不带玩家。 */
    private record SoulKill(ServerPlayer player, int tick) {
    }

    // 维度分组并行时各组线程各掉各的经验；tick 末尾的清理只清得到主线程，读的时候再核一次 tick
    private static final ThreadLocal<SoulKill> SOUL_PLAYER = new ThreadLocal<>();

    private SlashBladeCombatHandler() {
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onBladeHurt(LivingHurtEvent event) {
        float amount = event.getAmount();
        float result = SlashBladeCombat.onBladeHurt(event.getEntity(), event.getSource(), amount);
        if (result != amount) {
            event.setAmount(result);
        }
    }

    @SubscribeEvent
    public static void onSummonedSwordSpawn(EntityJoinLevelEvent event) {
        SlashBladeCombat.onSummonedSwordSpawn(event.getEntity(), event.getLevel(), event.loadedFromDisk());
    }

    /**
     * 刀魂是在生物掉经验时加的（拔刀剑的 {@code KillCounter} 监听掉经验事件，再发 {@code AddProudSoulEvent}），
     * 所以抢在它前面记下是谁杀的，这一 tick 结束时清掉。
     *
     * <p>不能在同一个掉经验事件的 LOWEST 里清：拔刀剑的监听也是 LOWEST，而且注册得比这里晚，
     * 同一优先级按注册先后执行，人总会在刀魂事件之前就被清掉。
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onXpDropStart(LivingExperienceDropEvent event) {
        if (event.getAttackingPlayer() instanceof ServerPlayer player) {
            SOUL_PLAYER.set(new SoulKill(player, player.server == null ? 0 : player.server.getTickCount()));
        } else {
            SOUL_PLAYER.remove();
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            SOUL_PLAYER.remove();
        }
    }

    @Nullable
    static ServerPlayer soulPlayer() {
        SoulKill kill = SOUL_PLAYER.get();
        if (kill == null) {
            return null;
        }
        if (kill.player().server != null && kill.player().server.getTickCount() != kill.tick()) {
            SOUL_PLAYER.remove();
            return null;
        }
        return kill.player();
    }

    @SubscribeEvent
    public static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        SlashBladeCombat.onLoggedOut(event.getEntity());
    }
}
