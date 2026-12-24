package com.voidless.ui.hello;

import com.voidless.VoidlessClient;
import com.voidless.ui.animation.Easing;
import com.voidless.ui.ios.LinearDynamicTexture;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

/**
 * Procedural calligraphic stroke renderer for the legendary Apple "hello" welcome animation.
 *
 * Uses a continuous Catmull-Rom cursive spline parameterized by cumulative arc length,
 * incrementally rasterized via analytical capsule SDFs onto a 2x HiDPI GL_LINEAR texture
 * for butter-smooth, seam-free variable-width Apple calligraphy at 60/120/240+ FPS.
 */
public final class HelloStrokeRenderer {
    public static final int LOGICAL_WIDTH = 440;
    public static final int LOGICAL_HEIGHT = 200;
    private static final int SCALE = 2;
    private static final int TEX_WIDTH = LOGICAL_WIDTH * SCALE;
    private static final int TEX_HEIGHT = LOGICAL_HEIGHT * SCALE;

    // Optical letter-body center of RAW_POINTS (from 'h' stem to 'o' right edge, excluding trailing flourish)
    private static final float BODY_CENTER_X = (67.0f + 398.0f) * 0.5f;
    private static final float BODY_CENTER_Y = (34.0f + 153.0f) * 0.5f;
    private static final float COMPACT_SCALE_X = 0.80f;
    private static final float COMPACT_SCALE_Y = 1.12f;

    // Visually verified iconic Apple cursive "hello" control points
    private static final float[][] RAW_POINTS = {
        // Lead-in into 'h' stem upstroke
        {42, 132}, {66, 112}, {96, 76}, {118, 46}, {116, 34},
        {102, 38}, {91, 60}, {79, 98}, {67, 152},
        // Retrace cleanly into 'h' arch
        {76, 124}, {95, 100}, {115, 97}, {124, 110}, {118, 136}, {120, 150}, {135, 152},
        // Connect smoothly into 'e'
        {160, 138}, {184, 115}, {193, 101}, {184, 94}, {167, 100},
        {157, 119}, {158, 141}, {173, 152}, {197, 147},
        // First tall 'l' (open airy loop)
        {223, 122}, {252, 80}, {273, 46}, {271, 34}, {257, 38},
        {246, 58}, {234, 95}, {225, 137}, {230, 151}, {247, 152},
        // Second tall 'l' (parallel rhythm)
        {274, 123}, {303, 80}, {324, 46}, {322, 34}, {308, 38},
        {297, 58}, {285, 95}, {276, 137}, {281, 151}, {300, 151},
        // Clean single-oval 'o' with classic Apple upper-right exit flourish
        {322, 138}, {342, 114}, {360, 96}, {382, 95}, {398, 110},
        {394, 136}, {374, 153}, {350, 148}, {342, 126}, {354, 102},
        {376, 95}, {392, 106}, {402, 120}, {422, 120}, {442, 112}
    };

    private static int instanceCounter = 0;

    private final float[] sampleX;
    private final float[] sampleY;
    private final float[] cumulativeLen;
    private final float totalLength;

    private final float[] alphaBuffer = new float[TEX_WIDTH * TEX_HEIGHT];
    private NativeImage image;
    private LinearDynamicTexture texture;
    private Identifier textureId;
    private int paintedSegments = 0;

