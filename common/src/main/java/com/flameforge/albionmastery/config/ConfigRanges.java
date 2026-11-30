package com.flameforge.albionmastery.config;

import net.neoforged.neoforge.common.ModConfigSpec;

import javax.annotation.Nullable;
import java.lang.reflect.Method;

/**
 * 取配置项的上下限。1.21.1 的 {@code ModConfigSpec.Range} 是公开的，本可以直接写；
 * 1.20.1 那边 Forge Config API Port 里的 {@code Range} 是包内可见、只能反射取，两个分支用同一个类，免得同步时分叉。
 */
public final class ConfigRanges {

    private ConfigRanges() {
    }

    public record Bounds(Object min, Object max) {
    }

    @Nullable
    public static Bounds of(ModConfigSpec.ValueSpec spec) {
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
