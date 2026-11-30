package com.flameforge.albionmastery.baseline;

import com.flameforge.albionmastery.AlbionMastery;
import net.neoforged.bus.api.EventListener;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 游戏总线和本模组总线上属于本模组的监听，按事件类分组，组内照总线实际的调用先后（含优先级分段）。
 * 专用服上只登记了服务端这一侧。
 */
final class BaselineListeners {

    private static final Pattern LAMBDA = Pattern.compile("\\$\\$Lambda\\$?[0-9]*(/0x[0-9a-f]+)?");
    private static final Pattern HASH = Pattern.compile("@[0-9a-f]{4,}");

    private BaselineListeners() {
    }

    record Own(Class<?> type, String priority, String owner, String what, EventListener listener) {
        String line() {
            return type.getName() + " | " + priority + " | " + owner + (what.isEmpty() ? "" : " | " + what);
        }
    }

    static List<String> export() throws ReflectiveOperationException {
        List<String> out = new ArrayList<>();
        IEventBus modBus = ModList.get().getModContainerById(AlbionMastery.MOD_ID)
                .map(c -> c.getEventBus()).orElseThrow();
        Object[][] buses = {{"game", NeoForge.EVENT_BUS}, {"mod", modBus}};
        for (Object[] b : buses) {
            List<Own> own = collect(b[1]);
            out.add("# bus " + b[0] + " (" + own.size() + " listeners)");
            own.forEach(o -> out.add(o.line()));
        }
        return out;
    }

    /** 游戏总线上本模组在这个事件类上的监听，照调用先后。 */
    static List<Own> forEvent(Class<?> type) throws ReflectiveOperationException {
        return collect(NeoForge.EVENT_BUS).stream().filter(o -> o.type() == type).toList();
    }

    @SuppressWarnings("unchecked")
    private static List<Own> collect(Object bus) throws ReflectiveOperationException {
        Class<?> busType = Class.forName("net.neoforged.bus.EventBus");
        Field of = busType.getDeclaredField("listeners");
        of.setAccessible(true);
        Map<Object, List<EventListener>> owners = (Map<Object, List<EventListener>>) of.get(bus);
        Field llf = busType.getDeclaredField("listenerLists");
        llf.setAccessible(true);
        Object helper = llf.get(bus);
        Field bm = helper.getClass().getDeclaredField("backingMap");
        bm.setAccessible(true);
        Map<Class<?>, Object> lists = (Map<Class<?>, Object>) bm.get(helper);

        Map<EventListener, Object> mine = new IdentityHashMap<>();
        owners.forEach((owner, ls) -> {
            String name = ownerName(owner);
            if (name.startsWith(BaselineHook.OWN) && !name.startsWith(BaselineHook.SELF)) {
                ls.forEach(l -> mine.put(l, owner));
            }
        });
        List<Own> out = new ArrayList<>();
        List<Class<?>> types = new ArrayList<>(lists.keySet());
        types.sort(Comparator.comparing(Class::getName));
        for (Class<?> type : types) {
            // 每个事件类自己的表按优先级分段，只有本类登记的；父类的监听在父类那张表里
            Field pf = lists.get(type).getClass().getDeclaredField("priorities");
            pf.setAccessible(true);
            List<List<EventListener>> byPriority = (List<List<EventListener>>) pf.get(lists.get(type));
            for (EventPriority priority : EventPriority.values()) {
                for (EventListener l : byPriority.get(priority.ordinal())) {
                    Object owner = mine.get(l);
                    if (owner == null) {
                        continue;
                    }
                    // addListener 登记的只剩一个包装 lambda，看不出方法名，只记登记它的类
                    String what = l.getClass().getSimpleName().equals("SubscribeEventListener") ? clean(String.valueOf(l)) : "";
                    out.add(new Own(type, priority.name(), clean(ownerName(owner)), what, l));
                }
            }
        }
        sortRuns(out);
        return out;
    }

    // 同一个类里同事件同优先级的几个方法，总线按 getMethods() 的顺序登记，每次启动不一定一样，连续的这一段按名字排
    private static void sortRuns(List<Own> list) {
        int i = 0;
        while (i < list.size()) {
            int j = i + 1;
            Own a = list.get(i);
            while (j < list.size() && list.get(j).type() == a.type() && list.get(j).priority().equals(a.priority())
                    && list.get(j).owner().equals(a.owner())) {
                j++;
            }
            if (j - i > 1) {
                list.subList(i, j).sort(Comparator.comparing(Own::what));
            }
            i = j;
        }
    }

    private static String ownerName(Object owner) {
        return owner instanceof Class<?> c ? c.getName() : owner.getClass().getName();
    }

    private static String clean(String s) {
        return HASH.matcher(LAMBDA.matcher(s).replaceAll("\\$\\$Lambda")).replaceAll("");
    }
}
