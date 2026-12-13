package com.flameforge.albionmastery.config;

public enum SpecScreenLayout {
    A,
    B,
    // 窗口太窄时按 B 显示
    C;

    public SpecScreenLayout next() {
        SpecScreenLayout[] all = values();
        return all[(ordinal() + 1) % all.length];
    }
}
