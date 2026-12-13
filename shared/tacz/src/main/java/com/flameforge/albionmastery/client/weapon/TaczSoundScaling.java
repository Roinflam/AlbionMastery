package com.flameforge.albionmastery.client.weapon;

// TACZ 1.2 起枪包可在 SoundData 里写死音量、音调，传给 playClientSound 的值就被丢掉
// GunSoundMixin120 改参数时把倍率记在这里，GunSoundDataMixin 在 resolve* 用了枪包的值时补乘；两个 Mixin 合进不同的类，只能放普通类里传
// 只在客户端线程读写，取一次就复位，playClientSound 返回时再无条件复位
public final class TaczSoundScaling {

    private static float pendingVolume = 1.0F;
    private static float pendingPitch = 1.0F;

    private TaczSoundScaling() {
    }

    public static void setPendingVolume(float factor) {
        pendingVolume = factor;
    }

    public static void setPendingPitch(float factor) {
        pendingPitch = factor;
    }

    public static float takeVolume() {
        float factor = pendingVolume;
        pendingVolume = 1.0F;
        return factor;
    }

    public static float takePitch() {
        float factor = pendingPitch;
        pendingPitch = 1.0F;
        return factor;
    }

    public static void clear() {
        pendingVolume = 1.0F;
        pendingPitch = 1.0F;
    }
}
