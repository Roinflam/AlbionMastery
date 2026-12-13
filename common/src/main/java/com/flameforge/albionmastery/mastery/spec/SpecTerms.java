package com.flameforge.albionmastery.mastery.spec;

import com.flameforge.albionmastery.weapon.WeaponKeys;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import javax.annotation.Nullable;

// 界面和服务端提示一律走这里按来源取词，语言键是 gui.albionmastery.term.<来源>.<词>。
// 每个来源都在语言文件里写全，不做回退，服务端发出去的提示也能直接用；来源不认识时用 default 那一套
public final class SpecTerms {

    private SpecTerms() {
    }

    public static String key(@Nullable String sourceId, String term) {
        String source = sourceId == null || sourceId.isEmpty() ? "default" : sourceId;
        return "gui.albionmastery.term." + source + "." + term;
    }

    public static MutableComponent of(@Nullable String sourceId, String term) {
        return Component.translatable(key(sourceId, term));
    }

    public static MutableComponent slot(@Nullable String sourceId, int slot) {
        return of(sourceId, "slot" + slot);
    }

    // 防具不是武器，这些键另有一份 <键>.armor；服务端拼提示也要用，所以不查 I18n
    public static String bySource(String key, @Nullable String sourceId) {
        return WeaponKeys.PROVIDER_ARMOR.equals(sourceId) ? key + "." + sourceId : key;
    }
}
