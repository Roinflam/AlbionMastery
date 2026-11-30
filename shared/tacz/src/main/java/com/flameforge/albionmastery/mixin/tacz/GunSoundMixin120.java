package com.flameforge.albionmastery.mixin.tacz;

import com.flameforge.albionmastery.compat.tacz.TaczSoundMessages;
import com.flameforge.albionmastery.client.weapon.TaczSoundScaling;
import com.flameforge.albionmastery.config.SpecializationValues;
import com.flameforge.albionmastery.mastery.spec.SpecializationEffects;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.tacz.guns.client.sound.GunSoundInstance;
import com.tacz.guns.client.sound.SoundPlayManager;
import com.tacz.guns.network.message.ServerMessageSound;
import com.tacz.guns.sound.SoundManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * TACZ 1.2 起的枪声特化。和 1.1.x 的 {@code GunSoundMixin} 改的是同几个参数，只是这一版的音效方法都改调
 * {@code SoundData} 版的 {@code playClientSound}：开枪、消音开枪走 9 参，换弹、拉栓、掏枪走 5 参。
 *
 * <p>枪包写死音量 / 音调时，传进去的值会被 {@code SoundData.resolve*} 丢掉，所以改参数时把倍率记进
 * {@link TaczSoundScaling}，由 {@code GunSoundDataMixin} 在用了枪包值时补乘。
 * 别的玩家的第三人称枪声由服务端按开枪者的特化改过音量，这里只在枪包写死音量时把同一个倍率补回去。
 *
 * <p>编译用的 TACZ 里没有 {@code SoundData}，这里的描述符只写成字符串，不引用这个类。
 */
@Mixin(value = SoundPlayManager.class)
public abstract class GunSoundMixin120 {

    @Unique
    private static final String ALBIONMASTERY$PLAY_DATA_FULL = "Lcom/tacz/guns/client/sound/SoundPlayManager;playClientSound"
            + "(Lnet/minecraft/world/entity/Entity;Lcom/tacz/guns/client/resource/pojo/display/SoundData;FFIZIZZ)"
            + "Lcom/tacz/guns/client/sound/GunSoundInstance;";

    @Unique
    private static final String ALBIONMASTERY$PLAY_DATA_SHORT = "Lcom/tacz/guns/client/sound/SoundPlayManager;playClientSound"
            + "(Lnet/minecraft/world/entity/Entity;Lcom/tacz/guns/client/resource/pojo/display/SoundData;FFI)"
            + "Lcom/tacz/guns/client/sound/GunSoundInstance;";

    @Unique
    private static final String ALBIONMASTERY$PLAY_DATA_FULL_METHOD = "playClientSound"
            + "(Lnet/minecraft/world/entity/Entity;Lcom/tacz/guns/client/resource/pojo/display/SoundData;FFIZIZZ)"
            + "Lcom/tacz/guns/client/sound/GunSoundInstance;";

    @Unique
    private static final String ALBIONMASTERY$SHOOT = "playShootSound(Lnet/minecraft/world/entity/LivingEntity;"
            + "Lcom/tacz/guns/client/resource/GunDisplayInstance;Lcom/tacz/guns/resource/pojo/data/gun/GunData;)V";

    @Unique
    private static final String ALBIONMASTERY$SILENCE = "playSilenceSound(Lnet/minecraft/world/entity/LivingEntity;"
            + "Lcom/tacz/guns/client/resource/GunDisplayInstance;Lcom/tacz/guns/resource/pojo/data/gun/GunData;)V";

    // TACZ 服务端发第三人称枪声时写死的音量
    @Unique
    private static final float ALBIONMASTERY$SERVER_SHOOT_VOLUME = 0.8F;

    @ModifyArg(
            method = {ALBIONMASTERY$SHOOT, ALBIONMASTERY$SILENCE},
            at = @At(value = "INVOKE", target = ALBIONMASTERY$PLAY_DATA_FULL),
            index = 2,
            require = 0
    )
    private static float albionmastery$shootVolume(float volume) {
        float factor = (float) albionmastery$values().gunVolume();
        TaczSoundScaling.setPendingVolume(factor);
        return volume * factor;
    }

