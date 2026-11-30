package com.flameforge.albionmastery.event;

import com.flameforge.albionmastery.AmMod;
import com.flameforge.albionmastery.compat.slashblade.SlashBladeCombat;
import mods.flammpfeil.slashblade.event.SlashBladeEvent;
import mods.flammpfeil.slashblade.slasharts.SlashArts;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import javax.annotation.Nullable;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * 拔刀剑 1.4.44～1.8.x 的拔刀技事件。这几版在放拔刀技的位置发的是 {@code ChargeActionEvent}，
 * 1.9 起同一处换成 {@code PerformSlashArtEvent}，{@code ChargeActionEvent} 挪去别处、意思也变了，
 * 所以只在旧版档注册。
 *
 * <p>编译用的 1.9.65 里这个事件已经没有 {@code getType} / {@code getComboState}，只能运行时查。
 */
public final class SlashBladeChargeActionHandler {

    @Nullable
    private static final MethodHandle GET_TYPE = find("getType", SlashArts.ArtsType.class);
    @Nullable
    private static final MethodHandle GET_COMBO_STATE = find("getComboState", ResourceLocation.class);

    private SlashBladeChargeActionHandler() {
    }

    public static boolean isUsable() {
        return GET_TYPE != null && GET_COMBO_STATE != null;
    }

    @SubscribeEvent
    public static void onChargeAction(SlashBladeEvent.ChargeActionEvent event) {
        SlashArts.ArtsType type;
        ResourceLocation combo;
        try {
            type = (SlashArts.ArtsType) GET_TYPE.invokeExact(event);
            combo = (ResourceLocation) GET_COMBO_STATE.invokeExact(event);
        } catch (Throwable throwable) {
            return;
        }
        SlashBladeCombat.recordSlashArt(event.isCanceled(), event.getEntityLiving(), type, combo);
    }

    @Nullable
    private static MethodHandle find(String name, Class<?> returnType) {
        try {
            return MethodHandles.publicLookup()
                    .findVirtual(SlashBladeEvent.ChargeActionEvent.class, name, MethodType.methodType(returnType))
                    .asType(MethodType.methodType(returnType, SlashBladeEvent.ChargeActionEvent.class));
        } catch (ReflectiveOperationException | LinkageError exception) {
            AmMod.LOGGER.debug("SlashBlade ChargeActionEvent has no {}()", name, exception);
            return null;
        }
    }
}
