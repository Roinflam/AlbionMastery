package com.flameforge.albionmastery.platform.forge;

import com.flameforge.albionmastery.platform.Platform;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.entity.PartEntity;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.fml.loading.LoadingModList;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.server.ServerLifecycleHooks;
import net.minecraftforge.forgespi.language.IModInfo;

import javax.annotation.Nullable;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;

public final class ForgePlatform implements Platform {

    @Override
    public String name() {
        return "forge";
    }

    @Override
    public boolean isModLoaded(String modId) {
        if (ModList.get() != null) {
            return ModList.get().isLoaded(modId);
        }
        LoadingModList loading = LoadingModList.get();
        return loading != null && loading.getModFileById(modId) != null;
    }

    @Override
    public Optional<String> modVersion(String modId) {
        return info(modId).map(i -> i.getVersion().toString());
    }

    @Override
    public Optional<String> modDisplayName(String modId) {
        return info(modId).map(IModInfo::getDisplayName);
    }

    private static Optional<? extends IModInfo> info(String modId) {
        ModList list = ModList.get();
        return list == null ? Optional.empty() : list.getModContainerById(modId).map(c -> c.getModInfo());
    }

    @Override
    public boolean isClient() {
        return FMLEnvironment.dist.isClient();
    }

    @Override
    public boolean isDedicatedServer() {
        return FMLEnvironment.dist.isDedicatedServer();
    }

    @Override
    public boolean isDevelopment() {
        return !FMLEnvironment.production;
    }

    @Override
    public Path gameDir() {
        return FMLPaths.GAMEDIR.get();
    }

    @Override
    public Path configDir() {
        return FMLPaths.CONFIGDIR.get();
    }

    @Nullable
    @Override
    public MinecraftServer currentServer() {
        return ServerLifecycleHooks.getCurrentServer();
    }

    @Override
    public boolean isFakePlayer(Player player) {
        return player instanceof FakePlayer;
    }

    @Override
    public Entity partParent(Entity entity) {
        if (entity instanceof PartEntity<?> part && part.getParent() != null) {
            return part.getParent();
        }
        return entity;
    }

    // getEntries() 是登记先后，原版注册表自己的迭代是编号顺序，两者对不上
    @Override
    public Iterable<Item> items() {
        return () -> ForgeRegistries.ITEMS.getEntries().stream().map(Map.Entry::getValue).iterator();
    }
}
