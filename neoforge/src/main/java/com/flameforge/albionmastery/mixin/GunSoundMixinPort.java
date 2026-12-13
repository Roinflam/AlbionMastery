package com.flameforge.albionmastery.mixin;

import com.flameforge.albionmastery.client.MasteryClientBonus;
import com.flameforge.albionmastery.config.SpecializationValues;
import com.flameforge.albionmastery.mastery.spec.SpecializationEffects;
import com.tacz.guns.client.sound.SoundPlayManager;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

// TACZ 客户端所有枪械音效最后都走 SoundPlayManager.playClientSound(实体, 音效, 音量, 音调, 距离)：射击改第 3、5 个参数（音量、传播距离），换弹等改第 4 个（音调就是播放速度，换弹快 20% 就调到 1.25 倍）
// 纯客户端类，走客户端 Mixin 列表；只管非官方移植 1.1.6 / 1.1.8（1.1.6 开枪调 5 参的 playClientSound，1.1.8 改调 9 参的），官方 1.2 起改用 SoundData，见 GunSoundMixin
@Mixin(SoundPlayManager.class)
public abstract class GunSoundMixinPort {

    @Unique
    private static final String ALBIONMASTERY$PLAY_RL_SHORT = "Lcom/tacz/guns/client/sound/SoundPlayManager;playClientSound"
            + "(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/resources/ResourceLocation;FFI)"
            + "Lcom/tacz/guns/client/sound/GunSoundInstance;";

    // 1.1.8 起开枪、消音开枪改调这个 9 参的重载
    @Unique
    private static final String ALBIONMASTERY$PLAY_RL_FULL = "Lcom/tacz/guns/client/sound/SoundPlayManager;playClientSound"
            + "(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/resources/ResourceLocation;FFIZIZZ)"
            + "Lcom/tacz/guns/client/sound/GunSoundInstance;";

    @Unique
    private static final String ALBIONMASTERY$SHOOT = "playShootSound(Lnet/minecraft/world/entity/LivingEntity;"
            + "Lcom/tacz/guns/client/resource/GunDisplayInstance;Lcom/tacz/guns/resource/pojo/data/gun/GunData;)V";
    @Unique
    private static final String ALBIONMASTERY$SILENCE = "playSilenceSound(Lnet/minecraft/world/entity/LivingEntity;"
            + "Lcom/tacz/guns/client/resource/GunDisplayInstance;Lcom/tacz/guns/resource/pojo/data/gun/GunData;)V";

    @ModifyArg(
            method = {ALBIONMASTERY$SHOOT, ALBIONMASTERY$SILENCE},
            at = @At(value = "INVOKE", target = ALBIONMASTERY$PLAY_RL_SHORT),
            index = 2,
            require = 0
    )
    private static float albionmastery$shootVolume(float volume) {
        return albionmastery$scaleVolume(volume);
    }

    // 距离跟着音量按同一比例缩，远处的人才真的听不见
    @ModifyArg(
            method = {ALBIONMASTERY$SHOOT, ALBIONMASTERY$SILENCE},
            at = @At(value = "INVOKE", target = ALBIONMASTERY$PLAY_RL_SHORT),
            index = 4,
            require = 0
    )
    private static int albionmastery$shootDistance(int distance) {
        return albionmastery$scaleDistance(distance);
    }

    @ModifyArg(
            method = {ALBIONMASTERY$SHOOT, ALBIONMASTERY$SILENCE},
            at = @At(value = "INVOKE", target = ALBIONMASTERY$PLAY_RL_FULL),
            index = 2,
            require = 0
    )
    private static float albionmastery$shootVolume118(float volume) {
        return albionmastery$scaleVolume(volume);
    }

    @ModifyArg(
            method = {ALBIONMASTERY$SHOOT, ALBIONMASTERY$SILENCE},
            at = @At(value = "INVOKE", target = ALBIONMASTERY$PLAY_RL_FULL),
            index = 4,
            require = 0
    )
    private static int albionmastery$shootDistance118(int distance) {
        return albionmastery$scaleDistance(distance);
    }

    @Unique
    private static float albionmastery$scaleVolume(float volume) {
        return (float) (volume * albionmastery$values().gunVolume());
    }

    @Unique
    private static int albionmastery$scaleDistance(int distance) {
        double volume = albionmastery$values().gunVolume();
        return volume >= 1.0D ? distance : Math.max(1, (int) Math.round(distance * volume));
    }

    @ModifyArg(
            method = "playReloadSound(Lnet/minecraft/world/entity/LivingEntity;Lcom/tacz/guns/client/resource/GunDisplayInstance;Z)V",
            at = @At(value = "INVOKE", target = ALBIONMASTERY$PLAY_RL_SHORT),
            index = 3,
            require = 0
    )
    private static float albionmastery$reloadPitch(float pitch) {
        return albionmastery$scalePitch(pitch, albionmastery$values().reloadTime());
    }

    @ModifyArg(
            method = "playBoltSound(Lnet/minecraft/world/entity/LivingEntity;Lcom/tacz/guns/client/resource/GunDisplayInstance;)V",
            at = @At(value = "INVOKE", target = ALBIONMASTERY$PLAY_RL_SHORT),
            index = 3,
            require = 0
    )
    private static float albionmastery$boltPitch(float pitch) {
        return albionmastery$scalePitch(pitch, albionmastery$values().boltTime());
    }

    @ModifyArg(
            method = "playDrawSound(Lnet/minecraft/world/entity/LivingEntity;Lcom/tacz/guns/client/resource/GunDisplayInstance;)V",
            at = @At(value = "INVOKE", target = ALBIONMASTERY$PLAY_RL_SHORT),
            index = 3,
            require = 0
    )
    private static float albionmastery$drawPitch(float pitch) {
        return albionmastery$scalePitch(pitch, albionmastery$values().drawTime());
    }

    // 0.8 倍耗时 = 1.25 倍速播放；原版音调最高只认到 2.0，再快的音效跟不动
    private static float albionmastery$scalePitch(float pitch, double timeFactor) {
        if (timeFactor <= 0.0D || timeFactor == 1.0D) {
            return pitch;
        }
        return (float) (pitch / timeFactor);
    }

    // ModifyArg 只给被改的那一个参数，拿不到当前实体，所以按本地玩家主手的枪查；音效本来就是给本机听的
    private static SpecializationValues albionmastery$values() {
        net.minecraft.client.player.LocalPlayer player = net.minecraft.client.Minecraft.getInstance().player;
        if (player == null) {
            return SpecializationValues.NEUTRAL;
        }
        ItemStack main = player.getMainHandItem();
        LivingEntity entity = player;
        return SpecializationEffects.forStack(entity, main);
    }
}
