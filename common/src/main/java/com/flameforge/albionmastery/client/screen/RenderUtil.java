package com.flameforge.albionmastery.client.screen;

import com.flameforge.albionmastery.mixin.GuiGraphicsInvoker;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

// GuiGraphics 只能画轴对齐矩形，这套界面要大量六边形、斜线和扇形，所以直接用 Tesselator 出三角形
// begin() / end() 之间攒下整屏的节点和连线，最终只产生一次绘制调用
public final class RenderUtil {

    private static final int CIRCLE_SEGMENTS = 28;

    private static final int CIRCLE_SEGMENTS_MAX = 720;

    // 固定 28 段在半径几十像素时够圆，放大到几百上千就能看出棱角，圆环又是界面里半径最大的东西
    // 所以按半径给段数：300 像素 300 段，弦高不到 0.02 像素
    private static int segmentsFor(float radius) {
        return Math.max(CIRCLE_SEGMENTS, Math.min(CIRCLE_SEGMENTS_MAX, (int) Math.ceil(radius)));
    }

    private RenderUtil() {
    }

    public static BufferBuilder begin() {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        return openBatch(DefaultVertexFormat.POSITION_COLOR);
    }

    public static void end() {
        submitBatch();
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    private static BufferBuilder open;

    // 所有 BufferBuilder 共用 Tesselator 里同一块缓冲，上一批没提交就再开一批，前一批的顶点会悄悄混进后一批；
    // 画徽章这类可能被嵌套调用的地方先问一声，开着就这一帧不画。
    public static boolean isBatchOpen() {
        return open != null;
    }

    public static BufferBuilder openBatch(VertexFormat format) {
        if (open != null) {
            throw new IllegalStateException("上一批顶点还没提交");
        }
        open = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, format);
        return open;
    }

    public static void submitBatch() {
        BufferBuilder buffer = open;
        open = null;
        if (buffer == null) {
            return;
        }
        MeshData mesh = buffer.build();
        if (mesh != null) {
            BufferUploader.drawWithShader(mesh);
        }
    }

    // 阿尔比恩的专精盘用的就是平顶六边形节点，这里保持一致
    public static float[][] hexagon(float cx, float cy, float radius) {
        float[][] points = new float[6][2];
        for (int i = 0; i < 6; i++) {
            points[i][0] = cx + UNIT_COS[i] * radius;
            points[i][1] = cy + UNIT_SIN[i] * radius;
        }
        return points;
    }

    // 偏移 30 度得到平顶六边形；整张图每帧要画上万次，现算三角函数太亏
    private static final float[] UNIT_COS = unitHexagon(true);

    private static final float[] UNIT_SIN = unitHexagon(false);

    private static float[] unitHexagon(boolean cosine) {
        float[] out = new float[6];
        for (int i = 0; i < 6; i++) {
            double angle = Math.PI / 6.0D + Math.PI / 3.0D * i;
            out[i] = (float) (cosine ? Math.cos(angle) : Math.sin(angle));
        }
        return out;
    }

