package com.flameforge.albionmastery.client.screen;

import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

// 语言文件没有复数规则，「1 picks」只能靠多一个键；en_us 总垫在当前语言底下，所以加了 .one 的键 zh_cn 里也要有一份（和原键同文），否则数量为 1 时中文会露出英文
// 只在客户端用：服务端发的提示依赖新键的话，旧版客户端会显示成键名
public final class Plural {

    private Plural() {
    }

    public static String key(String key, long n) {
        return n == 1 ? key + ".one" : key;
    }

    public static String get(String key, long n, Object... args) {
        return I18n.get(key(key, n), args);
    }

    public static MutableComponent component(String key, long n, Object... args) {
        return Component.translatable(key(key, n), args);
    }
}
