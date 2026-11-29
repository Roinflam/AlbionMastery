package com.flameforge.albionmastery.client.weapon;

/**
 * TACZ 1.2 起枪包可以在 {@code SoundData} 里写死音量、音调，传给 {@code playClientSound} 的值就被丢掉了。
 * {@code GunSoundMixin120} 改参数时把倍率记在这里，{@code GunSoundDataMixin} 在 {@code SoundData.resolve*}
 * 用了枪包写的值时补乘一次。两个 Mixin 合进的是不同的类，倍率只能放在普通类里传。
 *
 * <p>只在客户端线程读写；取一次就复位，{@code playClientSound} 返回时再无条件复位，不会漏到下一个音效上。
 */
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