    // 不用 blit：法术图标是不带透明通道的 16x16 方块，整块贴上去就是方框戳在圆润的六边形节点里；改用带纹理坐标的三角形，等于把贴图剪成六边形
    // 自成一次绘制调用，不进 begin() 那个批次（批次是纯色的，没有纹理坐标）
    public static void texturedHexagon(Matrix4f matrix, ResourceLocation texture,
                                       float cx, float cy, float radius, float crop, float alpha) {
        if (radius <= 0.0F || alpha <= 0.0F) {
            return;
        }
        float[][] points = hexagon(cx, cy, radius);
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, texture);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        // 六边形顶点是按屏幕坐标顺时针排的，这个绕向在 GUI 投影下会被背面剔除整个吃掉——
        // 纯色批次（begin()）里就是靠关掉剔除才画得出来的，这里同样要关，画完再开回去
        RenderSystem.disableCull();
        BufferBuilder buffer = openBatch(DefaultVertexFormat.POSITION_TEX_COLOR);
        float half = 0.5F * crop;
        for (int i = 0; i < points.length; i++) {
            float[] a = points[i];
            float[] b = points[(i + 1) % points.length];
            buffer.addVertex(matrix, cx, cy, 0.0F).setUv(0.5F, 0.5F).setColor(1.0F, 1.0F, 1.0F, alpha);
            buffer.addVertex(matrix, a[0], a[1], 0.0F)
                    .setUv(0.5F + (a[0] - cx) / radius * half, 0.5F + (a[1] - cy) / radius * half)
                    .setColor(1.0F, 1.0F, 1.0F, alpha);
            buffer.addVertex(matrix, b[0], b[1], 0.0F)
                    .setUv(0.5F + (b[0] - cx) / radius * half, 0.5F + (b[1] - cy) / radius * half)
                    .setColor(1.0F, 1.0F, 1.0F, alpha);
        }
        submitBatch();
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    public static void polygon(BufferBuilder buffer, Matrix4f matrix, float[][] points, int argb) {
        if (points.length < 3) {
            return;
        }
        float a = alpha(argb);
        float r = red(argb);
        float g = green(argb);
        float b = blue(argb);
        for (int i = 1; i < points.length - 1; i++) {
            buffer.addVertex(matrix, points[0][0], points[0][1], 0.0F).setColor(r, g, b, a);
            buffer.addVertex(matrix, points[i][0], points[i][1], 0.0F).setColor(r, g, b, a);
            buffer.addVertex(matrix, points[i + 1][0], points[i + 1][1], 0.0F).setColor(r, g, b, a);
        }
    }

    // 用来做「节点随等级从底部往上填满」的效果
    // Sutherland–Hodgman 对单条半平面裁剪，凸多边形裁完仍是凸多边形，可以直接扇形三角化
    public static void polygonClippedBelow(BufferBuilder buffer, Matrix4f matrix,
                                           float[][] points, float yThreshold, int argb) {
        List<float[]> output = new ArrayList<>(points.length + 2);
        int n = points.length;
        for (int i = 0; i < n; i++) {
            float[] current = points[i];
            float[] next = points[(i + 1) % n];
            boolean currentIn = current[1] >= yThreshold;
            boolean nextIn = next[1] >= yThreshold;
            if (currentIn) {
                output.add(current);
            }
            if (currentIn != nextIn) {
                float dy = next[1] - current[1];
                if (Math.abs(dy) > 1.0E-5F) {
                    float t = (yThreshold - current[1]) / dy;
                    output.add(new float[]{current[0] + (next[0] - current[0]) * t, yThreshold});
                }
            }
        }
        if (output.size() >= 3) {
            polygon(buffer, matrix, output.toArray(new float[0][]), argb);
        }
    }

    public static void polygonOutline(BufferBuilder buffer, Matrix4f matrix,
                                      float[][] points, float width, int argb) {
        int n = points.length;
        for (int i = 0; i < n; i++) {
            float[] current = points[i];
            float[] next = points[(i + 1) % n];
            line(buffer, matrix, current[0], current[1], next[0], next[1], width, argb);
        }
    }

    public static void disc(BufferBuilder buffer, Matrix4f matrix,
                            float cx, float cy, float radius, int argb) {
        float a = alpha(argb);
        float r = red(argb);
        float g = green(argb);
        float b = blue(argb);
        int segments = segmentsFor(radius);
        double step = Math.PI * 2.0D / segments;
        for (int i = 0; i < segments; i++) {
            double a0 = step * i;
            double a1 = step * (i + 1);
            buffer.addVertex(matrix, cx, cy, 0.0F).setColor(r, g, b, a);
            buffer.addVertex(matrix, cx + (float) (Math.cos(a0) * radius), cy + (float) (Math.sin(a0) * radius), 0.0F)
                    .setColor(r, g, b, a);
            buffer.addVertex(matrix, cx + (float) (Math.cos(a1) * radius), cy + (float) (Math.sin(a1) * radius), 0.0F)
                    .setColor(r, g, b, a);
        }
    }