    public HelloStrokeRenderer() {
        // Apply compact Apple proportions and optically center both X and Y inside LOGICAL_WIDTH x LOGICAL_HEIGHT
        int n = RAW_POINTS.length;
        float[][] centered = new float[n][2];
        for (int i = 0; i < n; i++) {
            float lx = (RAW_POINTS[i][0] - BODY_CENTER_X) * COMPACT_SCALE_X + LOGICAL_WIDTH * 0.5f;
            float ly = (RAW_POINTS[i][1] - BODY_CENTER_Y) * COMPACT_SCALE_Y + LOGICAL_HEIGHT * 0.5f;
            centered[i][0] = lx * SCALE;
            centered[i][1] = ly * SCALE;
        }

        // Dense Catmull-Rom sampling for ultra-smooth curves
        final int subSteps = 10;
        List<float[]> pts = new ArrayList<>((n - 1) * subSteps + 1);
        for (int i = 0; i < n - 1; i++) {
            float[] p0 = centered[Math.max(0, i - 1)];
            float[] p1 = centered[i];
            float[] p2 = centered[i + 1];
            float[] p3 = centered[Math.min(n - 1, i + 2)];
            for (int s = 0; s < subSteps; s++) {
                float t = s / (float) subSteps;
                pts.add(catmullRom(p0, p1, p2, p3, t));
            }
        }
        pts.add(centered[n - 1]);

        int count = pts.size();
        this.sampleX = new float[count];
        this.sampleY = new float[count];
        this.cumulativeLen = new float[count];

        float len = 0.0f;
        for (int i = 0; i < count; i++) {
            sampleX[i] = pts.get(i)[0];
            sampleY[i] = pts.get(i)[1];
            if (i > 0) {
                len += (float) Math.hypot(sampleX[i] - sampleX[i - 1], sampleY[i] - sampleY[i - 1]);
            }
            cumulativeLen[i] = len;
        }
        this.totalLength = Math.max(1.0f, len);
    }

    public void reset() {
        java.util.Arrays.fill(alphaBuffer, 0.0f);
        paintedSegments = 0;
        if (image != null) {
            for (int y = 0; y < TEX_HEIGHT; y++) {
                for (int x = 0; x < TEX_WIDTH; x++) {
                    image.setColorArgb(x, y, 0);
                }
            }
            if (texture != null) {
                texture.upload();
            }
        }
    }

    /**
     * Advances the handwritten stroke to progress [0..1] and renders the calligraphic "hello"
     * centered at (centerX, centerY) with a soft floating drop shadow.
     */
    public void render(
        DrawContext context,
        int centerX,
        int centerY,
        int drawWidth,
        float writeProgress,
        float alpha
    ) {
        if (alpha <= 0.005f || drawWidth <= 10) {
            return;
        }

        ensureTexture();

        float clampedProg = Easing.clamp01(writeProgress);
        if (clampedProg > 0.0f) {
            advanceStroke(clampedProg);
        }

        int drawHeight = Math.round(drawWidth * (LOGICAL_HEIGHT / (float) LOGICAL_WIDTH));
        int drawX = centerX - drawWidth / 2;
        int drawY = centerY - drawHeight / 2;

        // Soft ambient shadow for floating Apple typography depth
        context.drawTexture(
            RenderPipelines.GUI_TEXTURED,
            textureId,
            drawX,
            drawY + 3,
            0.0f,
            0.0f,
            drawWidth,
            drawHeight,
            TEX_WIDTH,
            TEX_HEIGHT,
            TEX_WIDTH,
            TEX_HEIGHT,
            Easing.withAlpha(0x050A1F, alpha * 0.24f)
        );

        // Crisp luminous white Apple calligraphy stroke
        context.drawTexture(
            RenderPipelines.GUI_TEXTURED,
            textureId,
            drawX,
            drawY,
            0.0f,
            0.0f,
            drawWidth,
            drawHeight,
            TEX_WIDTH,
            TEX_HEIGHT,
            TEX_WIDTH,
            TEX_HEIGHT,
            Easing.withAlpha(0xFFFFFF, alpha)
        );
    }

    private void ensureTexture() {
        if (texture != null) {
            return;
        }
        this.image = new NativeImage(TEX_WIDTH, TEX_HEIGHT, true);
        this.textureId = VoidlessClient.id("vector/hello_script_" + (++instanceCounter));
        this.texture = new LinearDynamicTexture(() -> textureId.toString(), image);
        MinecraftClient.getInstance().getTextureManager().registerTexture(textureId, texture);
    }

