package com.flameforge.albionmastery.client;

// 过渡（旧动画淡出、新动画淡入）时混合时长由旧 Runner 的时钟推，但玩家看到的是新动作的起手，要向新 Runner 要倍速。
// 手里只有 ObjectAnimationRunner 的引用，靠这个接口转过去取；由 ObjectAnimationRunnerMixin 让 Runner 实现。
public interface IAnimationSpeed {

    double albionmastery$speed();
}
