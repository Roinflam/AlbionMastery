package com.flameforge.albionmastery.platform;

import java.util.List;
import java.util.ServiceLoader;

/**
 * 平台接口的实现由各加载器模块经 {@code META-INF/services} 登记，每个接口恰好一个。
 */
public final class Services {

    private Services() {
    }

    public static <T> T load(Class<T> type) {
        // 用接口自己的类加载器：NeoForge 的模组层里，线程上下文类加载器看不到本模组的服务登记
        List<T> found = ServiceLoader.load(type, type.getClassLoader()).stream()
                .map(ServiceLoader.Provider::get)
                .toList();
        if (found.size() != 1) {
            throw new IllegalStateException("expected one " + type.getName() + " implementation, found " + found.size());
        }
        return found.get(0);
    }
}
