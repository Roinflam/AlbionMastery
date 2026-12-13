package com.flameforge.albionmastery.client.screen;

import com.flameforge.albionmastery.config.MasteryConfig;
import com.mojang.blaze3d.platform.Monitor;
import com.mojang.blaze3d.platform.VideoMode;
import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

// 不跟原版界面尺寸走：原版自动档只看窗口高度，罗盘、特化页版面大字多，照那一档放大后在大屏上又大又挤；只取整数倍，点阵字在半档下笔画宽窄交替、看着忽粗忽细
// 专精界面 init 时把窗口的 guiScale 换成这一档，removed 时换回；setScreen 里旧界面 removed 和新界面 init 在同一次调用里、中间不出帧，所以界面间切换不会闪一下原版大小
public final class ScreenScale {

    // 自动档的目标：1 界面像素在屏幕上约多少毫米，要换落点只改这个数
    // 0.85 时 24 寸 1080p 3.07 → 3 倍、27 寸 1440p 3.64 → 4 倍、27 寸 4K 5.46 → 5 倍
    static final double TARGET_MM = 0.85;
    // 读不到显示器物理尺寸时当 27 寸 16:9（宽 597.7 毫米）算
    private static final double FALLBACK_WIDTH_MM = 597.7;
    private static final int MAX = 8;
    private static final int MIN_W = 480;
    private static final int MIN_H = 270;
    private static final int DESIGN_W = 640;
    private static final int DESIGN_H = 360;
    private static final Pattern VALUE = Pattern.compile("auto(?:([+-])([1-8]))?|[1-8]");

    private ScreenScale() {
    }

    public static int[] apply(Minecraft mc) {
        Window win = mc.getWindow();
        int s = pick(mc);
        if (win.getGuiScale() != s) {
            win.setGuiScale(s);
        }
        return new int[]{win.getGuiScaledWidth(), win.getGuiScaledHeight()};
    }

    // 和 Minecraft.resizeDisplay 同一个算法
    public static void restore(Minecraft mc) {
        Window win = mc.getWindow();
        int s = vanilla(mc);
        if (win.getGuiScale() != s) {
            win.setGuiScale(s);
        }
    }

    public static boolean bump(Minecraft mc, int dir) {
        Setting set = read();
        Window win = mc.getWindow();
        int now = pick(mc);
        if (set.fixed > 0) {
            int s = fit(win, set.fixed + dir);
            if (s == now) {
                return false;
            }
            write(String.valueOf(s));
        } else {
            int a = auto(mc);
            int s = fit(win, a + set.offset + dir);
            if (s == now) {
                return false;
            }
            int offset = s - a;
            write(offset == 0 ? "auto" : "auto" + (offset > 0 ? "+" : "") + offset);
        }
        return true;
    }

    public static boolean reset() {
        if (isAuto()) {
            return false;
        }
        write("auto");
        return true;
    }

    public static boolean isAuto() {
        Setting set = read();
        return set.fixed <= 0 && set.offset == 0;
    }

    public static int current(Minecraft mc) {
        return (int) Math.round(mc.getWindow().getGuiScale());
    }

    public static int autoScale(Minecraft mc) {
        return fit(mc.getWindow(), auto(mc));
    }

    public static boolean canBump(Minecraft mc, int dir) {
        Setting set = read();
        int base = set.fixed > 0 ? set.fixed : auto(mc) + set.offset;
        return fit(mc.getWindow(), base + dir) != pick(mc);
    }

    public static String label(int s) {
        return s + "×";
    }

    static int pick(Minecraft mc) {
        Setting set = read();
        return fit(mc.getWindow(), set.fixed > 0 ? set.fixed : auto(mc) + set.offset);
    }

    static int auto(Minecraft mc) {
        Window win = mc.getWindow();
        int[] scr = screenSize(win);
        double pitch = pitchMm(win);
        if (pitch <= 0) {
            pitch = FALLBACK_WIDTH_MM / Math.max(1, scr[0]);
        }
        // 按显示器分辨率而不是窗口算上限：最大化的窗口去掉标题栏、任务栏后高度不到 1080，按窗口算会掉一档；
        // 窗口真放不下由 fit 往下退
        int cap = Math.max(1, Math.min(scr[0] / DESIGN_W, scr[1] / DESIGN_H));
        int raw = (int) Math.max(1, Math.round(TARGET_MM / pitch));
        return Math.min(Math.min(raw, cap), vanilla(mc));
    }

    static int fit(Window win, int s) {
        s = Math.max(1, Math.min(MAX, s));
        while (s > 1 && (win.getWidth() / s < MIN_W || win.getHeight() / s < MIN_H)) {
            s--;
        }
        return s;
    }

    private static int[] screenSize(Window win) {
        try {
            Monitor mon = win.findBestMonitor();
            VideoMode vm = mon == null ? null : mon.getCurrentMode();
            if (vm != null && vm.getWidth() > 0 && vm.getHeight() > 0) {
                return new int[]{vm.getWidth(), vm.getHeight()};
            }
        } catch (Throwable ignored) {
            // 取不到显示器信息时按窗口算
        }
        return new int[]{win.getWidth(), win.getHeight()};
    }

    private static double pitchMm(Window win) {
        try {
            Monitor mon = win.findBestMonitor();
            if (mon == null) {
                return 0;
            }
            VideoMode vm = mon.getCurrentMode();
            int[] wmm = new int[1];
            int[] hmm = new int[1];
            GLFW.glfwGetMonitorPhysicalSize(mon.getMonitor(), wmm, hmm);
            if (vm == null || vm.getWidth() <= 0 || wmm[0] < 150 || wmm[0] > 2000) {
                return 0;
            }
            double p = (double) wmm[0] / vm.getWidth();
            return p >= 0.1 && p <= 0.7 ? p : 0;
        } catch (Throwable t) {
            return 0;
        }
    }

    private static int vanilla(Minecraft mc) {
        return mc.getWindow().calculateScale(mc.options.guiScale().get(), mc.isEnforceUnicode());
    }

    private record Setting(int fixed, int offset) {
    }

    private static Setting read() {
        String v;
        try {
            v = MasteryConfig.CLIENT.screenScale.get().trim();
        } catch (Exception e) {
            return new Setting(0, 0);
        }
        Matcher m = VALUE.matcher(v);
        if (!m.matches()) {
            return new Setting(0, 0);
        }
        if (!v.startsWith("auto")) {
            return new Setting(Integer.parseInt(v), 0);
        }
        if (m.group(1) == null) {
            return new Setting(0, 0);
        }
        int n = Integer.parseInt(m.group(2));
        return new Setting(0, "-".equals(m.group(1)) ? -n : n);
    }

    private static void write(String value) {
        MasteryConfig.CLIENT.screenScale.set(value);
        MasteryConfig.CLIENT.screenScale.save();
    }
}
