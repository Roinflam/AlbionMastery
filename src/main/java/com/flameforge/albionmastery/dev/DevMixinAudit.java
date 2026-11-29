package com.flameforge.albionmastery.dev;

import com.flameforge.albionmastery.AlbionMastery;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.loading.FMLEnvironment;
import org.spongepowered.asm.mixin.MixinEnvironment;

/**
 * 开发环境专用：强制加载全部 Mixin 目标类，核对注入器有没有打上。
 *
 * <p>{@code -Dmixin.debug.countInjections=true} 只在目标类被加载时检查命中数，测试里没走到的类
 * （按需加载的界面、HUD、提示框，专用服上不加载的类）根本不查。{@link MixinEnvironment#audit()}
 * 把还没加载的目标逐个加载一遍：每个类在日志里留一行 {@code Force-loading class ...}，
 * 加载失败记 {@code Could not force-load ...}，命中数不够的照常报 {@code Injection validation failed}。
 *
 * <p>触发：指令 {@code /amdev audit}（权限 2）；或启动参数 {@code -Dalbionmastery.dev.audit=true}，
 * 专用服起服完成时、客户端第一次打开主界面时各自动跑一次。结果只看日志，前后各一行 {@code [mixin-audit]}。
 */
public final class DevMixinAudit {

    public static final String AUTO_PROPERTY = "albionmastery.dev.audit";

    private static boolean ranOnce;

    private DevMixinAudit() {
    }

    public static void register() {
        MinecraftForge.EVENT_BUS.addListener(DevMixinAudit::onRegisterCommands);
        if (Boolean.getBoolean(AUTO_PROPERTY)) {
            MinecraftForge.EVENT_BUS.addListener(DevMixinAudit::onServerStarted);
            if (FMLEnvironment.dist == Dist.CLIENT) {
                DevMixinAuditClient.register();
            }
        }
    }

    public static synchronized long run(String trigger) {
        ranOnce = true;
        AlbionMastery.LOGGER.info("[mixin-audit] begin ({})", trigger);
        long start = System.nanoTime();
        MixinEnvironment.getCurrentEnvironment().audit();
        long ms = (System.nanoTime() - start) / 1_000_000L;
        AlbionMastery.LOGGER.info("[mixin-audit] end ({}, {} ms)", trigger, ms);
        return ms;
    }

    static synchronized void runOnce(String trigger) {
        if (!ranOnce) {
            run(trigger);
        }
    }

    private static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("amdev")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("audit").executes(context -> {
                    long ms = run("command");
                    context.getSource().sendSuccess(
                            () -> Component.literal("[mixin-audit] done in " + ms + " ms, see the log"), false);
                    return 1;
                })));
    }

    private static void onServerStarted(ServerStartedEvent event) {
        runOnce(event.getServer().isDedicatedServer() ? "dedicated server started" : "integrated server started");
    }
}
