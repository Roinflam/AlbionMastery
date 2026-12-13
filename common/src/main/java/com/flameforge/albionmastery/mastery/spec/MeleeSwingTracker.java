package com.flameforge.albionmastery.mastery.spec;

import com.flameforge.albionmastery.platform.Platform;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

// 补的是原版横扫和模组溅射 / 连锁伤害：打旁边目标时的伤害源和亲手打的一下一模一样，光看伤害源分不出来，每个被扫到的目标都会被当成一次完整挥砍。
// AttackEntityEvent 只对真正点中的目标触发：记下「游戏时间 + 目标」，同一 tick 里再来的 playerAttack 目标对不上就是余伤 / 溅射。
// 没有记录时一律放行：有些模组的武器不发 AttackEntityEvent、直接调 hurt，它们本来就正常，不能被这道守卫掐掉
public final class MeleeSwingTracker {

    // rootId 是本体：多部件 Boss（末影龙、灾变的利维坦和下界合金巨兽）点中的是部件，部件转手把伤害交给本体，伤害事件里出现的是本体，和部件 ID 对不上
    private record Swing(long gameTime, int targetId, int rootId) {
    }

    // 只在服务端主线程碰
    private static final Map<UUID, Swing> LAST = new HashMap<>();

    private MeleeSwingTracker() {
    }

    public static void mark(ServerPlayer player, @Nullable Entity target) {
        if (target == null) {
            return;
        }
        // 部件和本体两个 ID 都记：一般的多部件 Boss 是本体吃伤害，
        // 但也有模组的部件自己吃，只记一个的话另一种就被当成溅射掐掉了
        int targetId = target.getId();
        int rootId = Platform.get().partParent(target).getId();
        LAST.put(player.getUUID(), new Swing(player.level().getGameTime(), targetId, rootId));
    }

    public static boolean isDirectTarget(ServerPlayer player, Entity target) {
        Swing swing = LAST.get(player.getUUID());
        if (swing == null || swing.gameTime() != player.level().getGameTime()) {
            // 这一 tick 没有挥砍记录：要么是别的路子打出来的伤害，要么是不发事件的模组武器，放行
            return true;
        }
        int id = target.getId();
        return swing.targetId() == id || swing.rootId() == id;
    }

    public static void forget(ServerPlayer player) {
        LAST.remove(player.getUUID());
    }

    // 别让静态表攥着上一局的东西
    public static void clear() {
        LAST.clear();
    }
}
