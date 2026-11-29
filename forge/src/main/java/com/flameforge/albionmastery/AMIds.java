package com.flameforge.albionmastery;

import net.minecraft.resources.ResourceLocation;

/**
 * 建 {@link ResourceLocation} 的入口。1.21.1 分支有同名同签名的一份（那边构造器不公开，用工厂方法），
 * 两边都从这里建 ID，挑提交时调用处不冲突。
 */
public final class AMIds {

    private AMIds() {
    }

    public static ResourceLocation of(String path) {
        return new ResourceLocation(AlbionMastery.MOD_ID, path);
    }

    public static ResourceLocation of(String namespace, String path) {
        return new ResourceLocation(namespace, path);
    }

    /** 没写命名空间时按 {@code minecraft}；字符串不合法抛 {@code ResourceLocationException}。 */
    public static ResourceLocation parse(String id) {
        return new ResourceLocation(id);
    }
}
