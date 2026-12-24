package com.voidless.ui.matte;

import com.voidless.VoidlessClient;
import com.voidless.feature.ThemeFeature;
import com.voidless.ui.animation.Easing;
import com.voidless.ui.ios.LinearDynamicTexture;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.util.Identifier;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Native physical-pixel Dark Matte UI renderer for Voidless Client.
 *
 * Designed to be called inside a 1:1 physical framebuffer pixel matrix
 * (scale = 1 / window.getScaleFactor()) so every border is a razor-sharp
 * 1 physical pixel hairline (#262B36), every rounded corner uses 16x MSAA
 * at native screen resolution, and there is zero Minecraft GUI-scale pixelation.
 */
public final class MatteUiRenderer {
    public static final int SURFACE_BASE     = 0xFF111318;
    public static final int SURFACE_ELEVATED = 0xFF181B22;
    public static final int SURFACE_HOVER    = 0xFF1E222B;
    public static final int SURFACE_ACTIVE   = 0xFF222733;
    public static final int BORDER_SUBTLE    = 0xFF262B36;
    public static final int BORDER_STRONG    = 0xFF343B4B;
    public static final int ACCENT_BLUE      = 0xFF6E9BE8;

    public static final int TEXT_PRIMARY     = 0xFFEEF2F7;
    public static final int TEXT_SECONDARY   = 0xFF8C94A6;
    public static final int TEXT_MUTED       = 0xFF5D6578;

    public static int accent() {
        return ThemeFeature.getAccentColor();
    }

    public static int accentHover() {
        return ThemeFeature.getAccentHoverColor();
    }

    public static int accentContrastText() {
        return ThemeFeature.getContrastTextColor();
    }

    private static final int MAX_CACHE = 96;

    private record BoxKey(int radius, int fillArgb, int borderArgb) {}
    private record BoxAsset(Identifier id, int texSize, int cornerPx) {}

    private static final Map<BoxKey, BoxAsset> BOX_CACHE = new LinkedHashMap<>(24, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<BoxKey, BoxAsset> eldest) {
            return size() > MAX_CACHE;
        }
    };

    private static int texCounter = 0;

    private MatteUiRenderer() {}

    /**
     * Draws a razor-sharp flat matte rounded rectangle in native 1:1 physical pixel space
     * with an exact 1px border (zero blur, zero shadow haze, zero 3x GUI-scale chunkiness).
     */
    public static void drawPanel(
        DrawContext context,
        int x, int y, int width, int height,
        int radius,
        int fillArgb,
        int borderArgb,
        float alpha
    ) {
        if (alpha <= 0.005f || width <= 0 || height <= 0) {
            return;
        }

        int r = Math.max(0, Math.min(radius, Math.min(width, height) / 2));
        if (r <= 1) {
            int fill = Easing.multiplyAlpha(fillArgb, alpha);
            int border = Easing.multiplyAlpha(borderArgb, alpha);
            context.fill(x, y, x + width, y + height, fill);
            if (((border >>> 24) & 0xFF) > 0) {
                context.fill(x, y, x + width, y + 1, border);
                context.fill(x, y + height - 1, x + width, y + height, border);
                context.fill(x, y, x + 1, y + height, border);
                context.fill(x + width - 1, y, x + width, y + height, border);
            }
            return;
        }

        BoxAsset asset = getOrCreateBox(r, fillArgb, borderArgb);
        int c = asset.cornerPx();
        int s = asset.texSize();
        int m = s - c * 2;
        int midW = Math.max(0, width - c * 2);
        int midH = Math.max(0, height - c * 2);
        int tint = Easing.withAlpha(0xFFFFFF, alpha);

        // Top row
        blit(context, asset.id(), x, y, c, c, 0, 0, c, c, s, tint);
        if (midW > 0) blit(context, asset.id(), x + c, y, midW, c, c, 0, m, c, s, tint);
        blit(context, asset.id(), x + c + midW, y, c, c, c + m, 0, c, c, s, tint);

        // Middle row
        if (midH > 0) {
            blit(context, asset.id(), x, y + c, c, midH, 0, c, c, m, s, tint);
            if (midW > 0) blit(context, asset.id(), x + c, y + c, midW, midH, c, c, m, m, s, tint);
            blit(context, asset.id(), x + c + midW, y + c, c, midH, c + m, c, c, m, s, tint);
        }

        // Bottom row
        int by = y + c + midH;
        blit(context, asset.id(), x, by, c, c, 0, c + m, c, c, s, tint);
        if (midW > 0) blit(context, asset.id(), x + c, by, midW, c, c, c + m, m, c, s, tint);
        blit(context, asset.id(), x + c + midW, by, c, c, c + m, c + m, c, c, s, tint);
    }

    /** Exact 1 physical pixel horizontal divider. */
    public static void drawHLine(DrawContext context, int x1, int x2, int y, float alpha) {
        context.fill(x1, y, x2, y + 1, Easing.multiplyAlpha(BORDER_SUBTLE, alpha));
    }

    /** Exact 1 physical pixel vertical divider. */
    public static void drawVLine(DrawContext context, int x, int y1, int y2, float alpha) {
        context.fill(x, y1, x + 1, y2, Easing.multiplyAlpha(BORDER_SUBTLE, alpha));
    }

    /**
     * Crisp 1:1 physical-pixel flat dark matte pill toggle switch (no blur/glow).
     */
    public static void drawToggleNative(
        DrawContext context,
        int x, int y,
        int width, int height,
        float onProgress,
        float alpha
    ) {
        float t = Easing.clamp01(onProgress);
        int acc = accent();
        int ar = (acc >> 16) & 0xFF;
        int ag = (acc >> 8) & 0xFF;
        int ab = acc & 0xFF;
        int tr = Math.round(Easing.lerp(0x23, ar, t));
        int tg = Math.round(Easing.lerp(0x28, ag, t));
        int tb = Math.round(Easing.lerp(0x33, ab, t));
        int trackFill = 0xFF000000 | (tr << 16) | (tg << 8) | tb;
        int trackBorder = t > 0.5f ? trackFill : BORDER_STRONG;

        drawPanel(context, x, y, width, height, height / 2, trackFill, trackBorder, alpha);

        int pad = Math.max(2, Math.round(height * 0.14f));
        int knob = height - pad * 2;
        int knobX = Math.round(x + pad + t * (width - knob - pad * 2));
        int knobColor = (t > 0.55f && accentContrastText() == 0xFF0E1117 && ((ar + ag + ab) > 650))
            ? 0xFF111318
            : TEXT_PRIMARY;
        drawPanel(context, knobX, y + pad, knob, knob, knob / 2, knobColor, 0x00000000, alpha);
    }

    private static void blit(
        DrawContext context, Identifier id,
        int x, int y, int w, int h,
        int u, int v, int rw, int rh,
        int texSize, int color
    ) {
        if (w <= 0 || h <= 0) return;
        context.drawTexture(
            RenderPipelines.GUI_TEXTURED, id,
            x, y, (float) u, (float) v,
            w, h, rw, rh, texSize, texSize, color
        );
    }

    private static BoxAsset getOrCreateBox(int radius, int fillArgb, int borderArgb) {
        BoxKey key = new BoxKey(radius, fillArgb, borderArgb);
        BoxAsset existing = BOX_CACHE.get(key);
        if (existing != null) {
            return existing;
        }

        int cornerPx = radius + 2;
        int midPx = 4;
        int size = cornerPx * 2 + midPx;
        NativeImage img = new NativeImage(size, size, true);

        float half = size * 0.5f;
        float r = (float) radius;
        float borderW = 1.0f; // Exact 1 physical pixel hairline

        float fA = ((fillArgb >>> 24) & 0xFF) / 255.0f;
        float fR = (fillArgb >>> 16) & 0xFF;
        float fG = (fillArgb >>> 8) & 0xFF;
        float fB = fillArgb & 0xFF;

        float bA = ((borderArgb >>> 24) & 0xFF) / 255.0f;
        float bR = (borderArgb >>> 16) & 0xFF;
        float bG = (borderArgb >>> 8) & 0xFF;
        float bB = borderArgb & 0xFF;

        // 4x4 stratified MSAA for mathematically razor-sharp 1:1 physical-pixel corners
        final int msaa = 4;
        final float invM = 1.0f / msaa;
        final float invTot = 1.0f / (msaa * msaa);

        for (int py = 0; py < size; py++) {
            for (int px = 0; px < size; px++) {
                float sumR = 0.0f, sumG = 0.0f, sumB = 0.0f, sumA = 0.0f;
                for (int sy = 0; sy < msaa; sy++) {
                    float yRel = (py + (sy + 0.5f) * invM) - half;
                    for (int sx = 0; sx < msaa; sx++) {
                        float xRel = (px + (sx + 0.5f) * invM) - half;
                        float d = roundedBoxSdf(xRel, yRel, half, half, r);
                        if (d <= 0.0f) {
                            boolean isBorder = bA > 0.001f && (-d) <= borderW;
                            float sr = isBorder ? bR : fR;
                            float sg = isBorder ? bG : fG;
                            float sb = isBorder ? bB : fB;
                            float sa = isBorder ? bA : fA;
                            sumR += sr * sa;
                            sumG += sg * sa;
                            sumB += sb * sa;
                            sumA += sa;
                        }
                    }
                }
                float avgA = sumA * invTot;
                if (avgA > 0.0005f) {
                    int a = Math.round(Easing.clamp01(avgA) * 255.0f);
                    int ir = Math.round(Math.max(0.0f, Math.min(255.0f, (sumR * invTot) / avgA)));
                    int ig = Math.round(Math.max(0.0f, Math.min(255.0f, (sumG * invTot) / avgA)));
                    int ib = Math.round(Math.max(0.0f, Math.min(255.0f, (sumB * invTot) / avgA)));
                    img.setColorArgb(px, py, (a << 24) | (ir << 16) | (ig << 8) | ib);
                } else {
                    img.setColorArgb(px, py, 0);
                }
            }
        }

        Identifier id = VoidlessClient.id("matte/panel_" + (++texCounter));
        MinecraftClient.getInstance().getTextureManager().registerTexture(
            id, new LinearDynamicTexture(() -> id.toString(), img)
        );
        BoxAsset asset = new BoxAsset(id, size, cornerPx);
        BOX_CACHE.put(key, asset);
        return asset;
    }

    private static float roundedBoxSdf(float px, float py, float halfW, float halfH, float r) {
        float qx = Math.abs(px) - (halfW - r);
        float qy = Math.abs(py) - (halfH - r);
        return (float) Math.hypot(Math.max(qx, 0.0f), Math.max(qy, 0.0f)) + Math.min(Math.max(qx, qy), 0.0f) - r;
    }
}
