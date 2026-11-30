package com.flameforge.albionmastery.platform.fabric;

import com.flameforge.albionmastery.platform.Platform;
import net.fabricmc.api.EnvType;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;

import javax.annotation.Nullable;
import java.nio.file.Path;
import java.util.Optional;

public final class FabricPlatform implements Platform {

    @Nullable
    private static volatile MinecraftServer server;

    /** 主入口调一次。Fabric 没有「当前服务器」的全局取法，生命周期事件里存一份。 */
    public static void trackServer() {
        ServerLifecycleEvents.SERVER_STARTING.register(s -> server = s);
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> server = null);
    }

    @Override
    public String name() {
        return "fabric";
    }

    @Override
    public boolean isModLoaded(String modId) {
        return FabricLoader.getInstance().isModLoaded(modId);
    }

    @Override
    public Optional<String> modVersion(String modId) {
        return container(modId).map(c -> c.getMetadata().getVersion().getFriendlyString());
    }

    @Override
    public Optional<String> modDisplayName(String modId) {
        return container(modId).map(c -> c.getMetadata().getName());
    }

    private static Optional<ModContainer> container(String modId) {
        return FabricLoader.getInstance().getModContainer(modId);
    }

    @Override
    public boolean isClient() {
        return FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT;
    }

    @Override
    public boolean isDedicatedServer() {
        return FabricLoader.getInstance().getEnvironmentType() == EnvType.SERVER;
    }

    @Override
    public boolean isDevelopment() {
        return FabricLoader.getInstance().isDevelopmentEnvironment();
    }

    @Override
    public Path gameDir() {
        return FabricLoader.getInstance().getGameDir();
    }

    @Override
    public Path configDir() {
        return FabricLoader.getInstance().getConfigDir();
    }

    @Nullable
    @Override
    public MinecraftServer currentServer() {
        return server;
    }

    // 不是所有假玩家都继承 Fabric API 的 FakePlayer（自动化模组常自己继承 ServerPlayer），类不是 ServerPlayer 本身的也算
    @Override
    public boolean isFakePlayer(Player player) {
        return player instanceof FakePlayer
                || (player instanceof ServerPlayer && player.getClass() != ServerPlayer.class);
    }

    @Override
    public Entity partParent(Entity entity) {
        if (entity instanceof EnderDragonPart part) {
            return part.parentMob;
        }
        return entity;
    }

    @Override
    public Iterable<Item> items() {
        return BuiltInRegistries.ITEM;
    }
}
