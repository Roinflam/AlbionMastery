package com.flameforge.albionmastery.compat.superbwarfare;

// ShootEvent 在 Forge 上继承 Forge 的事件基类、在 NeoForge 上继承 NeoForge 的，所以订阅要落在平台模块里
// 各平台在 META-INF/services 里登记一个实现，启用时由登记处取出来调
public interface SuperbWarfarePlatform {

    void registerEvents();
}
