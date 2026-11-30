package com.flameforge.albionmastery.mixin.fabric;

import com.flameforge.albionmastery.entry.AmEntry;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 新实体进世界。addFreshEntity、addWithUUID、addDuringTeleport 都经过这个私有方法，区块读回来的不经过，
 * 所以这里一律当「不是盘读的」，和 Forge 只处理非盘读的那一档对得上。
 *
 * <p>不用 Fabric API 的 ENTITY_LOAD：它在开始追踪之后才发，出生包已经带着原速发给客户端；
 * 而且它分不出盘读，没记武器的箭每读一次就会被再缩放一次速度。
 */
@Mixin(ServerLevel.class)
public abstract class ServerLevelMixin {

    @Inject(method = "addEntity(Lnet/minecraft/world/entity/Entity;)Z", at = @At("HEAD"))
    private void albionmastery$entityJoin(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        // 已移除的原版下一行就拒收，Forge 的事件也到不了
        if (!entity.isRemoved()) {
            AmEntry.onEntityJoin(entity, (ServerLevel) (Object) this, false);
        }
    }
}