    public static void ring(BufferBuilder buffer, Matrix4f matrix,
                            float cx, float cy, float inner, float outer,
                            int argb, double startAngle, double sweep) {
        if (sweep <= 0.0D) {
            return;
        }
        float a = alpha(argb);
        float r = red(argb);
        float g = green(argb);
        float b = blue(argb);
        int segments = Math.max(2, (int) Math.ceil(segmentsFor(outer) * (sweep / (Math.PI * 2.0D))));
        double step = sweep / segments;
        for (int i = 0; i < segments; i++) {
            double a0 = startAngle + step * i;
            double a1 = startAngle + step * (i + 1);
            float cos0 = (float) Math.cos(a0);
            float sin0 = (float) Math.sin(a0);
            float cos1 = (float) Math.cos(a1);
            float sin1 = (float) Math.sin(a1);

            float x0i = cx + cos0 * inner;
            float y0i = cy + sin0 * inner;
            float x0o = cx + cos0 * outer;
            float y0o = cy + sin0 * outer;
            float x1i = cx + cos1 * inner;
            float y1i = cy + sin1 * inner;
            float x1o = cx + cos1 * outer;
            float y1o = cy + sin1 * outer;

            buffer.addVertex(matrix, x0i, y0i, 0.0F).setColor(r, g, b, a);
            buffer.addVertex(matrix, x0o, y0o, 0.0F).setColor(r, g, b, a);
            buffer.addVertex(matrix, x1o, y1o, 0.0F).setColor(r, g, b, a);

            buffer.addVertex(matrix, x0i, y0i, 0.0F).setColor(r, g, b, a);
            buffer.addVertex(matrix, x1o, y1o, 0.0F).setColor(r, g, b, a);
            buffer.addVertex(matrix, x1i, y1i, 0.0F).setColor(r, g, b, a);
        }
    }

    public static void line(BufferBuilder buffer, Matrix4f matrix,
                            float x1, float y1, float x2, float y2, float width, int argb) {
        float dx = x2 - x1;
        float dy = y2 - y1;
        float length = (float) Math.sqrt(dx * dx + dy * dy);
        if (length < 1.0E-4F) {
            return;
        }
        float nx = -dy / length * (width / 2.0F);
        float ny = dx / length * (width / 2.0F);

        float a = alpha(argb);
        float r = red(argb);
        float g = green(argb);
        float b = blue(argb);

        buffer.addVertex(matrix, x1 + nx, y1 + ny, 0.0F).setColor(r, g, b, a);
        buffer.addVertex(matrix, x1 - nx, y1 - ny, 0.0F).setColor(r, g, b, a);
        buffer.addVertex(matrix, x2 - nx, y2 - ny, 0.0F).setColor(r, g, b, a);

        buffer.addVertex(matrix, x1 + nx, y1 + ny, 0.0F).setColor(r, g, b, a);
        buffer.addVertex(matrix, x2 - nx, y2 - ny, 0.0F).setColor(r, g, b, a);
        buffer.addVertex(matrix, x2 + nx, y2 + ny, 0.0F).setColor(r, g, b, a);
    }

    // 颜色直接加到底色上，越叠越亮，只适合画光
    // 必须配 endAdditive()，它会把混合函数恢复成默认
    public static BufferBuilder beginAdditive() {
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        return openBatch(DefaultVertexFormat.POSITION_COLOR);
    }

