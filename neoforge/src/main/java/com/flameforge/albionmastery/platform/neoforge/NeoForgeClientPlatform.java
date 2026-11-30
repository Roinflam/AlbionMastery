package com.flameforge.albionmastery.platform.neoforge;

import com.flameforge.albionmastery.platform.ClientPlatform;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.fml.ModLoadingContext;
import net.neoforged.fml.util.thread.EffectiveSide;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

import java.util.function.UnaryOperator;

public final class NeoForgeClientPlatform implements ClientPlatform {

    @Override
    public boolean isClientLogicThread() {
        return EffectiveSide.get().isClient();
    }

    /** 要在本模组构造期间调（{@link ModLoadingContext} 按当前在构造的模组认）。 */
    @Override
    public void registerConfigScreen(UnaryOperator<Screen> factory) {
        ModLoadingContext.get().registerExtensionPoint(IConfigScreenFactory.class,
                () -> (container, parent) -> factory.apply(parent));
    }
}