    // 距离不经过枪包的写死值，这一处就够
    @ModifyArg(
            method = {ALBIONMASTERY$SHOOT, ALBIONMASTERY$SILENCE},
            at = @At(value = "INVOKE", target = ALBIONMASTERY$PLAY_DATA_FULL),
            index = 4,
            require = 0
    )
    private static int albionmastery$shootDistance(int distance) {
        double volume = albionmastery$values().gunVolume();
        return volume >= 1.0D ? distance : Math.max(1, (int) Math.round(distance * volume));
    }

    @ModifyArg(
            method = "playReloadSound(Lnet/minecraft/world/entity/LivingEntity;"
                    + "Lcom/tacz/guns/client/resource/GunDisplayInstance;Z)V",
            at = @At(value = "INVOKE", target = ALBIONMASTERY$PLAY_DATA_SHORT),
            index = 3,
            require = 0
    )
    private static float albionmastery$reloadPitch(float pitch) {
        return albionmastery$scalePitch(pitch, albionmastery$values().reloadTime());
    }

    @ModifyArg(
            method = "playBoltSound(Lnet/minecraft/world/entity/LivingEntity;"
                    + "Lcom/tacz/guns/client/resource/GunDisplayInstance;)V",
            at = @At(value = "INVOKE", target = ALBIONMASTERY$PLAY_DATA_SHORT),
            index = 3,
            require = 0
    )
    private static float albionmastery$boltPitch(float pitch) {
        return albionmastery$scalePitch(pitch, albionmastery$values().boltTime());
    }

    @ModifyArg(
            method = "playDrawSound(Lnet/minecraft/world/entity/LivingEntity;"
                    + "Lcom/tacz/guns/client/resource/GunDisplayInstance;)V",
            at = @At(value = "INVOKE", target = ALBIONMASTERY$PLAY_DATA_SHORT),
            index = 3,
            require = 0
    )
    private static float albionmastery$drawPitch(float pitch) {
        return albionmastery$scalePitch(pitch, albionmastery$values().drawTime());
    }

    // 枪包没给这个动作配音效时方法开头就返回，两个 resolve 都走不到，记下的倍率得在这里清掉
    @Inject(method = ALBIONMASTERY$PLAY_DATA_FULL_METHOD, at = @At("RETURN"), require = 0)
    private static void albionmastery$clearPending(CallbackInfoReturnable<GunSoundInstance> cir) {
        TaczSoundScaling.clear();
    }

    // 服务端发来的音量是写死的 0.8 乘开枪者的音量倍率，除回来就是倍率。
    // 真正放音的在 lambda 里，包外层方法记倍率，放完（或者枪包没配这个音效、没放）都清掉
    @WrapMethod(method = "playMessageSound(Lcom/tacz/guns/network/message/ServerMessageSound;)V", require = 0)
    private static void albionmastery$messageVolume(ServerMessageSound message, Operation<Void> original) {
        String name = TaczSoundMessages.soundName(message);
        if (SoundManager.SHOOT_3P_SOUND.equals(name) || SoundManager.SILENCE_3P_SOUND.equals(name)) {
            float factor = TaczSoundMessages.volume(message) / ALBIONMASTERY$SERVER_SHOOT_VOLUME;
            TaczSoundScaling.setPendingVolume(Float.isFinite(factor) && factor >= 0.0F ? factor : 1.0F);
        }
        try {
            original.call(message);
        } finally {
            TaczSoundScaling.clear();
        }
    }

    @Unique
    private static float albionmastery$scalePitch(float pitch, double timeFactor) {
        float scaled = timeFactor <= 0.0D || timeFactor == 1.0D ? pitch : (float) (pitch / timeFactor);
        TaczSoundScaling.setPendingPitch(pitch != 0.0F ? scaled / pitch : 1.0F);
        return scaled;
    }

    // ModifyArg 只给被改的那一个参数，拿不到实体，按本地玩家主手的枪查：音效本来就是给本机听的
    @Unique
    private static SpecializationValues albionmastery$values() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return SpecializationValues.NEUTRAL;
        }
        return SpecializationEffects.forStack(player, player.getMainHandItem());
    }
}