    public static void endAdditive() {
        submitBatch();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    public static void vertex(BufferBuilder buffer, Matrix4f matrix, float x, float y, int argb) {
        buffer.addVertex(matrix, x, y, 0.0F).setColor(argb);
    }

    public static void gradientQuad(BufferBuilder buffer, Matrix4f matrix,
                                    float x0, float y0, int c0, float x1, float y1, int c1,
                                    float x2, float y2, int c2, float x3, float y3, int c3) {
        vertex(buffer, matrix, x0, y0, c0);
        vertex(buffer, matrix, x1, y1, c1);
        vertex(buffer, matrix, x2, y2, c2);
        vertex(buffer, matrix, x0, y0, c0);
        vertex(buffer, matrix, x2, y2, c2);
        vertex(buffer, matrix, x3, y3, c3);
    }

    public static void radialGradient(BufferBuilder buffer, Matrix4f matrix, float cx, float cy, float radius,
                                      int centerArgb, int edgeArgb) {
        if (radius <= 0.0F) {
            return;
        }
        int segments = Math.max(24, Math.min(96, (int) Math.ceil(radius * 0.6F)));
        double step = Math.PI * 2.0D / segments;
        for (int i = 0; i < segments; i++) {
            double a0 = step * i;
            double a1 = step * (i + 1);
            vertex(buffer, matrix, cx, cy, centerArgb);
            vertex(buffer, matrix, cx + (float) (Math.cos(a0) * radius), cy + (float) (Math.sin(a0) * radius), edgeArgb);
            vertex(buffer, matrix, cx + (float) (Math.cos(a1) * radius), cy + (float) (Math.sin(a1) * radius), edgeArgb);
        }
    }

    public static void ringGradient(BufferBuilder buffer, Matrix4f matrix, float cx, float cy,
                                    float inner, float outer, int innerArgb, int outerArgb) {
        if (outer <= inner || outer <= 0.0F) {
            return;
        }
        int segments = segmentsFor(outer);
        double step = Math.PI * 2.0D / segments;
        float ri = Math.max(0.0F, inner);
        for (int i = 0; i < segments; i++) {
            float c0 = (float) Math.cos(step * i);
            float s0 = (float) Math.sin(step * i);
            float c1 = (float) Math.cos(step * (i + 1));
            float s1 = (float) Math.sin(step * (i + 1));
            gradientQuad(buffer, matrix,
                    cx + c0 * ri, cy + s0 * ri, innerArgb,
                    cx + c0 * outer, cy + s0 * outer, outerArgb,
                    cx + c1 * outer, cy + s1 * outer, outerArgb,
                    cx + c1 * ri, cy + s1 * ri, innerArgb);
        }
    }

    public static void softRing(BufferBuilder buffer, Matrix4f matrix, float cx, float cy,
                                float radius, float halfWidth, int argb) {
        int clear = argb & 0x00FFFFFF;
        ringGradient(buffer, matrix, cx, cy, radius - halfWidth, radius, clear, argb);
        ringGradient(buffer, matrix, cx, cy, radius, radius + halfWidth, argb, clear);
    }

    public static void gradientLine(BufferBuilder buffer, Matrix4f matrix, float x1, float y1, float x2, float y2,
                                    float width, int argb1, int argb2) {
        float dx = x2 - x1;
        float dy = y2 - y1;
        float length = (float) Math.sqrt(dx * dx + dy * dy);
        if (length < 1.0E-4F) {
            return;
        }
        float nx = -dy / length * (width / 2.0F);
        float ny = dx / length * (width / 2.0F);
        gradientQuad(buffer, matrix,
                x1 + nx, y1 + ny, argb1,
                x1 - nx, y1 - ny, argb1,
                x2 - nx, y2 - ny, argb2,
                x2 + nx, y2 + ny, argb2);
    }

    public static void lightStreak(BufferBuilder buffer, Matrix4f matrix, float cx, float cy,
                                   float halfLength, float halfThickness, int argb) {
        if (halfLength <= 0.0F || halfThickness <= 0.0F) {
            return;
        }
        int clear = argb & 0x00FFFFFF;
        float left = cx - halfLength;
        float right = cx + halfLength;
        float top = cy - halfThickness;
        float bottom = cy + halfThickness;
        vertex(buffer, matrix, cx, cy, argb);
        vertex(buffer, matrix, left, cy, clear);
        vertex(buffer, matrix, cx, top, clear);
        vertex(buffer, matrix, cx, cy, argb);
        vertex(buffer, matrix, cx, top, clear);
        vertex(buffer, matrix, right, cy, clear);
        vertex(buffer, matrix, cx, cy, argb);
        vertex(buffer, matrix, right, cy, clear);
        vertex(buffer, matrix, cx, bottom, clear);
        vertex(buffer, matrix, cx, cy, argb);
        vertex(buffer, matrix, cx, bottom, clear);
        vertex(buffer, matrix, left, cy, clear);
    }

    public static void softRect(BufferBuilder buffer, Matrix4f matrix, float x0, float y0, float x1, float y1,
                                float featherX, float featherY, int argb) {
        int clear = argb & 0x00FFFFFF;
        float ox0 = x0 - featherX;
        float ox1 = x1 + featherX;
        float oy0 = y0 - featherY;
        float oy1 = y1 + featherY;
        gradientQuad(buffer, matrix, x0, y0, argb, x1, y0, argb, x1, y1, argb, x0, y1, argb);
        gradientQuad(buffer, matrix, x0, oy0, clear, x1, oy0, clear, x1, y0, argb, x0, y0, argb);
        gradientQuad(buffer, matrix, x0, y1, argb, x1, y1, argb, x1, oy1, clear, x0, oy1, clear);
        gradientQuad(buffer, matrix, ox0, y0, clear, x0, y0, argb, x0, y1, argb, ox0, y1, clear);
        gradientQuad(buffer, matrix, x1, y0, argb, ox1, y0, clear, ox1, y1, clear, x1, y1, argb);
        gradientQuad(buffer, matrix, x0, y0, argb, ox0, y0, clear, ox0, oy0, clear, x0, oy0, clear);
        // 四个角：亮的那个顶点放在第一个，两个三角形都带上它，角上才是均匀的渐隐
        gradientQuad(buffer, matrix, x1, y0, argb, x1, oy0, clear, ox1, oy0, clear, ox1, y0, clear);
        gradientQuad(buffer, matrix, x0, y1, argb, x0, oy1, clear, ox0, oy1, clear, ox0, y1, clear);
        gradientQuad(buffer, matrix, x1, y1, argb, ox1, y1, clear, ox1, oy1, clear, x1, oy1, clear);
    }

    public static void diamond(BufferBuilder buffer, Matrix4f matrix, float cx, float cy, float radius, int argb) {
        gradientQuad(buffer, matrix, cx, cy - radius, argb, cx + radius, cy, argb,
                cx, cy + radius, argb, cx - radius, cy, argb);
    }

    public static int withAlpha(int argb, float scale) {
        int a = (int) (((argb >>> 24) & 0xFF) * Math.max(0.0F, Math.min(1.0F, scale)));
        return (a << 24) | (argb & 0x00FFFFFF);
    }

    public static int scaleBrightness(int argb, float scale) {
        int a = (argb >>> 24) & 0xFF;
        int r = clamp255((int) (((argb >> 16) & 0xFF) * scale));
        int g = clamp255((int) (((argb >> 8) & 0xFF) * scale));
        int b = clamp255((int) ((argb & 0xFF) * scale));
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    public static int lerpColor(int from, int to, float t) {
        float k = Math.max(0.0F, Math.min(1.0F, t));
        int a = (int) (((from >>> 24) & 0xFF) + (((to >>> 24) & 0xFF) - ((from >>> 24) & 0xFF)) * k);
        int r = (int) (((from >> 16) & 0xFF) + (((to >> 16) & 0xFF) - ((from >> 16) & 0xFF)) * k);
        int g = (int) (((from >> 8) & 0xFF) + (((to >> 8) & 0xFF) - ((from >> 8) & 0xFF)) * k);
        int b = (int) ((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * k);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static int clamp255(int value) {
        return Math.max(0, Math.min(255, value));
    }

    private static float alpha(int argb) {
        return ((argb >>> 24) & 0xFF) / 255.0F;
    }

    private static float red(int argb) {
        return ((argb >> 16) & 0xFF) / 255.0F;
    }

    private static float green(int argb) {
        return ((argb >> 8) & 0xFF) / 255.0F;
    }

    private static float blue(int argb) {
        return (argb & 0xFF) / 255.0F;
    }

    // 原版 GuiGraphics 只有 int 坐标的重载，浮点那个是 NeoForge 补丁加的，这里照它的实现写一份，两个加载器上画出来一样
    public static int drawString(GuiGraphics guiGraphics, Font font, @Nullable String text, float x, float y,
                                 int color, boolean shadow) {
        if (text == null) {
            return 0;
        }
        int width = font.drawInBatch(text, x, y, color, shadow, guiGraphics.pose().last().pose(),
                guiGraphics.bufferSource(), Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT,
                font.isBidirectional());
        // 不补这次刷新的话，字会被后面画的色块盖住
        ((GuiGraphicsInvoker) guiGraphics).albionmastery$flushIfUnmanaged();
        return width;
    }
}
