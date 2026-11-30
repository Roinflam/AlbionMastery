package com.flameforge.albionmastery.compat.superbwarfare;

/**
 * 订阅 Superb Warfare 的事件要落在平台模块里：它的 {@code ShootEvent} 在 Forge 上继承 Forge 的事件基类、
 * 在 NeoForge 上继承 NeoForge 的。各平台在 {@code META-INF/services} 里登记一个实现，启用时由登记处取出来调。
 */
public interface SuperbWarfarePlatform {

    /** 订阅开火前后、实体进世界、受伤、死亡几个事件，转调 {@link SuperbWarfareShots}、{@link SuperbWarfareCombat}。 */
    void registerEvents();
}
