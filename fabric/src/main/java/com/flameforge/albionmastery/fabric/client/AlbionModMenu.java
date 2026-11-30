package com.flameforge.albionmastery.fabric.client;

import com.flameforge.albionmastery.platform.fabric.client.FabricClientPlatform;
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import net.minecraft.client.gui.screens.Screen;

import java.util.function.UnaryOperator;

// Mod Menu 是可选依赖：没装时这个入口点不会被加载
public final class AlbionModMenu implements ModMenuApi {

    // Mod Menu 在它自己的客户端入口里就把工厂取走存下，那时本模组的客户端入口不一定跑过，所以打开时再取
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return parent -> {
            UnaryOperator<Screen> factory = FabricClientPlatform.configScreen();
            return factory == null ? null : factory.apply(parent);
        };
    }
}
