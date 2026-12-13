package com.flameforge.albionmastery.mixin;

import com.flameforge.albionmastery.AmMod;
import me.xjqsh.lrtactical.compat.player_animator.IdleAnimationHandler;
import net.minecraft.client.player.AbstractClientPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

// 退出世界时加载器已经卸载 SERVER 配置、但客户端这一帧还留着 ClientLevel：lrtactical 的 IdleAnimationHandler#onClientTick 直接调 onClimbable()，进加载器的梯子判定读已卸载的配置，开发环境会抛 IllegalStateException
// 只包住 lrtactical 自己的这一次 onClimbable() 调用，异常文本是「配置尚未加载 / 已卸载」才按 false 处理，其它异常继续抛，免得吞掉真问题；类里只有一个 onClientTick、调用也只有一处，expect = 1
@Mixin(IdleAnimationHandler.class)
public abstract class LrTacticalIdleAnimationMixin {

    // NeoForge 的 ModConfigSpec 在配置不可读取时抛的固定提示
    private static final String CONFIG_NOT_LOADED_MESSAGE =
            "Cannot get config value before config is loaded";

    // 只记一次，退出阶段会连着几个客户端 tick 刷日志
    private static boolean loggedConfigUnload;

    @Redirect(
            method = {
                    "onClientTick(Lnet/neoforged/neoforge/client/event/ClientTickEvent$Post;)V",
                    // 0.4.4 改听渲染帧事件
                    "onClientTick(Lnet/neoforged/neoforge/client/event/RenderFrameEvent$Post;)V"
            },
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/player/AbstractClientPlayer;onClimbable()Z"
            ),
            require = 0,
            expect = 1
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
