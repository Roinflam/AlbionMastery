package com.flameforge.albionmastery.client.screen;

import com.flameforge.albionmastery.AmMod;
import com.flameforge.albionmastery.config.MasteryConfig;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.ForgeConfigSpec;

import java.io.InputStream;
import java.util.Map;
import java.util.Optional;

// 每种颜色都能在客户端配置 [client.palette] 里改，所以这些字段不是常量，
// 别在别处用 static final 抄一份，改了配置不生效
public final class MasteryPalette {

    public static int BG = 0xF20B0906;

    // 不透明：罗盘的连线和节点铭牌是亮金色，压在半透明面板底下会透出一道，像线画到了面板上面
    public static int PANEL = 0xFF130F09;

    public static int PANEL_HOVER = 0xFF1E1810;

    public static int TRACK = 0xFF17120A;

    public static int EDGE = 0xFF6B5223;

    public static int TEXT = 0xFFEFE3C8;

    public static int TEXT_DIM = 0xFF9C8E70;

    public static int GOLD = 0xFFE8C25A;

    public static int GOLD_BRIGHT = 0xFFFFE9A8;

    public static int GOLD_DARK = 0xFF5A4520;

    public static int NODE_BACKPLATE = 0xFF070604;

    public static int NODE_FILL = 0xFF2E2617;

    public static int NODE_FILL_LOCKED = 0xFF191510;

    public static int PROGRESS = 0xFFB98F28;

    public static int LINE = 0xFFA07C33;

    public static int LINE_LOCKED = 0xFF453722;

    public static int WARN = 0xFFE08A3C;

    // 比亮金再白一档，只给整条链路都满级的节点用
    public static int GOLD_WHITE = 0xFFFFF7DE;

    public static int BG_IMAGE_TINT = 0x80000000;

    private static ResourceLocation backgroundImage;
    // 0 没查过，-1 资源里没有这张图，正数是图的宽
    private static int backgroundWidth;
    private static int backgroundHeight;

    private MasteryPalette() {
    }

    public static int withAlpha(int color, int alpha) {
        return (alpha << 24) | (color & 0x00FFFFFF);
    }

    public static void drawBackground(GuiGraphics guiGraphics, int width, int height) {
        if (!hasBackgroundImage()) {
            guiGraphics.fill(0, 0, width, height, BG);
            return;
        }
        float scale = Math.max((float) width / backgroundWidth, (float) height / backgroundHeight);
        float u = (backgroundWidth - width / scale) / 2.0F;
        float v = (backgroundHeight - height / scale) / 2.0F;
        guiGraphics.blit(backgroundImage, 0, 0, width, height, u, v,
                Math.round(width / scale), Math.round(height / scale), backgroundWidth, backgroundHeight);
        guiGraphics.fill(0, 0, width, height, BG_IMAGE_TINT);
    }

    public static boolean hasBackgroundImage() {
        if (backgroundImage != null && backgroundWidth == 0) {
            probeBackground();
        }
        return backgroundImage != null && backgroundWidth > 0;
    }

    public static void invalidateBackground() {
        backgroundWidth = 0;
        backgroundHeight = 0;
    }

    private static void probeBackground() {
        backgroundWidth = -1;
        Optional<net.minecraft.server.packs.resources.Resource> resource =
                Minecraft.getInstance().getResourceManager().getResource(backgroundImage);
        if (resource.isEmpty()) {
            return;
        }
        try (InputStream in = resource.get().open(); NativeImage image = NativeImage.read(in)) {
            backgroundWidth = image.getWidth();
            backgroundHeight = image.getHeight();
        } catch (Exception exception) {
            AmMod.LOGGER.warn("Failed to read mastery screen background {}", backgroundImage, exception);
        }
    }

    public static void reload() {
        Map<String, ForgeConfigSpec.ConfigValue<String>> colors = MasteryConfig.CLIENT.paletteColors;
        BG = color(colors, "background", BG);
        BG_IMAGE_TINT = color(colors, "backgroundImageTint", BG_IMAGE_TINT);
        PANEL = color(colors, "panel", PANEL);
        PANEL_HOVER = color(colors, "panelHover", PANEL_HOVER);
        TRACK = color(colors, "barTrack", TRACK);
        EDGE = color(colors, "edge", EDGE);
        TEXT = color(colors, "text", TEXT);
        TEXT_DIM = color(colors, "textDim", TEXT_DIM);
        GOLD = color(colors, "gold", GOLD);
        GOLD_BRIGHT = color(colors, "goldBright", GOLD_BRIGHT);
        GOLD_DARK = color(colors, "goldDark", GOLD_DARK);
        GOLD_WHITE = color(colors, "goldWhite", GOLD_WHITE);
        NODE_BACKPLATE = color(colors, "nodeBackplate", NODE_BACKPLATE);
        NODE_FILL = color(colors, "nodeFill", NODE_FILL);
        NODE_FILL_LOCKED = color(colors, "nodeFillLocked", NODE_FILL_LOCKED);
        PROGRESS = color(colors, "progress", PROGRESS);
        LINE = color(colors, "line", LINE);
        LINE_LOCKED = color(colors, "lineLocked", LINE_LOCKED);
        WARN = color(colors, "warn", WARN);

        String image = MasteryConfig.CLIENT.backgroundImage.get().trim();
        backgroundImage = image.isEmpty() ? null : ResourceLocation.tryParse(image);
        if (!image.isEmpty() && backgroundImage == null) {
            AmMod.LOGGER.warn("Invalid mastery screen background image id: {}", image);
        }
        invalidateBackground();
    }

    private static int color(Map<String, ForgeConfigSpec.ConfigValue<String>> colors, String key, int fallback) {
        ForgeConfigSpec.ConfigValue<String> value = colors.get(key);
        if (value == null) {
            return fallback;
        }
        String text = value.get();
        Integer parsed = text.isBlank() ? null : MasteryConfig.parseColor(text);
        if (parsed == null) {
            if (!text.isBlank()) {
                AmMod.LOGGER.warn("Invalid color for client.palette.{}: {}", key, text);
            }
            parsed = MasteryConfig.parseColor(value.getDefault());
        }
        return parsed == null ? fallback : parsed;
    }
}
