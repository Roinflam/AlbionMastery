package com.flameforge.albionmastery.mixin;

import net.minecraft.client.gui.Gui;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

// 专精界面整屏不透明，动作栏画在它底下，切换特化失败的提示玩家看不见，所以特化页面自己把这行字再画一遍。
// 原版字段，名字会被混淆，不能加 remap = false。
@Mixin(Gui.class)
public interface GuiOverlayAccessor {

    @Accessor("overlayMessageString")
    Component albionmastery$getOverlayMessage();

    @Accessor("overlayMessageTime")
    int albionmastery$getOverlayMessageTime();
}
