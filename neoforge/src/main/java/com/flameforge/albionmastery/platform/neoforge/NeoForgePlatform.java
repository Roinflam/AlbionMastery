package com.flameforge.albionmastery.platform.neoforge;

import com.flameforge.albionmastery.platform.Platform;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import net.neoforged.neoforgespi.language.IModInfo;

import javax.annotation.Nullable;
import java.nio.file.Path;
import java.util.Optional;

public final class NeoForgePlatform implements Platform {

    @Override
    public String name() {
        return "neoforge";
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

    @Override
    public Iterable<Item> items() {
        return () -> BuiltInRegistries.ITEM.holders().map(net.minecraft.core.Holder::value).iterator();
    }

    @Override
    public EquipmentSlot equipmentSlot(ItemStack stack) {
        EquipmentSlot slot = stack.getEquipmentSlot();
        return slot != null ? slot : Platform.super.equipmentSlot(stack);
    }

    @Override
    public ItemAttributeModifiers ownAttributeModifiers(ItemStack stack) {
        ItemAttributeModifiers modifiers = stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        return modifiers.modifiers().isEmpty() ? stack.getItem().getDefaultAttributeModifiers(stack) : modifiers;
    }

    @Override
    public ItemAttributeModifiers attributeModifiers(ItemStack stack) {
        return stack.getAttributeModifiers();
    }
}
