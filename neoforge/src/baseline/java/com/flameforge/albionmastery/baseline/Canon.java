package com.flameforge.albionmastery.baseline;

import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.BuiltInRegistries;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * 把对象展开成和遍历顺序无关的文字：字段按声明顺序（父类在前、不写字段名，改名不影响），
 * 表和集合按展开后的文字排序，列表和数组保持原顺序。
 */
final class Canon {

    private Canon() {
    }

    static String dump(Object o) {
        StringBuilder sb = new StringBuilder();
        write(sb, o, new IdentityHashMap<>(), 0);
        return sb.toString();
    }

    private static void write(StringBuilder sb, Object o, IdentityHashMap<Object, Boolean> seen, int depth) {
        if (o == null) {
            sb.append("null");
            return;
        }
        if (depth > 40) {
            sb.append("<deep>");
            return;
        }
        if (o instanceof CharSequence || o instanceof Number || o instanceof Boolean || o instanceof Character
                || o instanceof UUID || o instanceof ResourceLocation) {
            sb.append(o);
            return;
        }
        if (o instanceof Enum<?> e) {
            sb.append(e.name());
            return;
        }
        if (o instanceof Tag tag) {
            sb.append(tag);
            return;
        }
        if (o instanceof Component c) {
            sb.append("text:").append(c.getString());
            return;
        }
        if (o instanceof ItemStack stack) {
            sb.append("item:").append(BuiltInRegistries.ITEM.getKey(stack.getItem())).append('x').append(stack.getCount());
            if (!stack.isComponentsPatchEmpty()) {
                sb.append(BaselineDamage.patchOf(stack));
            }
            return;
        }
        if (o instanceof Optional<?> opt) {
            sb.append("opt(");
            write(sb, opt.orElse(null), seen, depth + 1);
            sb.append(')');
            return;
        }
        if (seen.containsKey(o)) {
            sb.append("<cycle>");
            return;
        }
        seen.put(o, Boolean.TRUE);
        try {
            if (o instanceof Map<?, ?> map) {
                List<String> parts = new ArrayList<>();
                for (Map.Entry<?, ?> e : map.entrySet()) {
                    StringBuilder kv = new StringBuilder();
                    write(kv, e.getKey(), seen, depth + 1);
                    kv.append('=');
                    write(kv, e.getValue(), seen, depth + 1);
                    parts.add(kv.toString());
                }
                parts.sort(null);
                sb.append('{').append(String.join(", ", parts)).append('}');
                return;
            }
            if (o instanceof Set<?> set) {
                sb.append('<').append(String.join(", ", sorted(set, seen, depth))).append('>');
                return;
            }
            if (o instanceof Collection<?> list) {
                sb.append('[');
                boolean first = true;
                for (Object e : list) {
                    if (!first) {
                        sb.append(", ");
                    }
                    first = false;
                    write(sb, e, seen, depth + 1);
                }
                sb.append(']');
                return;
            }
            if (o.getClass().isArray()) {
                sb.append('[');
                int n = Array.getLength(o);
                for (int i = 0; i < n; i++) {
                    if (i > 0) {
                        sb.append(", ");
                    }
                    write(sb, Array.get(o, i), seen, depth + 1);
                }
                sb.append(']');
                return;
            }
            String name = o.getClass().getName();
            if (name.startsWith("java.") || name.startsWith("javax.") || name.startsWith("jdk.")) {
                sb.append(o);
                return;
            }
            sb.append(o.getClass().getSimpleName()).append('(');
            boolean first = true;
            for (Field f : fields(o.getClass())) {
                if (!first) {
                    sb.append(", ");
                }
                first = false;
                try {
                    f.setAccessible(true);
                    write(sb, f.get(o), seen, depth + 1);
                } catch (ReflectiveOperationException | RuntimeException e) {
                    sb.append("<").append(e.getClass().getSimpleName()).append('>');
                }
            }
            sb.append(')');
        } finally {
            seen.remove(o);
        }
    }

    private static List<String> sorted(Collection<?> c, IdentityHashMap<Object, Boolean> seen, int depth) {
        List<String> parts = new ArrayList<>();
        for (Object e : c) {
            StringBuilder s = new StringBuilder();
            write(s, e, seen, depth + 1);
            parts.add(s.toString());
        }
        parts.sort(null);
        return parts;
    }

    private static List<Field> fields(Class<?> type) {
        List<Field> out = new ArrayList<>();
        if (type.getSuperclass() != null && type.getSuperclass() != Object.class && type.getSuperclass() != Record.class) {
            out.addAll(fields(type.getSuperclass()));
        }
        for (Field f : type.getDeclaredFields()) {
            int m = f.getModifiers();
            if (!Modifier.isStatic(m) && !Modifier.isTransient(m) && !f.isSynthetic()) {
                out.add(f);
            }
        }
        return out;
    }
}
