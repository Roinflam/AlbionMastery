package com.flameforge.albionmastery.mastery;

import com.flameforge.albionmastery.AmMod;
import net.minecraft.world.entity.LivingEntity;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Field;
import java.util.OptionalDouble;

// CustomNPCs 不是本模组的依赖，编译期没有它的 jar、运行期也可能没装，所以用反射；找不到就返回空，调用方回退到配置里的固定值。
// 取 min 和 max 的平均值而不是随机出来的那个数，同样的 NPC 每次给的专精经验一样多
public final class NpcExperienceReader {

    private record Handles(Class<?> type, Field inventoryField, MethodHandle expMin, MethodHandle expMax) {
    }

    // 句柄整组一次换掉，多线程结算的服务端上别的线程不会看到类对上了、句柄还没赋值的半成品
    private static volatile Handles cached;

    private static volatile Class<?> failedClass;

    private NpcExperienceReader() {
    }

    // 用 double 保留 0.5 这类半点经验，整数平均会直接截成 0
    public static OptionalDouble read(LivingEntity entity) {
        Class<?> type = entity.getClass();
        if (type == failedClass) {
            return OptionalDouble.empty();
        }
        try {
            Handles handles = cached;
            if (handles == null || handles.type() != type) {
                handles = resolve(type);
                cached = handles;
            }
            Object inventory = handles.inventoryField().get(entity);
            if (inventory == null) {
                return OptionalDouble.empty();
            }
            int min = (int) handles.expMin().invoke(inventory);
            int max = (int) handles.expMax().invoke(inventory);
            // 先转成 double 再加：两个很大的 int 直接相加会溢出成负数，被当成「配置为 0」
            return OptionalDouble.of(Math.max(0.0D, ((double) min + (double) max) / 2.0D));
        } catch (Throwable throwable) {
            failedClass = type;
            cached = null;
            AmMod.LOGGER.warn("读取自定义 NPC 掉落经验失败，这类 NPC 改用配置里的固定值: {}",
                    type.getName(), throwable);
            return OptionalDouble.empty();
        }
    }

    private static Handles resolve(Class<?> type) throws ReflectiveOperationException {
        Field field = null;
        for (Class<?> current = type; current != null && field == null; current = current.getSuperclass()) {
            try {
                field = current.getDeclaredField("inventory");
            } catch (NoSuchFieldException ignored) {
            }
        }
        if (field == null) {
            throw new NoSuchFieldException("inventory");
        }
        field.setAccessible(true);
        MethodHandles.Lookup lookup = MethodHandles.publicLookup();
        Class<?> inventoryType = field.getType();
        return new Handles(type, field,
                lookup.unreflect(inventoryType.getMethod("getExpMin")),
                lookup.unreflect(inventoryType.getMethod("getExpMax")));
    }
}


