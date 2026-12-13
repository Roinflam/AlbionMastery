package com.flameforge.albionmastery.client;

import com.flameforge.albionmastery.client.screen.MasteryScreen;
import com.flameforge.albionmastery.mastery.MasteryHelper;
import net.minecraft.Util;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.Mth;

import java.util.function.IntUnaryOperator;

// 提示文本每帧重建，颜色每帧不一样看起来就在动，动画按 Util.getMillis() 算。
// 成本是每帧多拆二十几个单字组件，只在鼠标停在武器上时发生。
public final class MasteryFlair {

    public static final int COLOR_LABEL = 0x9C8E70;

    public static final int COLOR_VALUE = 0xFFE9A8;

    public static final int COLOR_BONUS = 0xE8C25A;

    public static final int COLOR_MUTED = 0x7A6E56;

    private static final int COLOR_GOLD_WHITE = 0xFFF7DE;

    private static final int COLOR_ORANGE = 0xFF9A3C;

    private static final int COLOR_WHITE = 0xFFFFFF;

    private static final String SEPARATOR = " · ";

    private static final double RAINBOW_CYCLE_MS = 2400.0D;

    private static final double RAINBOW_CHAR_STEP = 0.055D;

    private MasteryFlair() {
    }

    public static MutableComponent titleLine(MasteryHelper.Bonus bonus, int maxLevel) {
        long now = Util.getMillis();
        boolean weaponMax = bonus.weaponLevel() >= maxLevel;
        boolean typeMax = bonus.typeLevel() >= maxLevel;
        boolean overallMax = bonus.overallLevel() >= maxLevel;

        String label = Component.translatable("tooltip.albionmastery.title").getString();
        String level = " Lv." + bonus.weaponLevel();
        String cap = "/" + maxLevel;
        String percent = MasteryScreen.formatPercent(bonus.total());

        if (weaponMax && typeMax && overallMax) {
            String master = " " + Component.translatable("tooltip.albionmastery.master").getString();
            String whole = label + level + SEPARATOR + percent + master;
            return perChar(whole, i -> rainbow(now / RAINBOW_CYCLE_MS + i * RAINBOW_CHAR_STEP));
        }

        MutableComponent line;
        if (overallMax) {
            line = perChar(label, i -> blend(COLOR_BONUS, COLOR_GOLD_WHITE,
                    0.5F + 0.5F * (float) Math.sin(now / 500.0D + i * 0.9D)));
        } else {
            line = literal(label, COLOR_LABEL);
        }

        if (weaponMax) {
            float pulse = 0.5F + 0.5F * (float) Math.sin(now / 380.0D);
            line.append(literal(level, blend(COLOR_VALUE, COLOR_WHITE, pulse)));
        } else {
            line.append(literal(level, COLOR_VALUE));
        }
        line.append(literal(cap, COLOR_MUTED));
        line.append(literal(SEPARATOR, COLOR_MUTED));

        if (typeMax) {
            line.append(perChar(percent, i -> blend(COLOR_BONUS, COLOR_ORANGE,
                    0.5F + 0.5F * (float) Math.sin(now / 320.0D - i * 0.7D))));
        } else {
            line.append(literal(percent, COLOR_BONUS));
        }
        return line;
    }

    public static MutableComponent perChar(String text, IntUnaryOperator colorAt) {
        MutableComponent result = Component.empty();
        for (int i = 0; i < text.length(); i++) {
            result.append(literal(String.valueOf(text.charAt(i)), colorAt.applyAsInt(i)));
        }
        return result;
    }

    public static int rainbow(double phase) {
        float hue = (float) (phase - Math.floor(phase));
        // 饱和度压一点，纯色彩虹在深色提示框上会刺眼
        return Mth.hsvToRgb(hue, 0.62F, 1.0F);
    }

    public static int blend(int from, int to, float t) {
        float k = Mth.clamp(t, 0.0F, 1.0F);
        int r = Math.round(((from >> 16) & 0xFF) + (((to >> 16) & 0xFF) - ((from >> 16) & 0xFF)) * k);
        int g = Math.round(((from >> 8) & 0xFF) + (((to >> 8) & 0xFF) - ((from >> 8) & 0xFF)) * k);
        int b = Math.round((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * k);
        return (r << 16) | (g << 8) | b;
    }

    public static MutableComponent literal(String value, int rgb) {
        return Component.literal(value).withStyle(Style.EMPTY.withColor(TextColor.fromRgb(rgb)));
    }
}
