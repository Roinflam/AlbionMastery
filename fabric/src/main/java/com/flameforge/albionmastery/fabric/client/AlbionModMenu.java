package com.flameforge.albionmastery.fabric.client;

import com.flameforge.albionmastery.platform.fabric.client.FabricClientPlatform;
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import net.minecraft.client.gui.screens.Screen;

import java.util.function.UnaryOperator;

// Mod Menu 是可选依赖：没装时这个入口点不会被加载
public final class AlbionModMenu implements ModMenuApi {

    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        UnaryOperator<Screen> factory = FabricClientPlatform.configScreen();
        return factory == null ? parent -> null : factory::apply;
    }
}