    private void advanceStroke(float progress) {
        int maxSegments = sampleX.length - 1;
        if (paintedSegments >= maxSegments) {
            return;
        }

        // Convert normalized progress into target arc-length distance
        float targetDist = progress * totalLength;
        int targetSegment = paintedSegments;
        while (targetSegment < maxSegments && cumulativeLen[targetSegment + 1] <= targetDist) {
            targetSegment++;
        }
        if (progress >= 0.999f) {
            targetSegment = maxSegments;
        }

        if (targetSegment <= paintedSegments) {
            return;
        }

        final float aa = 1.4f * SCALE;
        for (int i = paintedSegments; i < targetSegment; i++) {
            float ax = sampleX[i];
            float ay = sampleY[i];
            float bx = sampleX[i + 1];
            float by = sampleY[i + 1];
            float dx = bx - ax;
            float dy = by - ay;
            float segLen = (float) Math.hypot(dx, dy) + 1e-5f;

            // Calligraphic brush dynamics: richer downstrokes, sleeker upstrokes, tapered ends
            float down = Math.max(0.0f, dy / segLen);
            float tNorm = i / (float) maxSegments;
            float taper = Math.min(1.0f, tNorm / 0.03f) * Math.min(1.0f, (1.0f - tNorm) / 0.045f);
            float radius = (4.8f + 2.1f * down) * (0.52f + 0.48f * taper) * SCALE;

            int x0 = Math.max(0, (int) Math.floor(Math.min(ax, bx) - radius - aa - 1.0f));
            int x1 = Math.min(TEX_WIDTH - 1, (int) Math.ceil(Math.max(ax, bx) + radius + aa + 1.0f));
            int y0 = Math.max(0, (int) Math.floor(Math.min(ay, by) - radius - aa - 1.0f));
            int y1 = Math.min(TEX_HEIGHT - 1, (int) Math.ceil(Math.max(ay, by) + radius + aa + 1.0f));
            float denom = dx * dx + dy * dy + 1e-5f;

            for (int py = y0; py <= y1; py++) {
                int rowOffset = py * TEX_WIDTH;
                for (int px = x0; px <= x1; px++) {
                    float h = Easing.clamp01(((px - ax) * dx + (py - ay) * dy) / denom);
                    float dist = (float) Math.hypot(px - (ax + dx * h), py - (ay + dy * h)) - radius;
                    float t = Easing.clamp01(0.5f - dist / aa);
                    float cov = t * t * (3.0f - 2.0f * t);

                    int idx = rowOffset + px;
                    if (cov > alphaBuffer[idx]) {
                        alphaBuffer[idx] = cov;
                        int a = Math.round(cov * 255.0f);
                        image.setColorArgb(px, py, (a << 24) | 0xFFFFFF);
                    }
                }
            }
        }

        paintedSegments = targetSegment;
        texture.upload();
    }

    private static float[] catmullRom(float[] p0, float[] p1, float[] p2, float[] p3, float t) {
        float t2 = t * t;
        float t3 = t2 * t;
        float x = 0.5f * (
            (2.0f * p1[0])
                + (-p0[0] + p2[0]) * t
                + (2.0f * p0[0] - 5.0f * p1[0] + 4.0f * p2[0] - p3[0]) * t2
                + (-p0[0] + 3.0f * p1[0] - 3.0f * p2[0] + p3[0]) * t3
        );
        float y = 0.5f * (
            (2.0f * p1[1])
                + (-p0[1] + p2[1]) * t
                + (2.0f * p0[1] - 5.0f * p1[1] + 4.0f * p2[1] - p3[1]) * t2
                + (-p0[1] + 3.0f * p1[1] - 3.0f * p2[1] + p3[1]) * t3
        );
        return new float[]{x, y};
    }
}
