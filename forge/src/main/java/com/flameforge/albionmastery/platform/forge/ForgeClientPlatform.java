package com.flameforge.albionmastery.platform.forge;

import com.flameforge.albionmastery.platform.ClientPlatform;
import net.minecraft.client.gui.screens.Screen;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.util.thread.EffectiveSide;

import java.util.function.UnaryOperator;

public final class ForgeClientPlatform implements ClientPlatform {

    @Override
    public boolean isClientLogicThread() {
        return EffectiveSide.get().isClient();
    }

    /** 要在本模组构造期间调（{@link ModLoadingContext} 按当前在构造的模组认）。 */
    @Override
    public void registerConfigScreen(UnaryOperator<Screen> factory) {
        ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory((minecraft, parent) -> factory.apply(parent)));
    }
}
