package com.flameforge.albionmastery.client.rank;

import com.flameforge.albionmastery.AmMod;
import com.flameforge.albionmastery.client.screen.RenderUtil;
import com.flameforge.albionmastery.mastery.rank.MasteryRank;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

import java.util.Arrays;

// 画之前先冲刷 GuiGraphics 攒着的内容，画完恢复混合函数、背面剔除和着色器颜色，调用方可以接着用 GuiGraphics。
// 缺贴图时退回程序画的矢量纹章（EmblemPainter）。
public final class RankEmblem {

    // 5.2、8、2.6 秒都能整除它，回绕时看不出跳变
    private static final long CLOCK_PERIOD_MS = 104_000L;

    private static final float GLOSS_PERIOD = 5.2F;
    private static final float GLOSS_DURATION = 0.9F;

    private static final float NUMERAL_MIN_SIZE = 28.0F;

    private static final int LAST_SHAPE_RANK = MasteryRank.NAMED_RANKS + 7;

    private static final int LAST_TEXTURED_RANK = LAST_SHAPE_RANK + 2;

    private static final int TEXTURE_PIXELS = 48;

    private static final ResourceLocation[] TEXTURES = new ResourceLocation[LAST_TEXTURED_RANK + 1];

    private static final byte[] TEXTURE_STATE = new byte[LAST_TEXTURED_RANK + 1];

    private static final byte TEXTURE_UNKNOWN = 0;
    private static final byte TEXTURE_ABSENT = 1;
    private static final byte TEXTURE_PRESENT = 2;

    private static final EmblemPainter PAINTER = new EmblemPainter();
    private static final BufferSink SINK = new BufferSink();

    private static int numeralIndex = -1;
    private static String numeralText = "";

    static {
        for (int rank = 0; rank <= LAST_TEXTURED_RANK; rank++) {
            TEXTURES[rank] = new ResourceLocation(AmMod.MOD_ID, "textures/gui/rank/" + rank + ".png");
        }
    }

    private RankEmblem() {
    }

    public static void draw(GuiGraphics guiGraphics, int rank, float cx, float cy, float size, float alpha) {
        draw(guiGraphics, rank, cx, cy, size, alpha, 0.0F);
    }

    public static void draw(GuiGraphics guiGraphics, int rank, float cx, float cy, float size, float alpha,
                            float timeSeconds) {
        drawInternal(guiGraphics, rank, cx, cy, size, alpha, timeSeconds, glossPhaseAt(timeSeconds), 0.0F);
    }

    public static int primaryColor(int rank) {
        return EmblemPainter.PRIMARY[metalOf(rank)];
    }

    public static int accentColor(int rank) {
        return EmblemPainter.ACCENT[metalOf(rank)];
    }

    // 按 104 秒回绕：毫秒数直接转 float 会丢精度，动画一顿一顿的
    public static float clockSeconds() {
        return (Util.getMillis() % CLOCK_PERIOD_MS) / 1000.0F;
    }

    public static void invalidateTextures() {
        Arrays.fill(TEXTURE_STATE, TEXTURE_UNKNOWN);
    }

    static void drawInternal(GuiGraphics guiGraphics, int rank, float cx, float cy, float size, float alpha,
                             float timeSeconds, float glossPhase, float flash) {
        drawInternal(guiGraphics, rank, cx, cy, size, alpha, timeSeconds, glossPhase, flash, 1.0F);
    }

    public static void drawDimmed(GuiGraphics guiGraphics, int rank, float cx, float cy, float size, float alpha,
                                  float brightness) {
        drawInternal(guiGraphics, rank, cx, cy, size, alpha, 0.0F, -1.0F, 0.0F, brightness);
    }

    private static void drawInternal(GuiGraphics guiGraphics, int rank, float cx, float cy, float size, float alpha,
                                     float timeSeconds, float glossPhase, float flash, float brightness) {
        if (alpha <= 0.004F || size < 2.0F) {
            return;
        }
        guiGraphics.flush();
        ResourceLocation texture = textureFor(rank);
        if (texture != null) {
            drawTexture(guiGraphics, texture, cx, cy, size, alpha, flash, brightness);
            if (rank > LAST_SHAPE_RANK && size >= NUMERAL_MIN_SIZE) {
                drawNumeral(guiGraphics, MasteryRank.legendaryIndex(rank), cx, cy, size, alpha);
            }
            return;
        }
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        if (buffer.building()) {
            // 调用方自己还开着一批顶点没提交：这时再 begin 会直接抛异常，宁可这一帧不画
            return;
        }
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        buffer.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        SINK.buffer = buffer;
        SINK.matrix = guiGraphics.pose().last().pose();
        try {
            PAINTER.paint(SINK, tierOf(rank), metalOf(rank), cx, cy, size, alpha, timeSeconds, glossPhase, flash);
        } finally {
            SINK.buffer = null;
            SINK.matrix = null;
            Tesselator.getInstance().end();
            RenderSystem.enableCull();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
        }
        if (MasteryRank.isLegendary(rank) && size >= NUMERAL_MIN_SIZE) {
            drawNumeral(guiGraphics, MasteryRank.legendaryIndex(rank), cx, cy, size, alpha);
        }
    }

