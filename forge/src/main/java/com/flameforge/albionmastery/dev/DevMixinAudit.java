package com.flameforge.albionmastery.dev;

import com.flameforge.albionmastery.AmMod;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.loading.FMLEnvironment;
import org.spongepowered.asm.mixin.MixinEnvironment;

// countInjections 只在目标类被加载时才查命中数，没走到的类（按需加载的界面、专用服不加载的类）不查；audit() 把没加载的目标逐个加载一遍
// 触发：/amdev audit（权限 2），或 -Dalbionmastery.dev.audit=true 时在起服完成、第一次打开主界面时各跑一次，结果看日志里的 [mixin-audit]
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
        AmMod.LOGGER.info("[mixin-audit] begin ({})", trigger);
        long start = System.nanoTime();
        MixinEnvironment.getCurrentEnvironment().audit();
        long ms = (System.nanoTime() - start) / 1_000_000L;
        AmMod.LOGGER.info("[mixin-audit] end ({}, {} ms)", trigger, ms);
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
