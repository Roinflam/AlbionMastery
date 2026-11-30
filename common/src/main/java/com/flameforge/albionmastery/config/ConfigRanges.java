package com.flameforge.albionmastery.config;

import net.minecraftforge.common.ForgeConfigSpec;

import javax.annotation.Nullable;
import java.lang.reflect.Method;

/**
 * 取配置项的上下限。{@code ForgeConfigSpec.Range} 在 Forge Config API Port 里是包内可见的，
 * 代码里不能写这个类型，写了 Fabric 上一打开配置界面就是 IllegalAccessError，所以经反射取。
 */
public final class ConfigRanges {

    private ConfigRanges() {
    }

    public record Bounds(Object min, Object max) {
    }

    @Nullable
    public static Bounds of(ForgeConfigSpec.ValueSpec spec) {
        Object range = spec.getRange();
        if (range == null) {
            return null;
        }
        try {
            return new Bounds(call(range, "getMin"), call(range, "getMax"));
        } catch (ReflectiveOperationException | RuntimeException exception) {
            return null;
        }
    }

    private static Object call(Object target, String name) throws ReflectiveOperationException {
        Method method = target.getClass().getDeclaredMethod(name);
        method.setAccessible(true);
        return method.invoke(target);
    }
}