    private static void drawNumeral(GuiGraphics guiGraphics, int index, float cx, float cy, float size, float alpha) {
        int textAlpha = (int) (255.0F * EmblemPainter.clamp01(alpha));
        // 字的透明度低于 4 会被 Font 当成不透明画出来，快消失时干脆不画
        if (textAlpha < 5) {
            return;
        }
        if (index != numeralIndex) {
            numeralIndex = index;
            numeralText = String.valueOf(index);
        }
        Font font = Minecraft.getInstance().font;
        float scale = Math.max(0.5F, Math.min(2.0F, size / 52.0F));
        int width = font.width(numeralText);
        int half = width / 2 + 3;
        PoseStack pose = guiGraphics.pose();
        pose.pushPose();
        pose.translate(cx, cy + size * 0.5F * 0.76F, 0.0F);
        pose.scale(scale, scale, 1.0F);
        int accent = EmblemPainter.ACCENT[EmblemPainter.METAL_LEGENDARY];
        int plate = EmblemPainter.withAlpha(0xF00B0614, alpha);
        int edge = EmblemPainter.withAlpha(EmblemPainter.PRIMARY[EmblemPainter.METAL_LEGENDARY], alpha);
        guiGraphics.fill(-half, -5, half, 6, plate);
        guiGraphics.fill(-half + 1, -6, half - 1, -5, edge);
        guiGraphics.fill(-half + 1, 6, half - 1, 7, edge);
        guiGraphics.fill(-half - 1, -5, -half, 6, edge);
        guiGraphics.fill(half, -5, half + 1, 6, edge);
        RenderUtil.drawString(guiGraphics, font, numeralText, -width / 2.0F, -4.0F,
                (textAlpha << 24) | (accent & 0x00FFFFFF), false);
        pose.popPose();
    }

    // 放大用最近邻保住像素画的硬边；缩小（比如 GUI 缩放 2 时的排行榜）改线性过滤，
    // 否则最近邻整行整列地丢像素，细线断成虚线。
    private static void drawTexture(GuiGraphics guiGraphics, ResourceLocation texture,
                                    float cx, float cy, float size, float alpha, float flash, float brightness) {
        PoseStack pose = guiGraphics.pose();
        Matrix4f matrix = pose.last().pose();
        float poseScale = (float) Math.sqrt(matrix.m00() * matrix.m00() + matrix.m01() * matrix.m01());
        double physical = size * poseScale * Minecraft.getInstance().getWindow().getGuiScale();
        AbstractTexture handle = Minecraft.getInstance().getTextureManager().getTexture(texture);
        handle.setFilter(physical < TEXTURE_PIXELS - 0.5D, false);

        pose.pushPose();
        pose.translate(cx - size * 0.5F, cy - size * 0.5F, 0.0F);
        pose.scale(size / TEXTURE_PIXELS, size / TEXTURE_PIXELS, 1.0F);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        float light = EmblemPainter.clamp01(brightness);
        RenderSystem.setShaderColor(light, light, light, EmblemPainter.clamp01(alpha));
        guiGraphics.blit(texture, 0, 0, 0.0F, 0.0F, TEXTURE_PIXELS, TEXTURE_PIXELS, TEXTURE_PIXELS, TEXTURE_PIXELS);
        float glow = EmblemPainter.clamp01(flash) * EmblemPainter.clamp01(alpha);
        if (glow > 0.004F) {
            RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, glow);
            guiGraphics.blit(texture, 0, 0, 0.0F, 0.0F, TEXTURE_PIXELS, TEXTURE_PIXELS, TEXTURE_PIXELS, TEXTURE_PIXELS);
            guiGraphics.blit(texture, 0, 0, 0.0F, 0.0F, TEXTURE_PIXELS, TEXTURE_PIXELS, TEXTURE_PIXELS, TEXTURE_PIXELS);
            RenderSystem.defaultBlendFunc();
        }
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.disableBlend();
        pose.popPose();
        // 过滤方式是贴图对象自己的状态，画完放回最近邻，别的地方按默认来
        handle.setFilter(false, false);
    }

    // 39 段以后按金属轮着用 37、38、39 三张，段位的金属是 (段位 - 1) % 3，和这三张的顺序对得上
    private static ResourceLocation textureFor(int rank) {
        int slot = rank <= LAST_TEXTURED_RANK ? Math.max(0, rank)
                : LAST_SHAPE_RANK + (rank - LAST_SHAPE_RANK) % 3;
        byte state = TEXTURE_STATE[slot];
        if (state == TEXTURE_UNKNOWN) {
            boolean present = Minecraft.getInstance().getResourceManager().getResource(TEXTURES[slot]).isPresent();
            state = present ? TEXTURE_PRESENT : TEXTURE_ABSENT;
            TEXTURE_STATE[slot] = state;
        }
        return state == TEXTURE_PRESENT ? TEXTURES[slot] : null;
    }

    static float glossPhaseAt(float timeSeconds) {
        if (timeSeconds <= 0.0F) {
            return -1.0F;
        }
        float cycle = timeSeconds % GLOSS_PERIOD;
        return cycle < GLOSS_DURATION ? cycle / GLOSS_DURATION : -1.0F;
    }

    static int tierOf(int rank) {
        return MasteryRank.isLegendary(rank) ? EmblemPainter.TIER_LEGENDARY : MasteryRank.tier(rank);
    }

    static int metalOf(int rank) {
        return switch (MasteryRank.metal(rank)) {
            case NONE -> EmblemPainter.METAL_NONE;
            case BRONZE -> EmblemPainter.METAL_BRONZE;
            case SILVER -> EmblemPainter.METAL_SILVER;
            case GOLD -> EmblemPainter.METAL_GOLD;
        };
    }

    private static final class BufferSink implements EmblemPainter.Sink {

        private BufferBuilder buffer;
        private Matrix4f matrix;

        @Override
        public void vertex(float x, float y, int argb) {
            this.buffer.vertex(this.matrix, x, y, 0.0F)
                    .color((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, (argb >>> 24) & 0xFF)
                    .endVertex();
        }
    }
}
