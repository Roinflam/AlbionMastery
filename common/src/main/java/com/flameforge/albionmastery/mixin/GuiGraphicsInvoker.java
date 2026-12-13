package com.flameforge.albionmastery.mixin;

import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

// 浮点坐标画字（RenderUtil.drawString）画完要和原版重载一样刷一次缓冲，那个方法是私有的。
// 原版方法，Fabric 上要重映射，不能加 remap = false。
@Mixin(GuiGraphics.class)
public interface GuiGraphicsInvoker {

    @Invoker("flushIfUnmanaged")
    void albionmastery$flushIfUnmanaged();
}
