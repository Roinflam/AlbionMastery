package com.flameforge.albionmastery.mixin;

import com.flameforge.albionmastery.AmMod;
import me.xjqsh.lrtactical.compat.player_animator.IdleAnimationHandler;
import net.minecraft.client.player.AbstractClientPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

// 退出世界时 Forge 已卸载 SERVER 配置、客户端这一帧还留着 ClientLevel，lrtactical 的 IdleAnimationHandler#onClientTick 调 onClimbable() 会读已卸载的配置，抛 IllegalStateException
// 只包住这一次调用，异常文本明确是「配置尚未加载」才按 false 处理，其它 IllegalStateException 照常抛；目标是第三方类，Mixin 不参与重映射，注入点调的是 Minecraft 方法，@At(remap = true) 单独开启
@Mixin(value = IdleAnimationHandler.class, remap = false)
public abstract class LrTacticalIdleAnimationMixin {

    private static final String CONFIG_NOT_LOADED_MESSAGE =
            "Cannot get config value before config is loaded";

    // 只记录一次，避免退出阶段连续几个 RenderTick 刷日志
    private static boolean loggedConfigUnload;

    @Redirect(
            method = "onClientTick(Lnet/minecraftforge/event/TickEvent$RenderTickEvent;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/player/AbstractClientPlayer;onClimbable()Z",
                    remap = true
            ),
            require = 0,
            remap = false
    )
    private static boolean albionmastery$safeOnClimbable(AbstractClientPlayer player) {
        try {
            return player.onClimbable();
        } catch (IllegalStateException exception) {
            String message = exception.getMessage();
            if (message == null || !message.contains(CONFIG_NOT_LOADED_MESSAGE)) {
                throw exception;
            }

            if (!loggedConfigUnload) {
                loggedConfigUnload = true;
                AmMod.LOGGER.debug(
                        "退出世界时 lrtactical 仍执行待机动画 Tick，已跳过一次失效的梯子配置读取");
            }
            return false;
        }
    }
}
