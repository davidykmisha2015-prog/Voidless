package com.voidless.ui.ios;

import com.voidless.VoidlessClient;
import com.voidless.ui.animation.Easing;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.util.Identifier;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Resolution-independent iOS 18 frosted UI renderer (.ultraThinMaterialDark).
 *
 * Provides 16x MSAA (4x4 stratified) + hardware GL_LINEAR vector rendering for:
 * - Frosted circular Lock Screen buttons
 * - 9-slice arbitrary-size frosted rounded rectangles (windows, cards, HUD pills, search bars)
 * - Authentic Apple iOS 18 animated toggle switches and sliders
 */
public final class IosMaterialRenderer {
    public static final int SHADOW_PAD = 10;
    private static final int MAX_CACHE_ENTRIES = 96;

    private record CircleKey(int diameter, int physSize, boolean highlightOverlay) {}
    private record SliceKey(int radius, int scaleBucket, int fillArgb, int borderArgb, boolean withShadow) {}
    private record SliceAsset(Identifier id, int physSize, int cornerPhys, int padPhys) {}

    private static final Map<CircleKey, Identifier> CIRCLE_CACHE = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<CircleKey, Identifier> eldest) {
            return size() > MAX_CACHE_ENTRIES;
        }
    };

    private static final Map<SliceKey, SliceAsset> SLICE_CACHE = new LinkedHashMap<>(24, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<SliceKey, SliceAsset> eldest) {
            return size() > MAX_CACHE_ENTRIES;
        }
    };

    private static int textureCounter = 0;

    private IosMaterialRenderer() {}

    // -------------------------------------------------------------------------
    // 1. iOS 18 Frosted Circular Button (Main Menu & Welcome Screen)
    // -------------------------------------------------------------------------

    public static void drawFrostedCircle(
        DrawContext context,
        int x,
        int y,
        int diameter,
        float alpha,
        float hoverAmount,
        float pressAmount
    ) {
        if (alpha <= 0.005f || diameter <= 2) {
            return;
        }

        double dpiScale = Math.max(1.0, MinecraftClient.getInstance().getWindow().getScaleFactor());
        int logicalSize = diameter + SHADOW_PAD * 2;
        int physSize = Math.max(64, Math.min(512, (int) Math.round(logicalSize * dpiScale)));

        Identifier baseShell = getOrCreateCircleTexture(diameter, physSize, false);
        context.drawTexture(
            RenderPipelines.GUI_TEXTURED,
            baseShell,
            x - SHADOW_PAD,
            y - SHADOW_PAD,
            0.0f,
            0.0f,
            logicalSize,
            logicalSize,
            physSize,
            physSize,
            physSize,
            physSize,
            Easing.withAlpha(0xFFFFFF, alpha)
        );

        float highlightAlpha = alpha * Math.max(0.0f, hoverAmount * 0.18f - pressAmount * 0.09f);
        if (highlightAlpha > 0.004f) {
            Identifier highlightTex = getOrCreateCircleTexture(diameter, physSize, true);
            context.drawTexture(
                RenderPipelines.GUI_TEXTURED,
                highlightTex,
                x - SHADOW_PAD,
                y - SHADOW_PAD,
                0.0f,
                0.0f,
                logicalSize,
                logicalSize,
                physSize,
                physSize,
                physSize,
                physSize,
                Easing.withAlpha(0xFFFFFF, highlightAlpha)
            );
        }
    }

    // -------------------------------------------------------------------------
    // 2. Arbitrary-Size 16x MSAA + GL_LINEAR Vector Rounded Rectangle (9-Slice)
    // -------------------------------------------------------------------------

    public static void drawRoundedRect(
        DrawContext context,
        int x,
        int y,
        int width,
        int height,
        int radius,
        int fillArgb,
        int borderArgb,
        boolean withShadow,
        float alphaMultiplier
    ) {
        if (alphaMultiplier <= 0.005f || width <= 1 || height <= 1) {
            return;
        }

        int r = Math.max(2, Math.min(radius, Math.min(width, height) / 2));
        int scaleBucket = Math.max(2, Math.min(4, (int) Math.round(MinecraftClient.getInstance().getWindow().getScaleFactor())));
        SliceAsset asset = getOrCreateNineSlice(r, scaleBucket, fillArgb, borderArgb, withShadow);

        int pad = withShadow ? 8 : 0;
        int totalX = x - pad;
        int totalY = y - pad;
        int totalW = width + pad * 2;
        int totalH = height + pad * 2;
        int c = r + pad;

        int midW = Math.max(0, totalW - c * 2);
        int midH = Math.max(0, totalH - c * 2);
        int cPhys = asset.cornerPhys();
        int mPhys = asset.physSize() - cPhys * 2;
        int s = asset.physSize();
        int tint = Easing.withAlpha(0xFFFFFF, alphaMultiplier);

        // Top row (TL, T, TR)
        blitSlice(context, asset.id(), totalX, totalY, c, c, 0, 0, cPhys, cPhys, s, tint);
        if (midW > 0) {
            blitSlice(context, asset.id(), totalX + c, totalY, midW, c, cPhys, 0, mPhys, cPhys, s, tint);
        }
        blitSlice(context, asset.id(), totalX + c + midW, totalY, c, c, cPhys + mPhys, 0, cPhys, cPhys, s, tint);

        // Middle row (L, Center, R)
        if (midH > 0) {
            blitSlice(context, asset.id(), totalX, totalY + c, c, midH, 0, cPhys, cPhys, mPhys, s, tint);
            if (midW > 0) {
                blitSlice(context, asset.id(), totalX + c, totalY + c, midW, midH, cPhys, cPhys, mPhys, mPhys, s, tint);
            }
            blitSlice(context, asset.id(), totalX + c + midW, totalY + c, c, midH, cPhys + mPhys, cPhys, cPhys, mPhys, s, tint);
        }

        // Bottom row (BL, B, BR)
        int botY = totalY + c + midH;
        blitSlice(context, asset.id(), totalX, botY, c, c, 0, cPhys + mPhys, cPhys, cPhys, s, tint);
        if (midW > 0) {
            blitSlice(context, asset.id(), totalX + c, botY, midW, c, cPhys, cPhys + mPhys, mPhys, cPhys, s, tint);
        }
        blitSlice(context, asset.id(), totalX + c + midW, botY, c, c, cPhys + mPhys, cPhys + mPhys, cPhys, cPhys, s, tint);
    }

    /**
     * Draws an authentic Apple iOS 18 pill toggle switch (32x18) with spring-animated thumb.
     */
    public static void drawIosToggle(
        DrawContext context,
        int x,
        int y,
        float onProgress,
        float alpha
    ) {
        int w = 32;
        int h = 18;
        int r = h / 2;
        float t = Easing.clamp01(onProgress);

        // Smoothly interpolate track from iOS dark grey (#424552) to iOS Green (#30D158)
        int tr = Math.round(Easing.lerp(66, 48, t));
        int tg = Math.round(Easing.lerp(69, 209, t));
        int tb = Math.round(Easing.lerp(82, 88, t));
        int trackColor = (0xE8 << 24) | (tr << 16) | (tg << 8) | tb;
        int trackBorder = 0x1AFFFFFF;

        drawRoundedRect(context, x, y, w, h, r, trackColor, trackBorder, false, alpha);

        // Crisp elevated white circular thumb
        int knobSize = 14;
        float knobX = x + 2.0f + t * (w - knobSize - 4.0f);
        int knobY = y + 2;
        drawRoundedRect(
            context,
            Math.round(knobX),
            knobY,
            knobSize,
            knobSize,
            knobSize / 2,
            0xFFFFFFFF,
            0x20000000,
            false,
            alpha
        );
    }

    /**
     * Draws a sleek iOS 18 horizontal pill slider with iOS Blue active fill and crisp knob.
     */
    public static void drawIosSlider(
        DrawContext context,
        int x,
        int y,
        int width,
        float value,
        float alpha
    ) {
        int trackH = 6;
        int trackY = y + 5;
        float t = Easing.clamp01(value);

        // Background track
        drawRoundedRect(context, x, trackY, width, trackH, 3, 0x70484C5A, 0x16FFFFFF, false, alpha);

        // Active iOS Blue fill
        int activeW = Math.max(6, Math.round(width * t));
        drawRoundedRect(context, x, trackY, activeW, trackH, 3, 0xFF0A84FF, 0x00000000, false, alpha);

        // Crisp white circular thumb
        int knob = 14;
        int kx = Math.round(x + t * (width - knob));
        drawRoundedRect(context, kx, y + 1, knob, knob, knob / 2, 0xFFFFFFFF, 0x26000000, false, alpha);
    }

    private static void blitSlice(
        DrawContext context,
        Identifier id,
        int x,
        int y,
        int w,
        int h,
        int u,
        int v,
        int rw,
        int rh,
        int texSize,
        int color
    ) {
        if (w <= 0 || h <= 0) return;
        context.drawTexture(
            RenderPipelines.GUI_TEXTURED,
            id,
            x,
            y,
            (float) u,
            (float) v,
            w,
            h,
            rw,
            rh,
            texSize,
            texSize,
            color
        );
    }

    // -------------------------------------------------------------------------
    // Cached 16x MSAA SDF Generators
    // -------------------------------------------------------------------------

    private static SliceAsset getOrCreateNineSlice(int radius, int scale, int fillArgb, int borderArgb, boolean withShadow) {
        SliceKey key = new SliceKey(radius, scale, fillArgb, borderArgb, withShadow);
        SliceAsset existing = SLICE_CACHE.get(key);
        if (existing != null) {
            return existing;
        }

        int pad = withShadow ? 8 : 0;
        int logicalMid = 4;
        int logicalBox = radius * 2 + logicalMid;
        int logicalTotal = logicalBox + pad * 2;
        int imgSize = logicalTotal * scale;
        int cornerPhys = (radius + pad) * scale;
        int padPhys = pad * scale;

        NativeImage img = new NativeImage(imgSize, imgSize, true);

        float center = imgSize * 0.5f;
        float halfBox = (logicalBox * 0.5f) * scale;
        float rPx = radius * scale;
        float borderW = Math.max(1.0f, 0.85f * scale);

        float fA = ((fillArgb >>> 24) & 0xFF) / 255.0f;
        float fR = (fillArgb >>> 16) & 0xFF;
        float fG = (fillArgb >>> 8) & 0xFF;
        float fB = fillArgb & 0xFF;

        float bA = ((borderArgb >>> 24) & 0xFF) / 255.0f;
        float bR = (borderArgb >>> 16) & 0xFF;
        float bG = (borderArgb >>> 8) & 0xFF;
        float bB = borderArgb & 0xFF;

        final int msaa = 4;
        final float invMsaa = 1.0f / msaa;
        final float invTotal = 1.0f / (msaa * msaa);

        for (int py = 0; py < imgSize; py++) {
            for (int px = 0; px < imgSize; px++) {
                float sumR = 0.0f, sumG = 0.0f, sumB = 0.0f, sumA = 0.0f;

                for (int sy = 0; sy < msaa; sy++) {
                    float yRel = (py + (sy + 0.5f) * invMsaa) - center;
                    for (int sx = 0; sx < msaa; sx++) {
                        float xRel = (px + (sx + 0.5f) * invMsaa) - center;
                        float d = roundedBoxSdf(xRel, yRel, halfBox, halfBox, rPx);

                        if (d <= 0.0f) {
                            float sr = fR, sg = fG, sb = fB, sa = fA;
                            if (bA > 0.001f && -d < borderW) {
                                // Composite crisp uniform hairline border over fill
                                float bFactor = bA * (1.0f - (-d) / borderW * 0.35f);
                                float outA = bFactor + sa * (1.0f - bFactor);
                                if (outA > 0.0001f) {
                                    sr = (bR * bFactor + sr * sa * (1.0f - bFactor)) / outA;
                                    sg = (bG * bFactor + sg * sa * (1.0f - bFactor)) / outA;
                                    sb = (bB * bFactor + sb * sa * (1.0f - bFactor)) / outA;
                                    sa = outA;
                                }
                            }
                            sumR += sr * sa;
                            sumG += sg * sa;
                            sumB += sb * sa;
                            sumA += sa;
                        } else if (withShadow && padPhys > 0) {
                            float sd = roundedBoxSdf(xRel, yRel - 1.6f * scale, halfBox, halfBox, rPx);
                            if (sd > 0.0f && sd < padPhys * 0.9f) {
                                float t = 1.0f - sd / (padPhys * 0.9f);
                                float a = t * t * t * 0.24f;
                                sumR += 4.0f * a;
                                sumG += 6.0f * a;
                                sumB += 12.0f * a;
                                sumA += a;
                            }
                        }
                    }
                }

                float avgA = sumA * invTotal;
                if (avgA > 0.0005f) {
                    int a = Math.round(Easing.clamp01(avgA) * 255.0f);
                    int ir = Math.round(Math.max(0.0f, Math.min(255.0f, (sumR * invTotal) / avgA)));
                    int ig = Math.round(Math.max(0.0f, Math.min(255.0f, (sumG * invTotal) / avgA)));
                    int ib = Math.round(Math.max(0.0f, Math.min(255.0f, (sumB * invTotal) / avgA)));
                    img.setColorArgb(px, py, (a << 24) | (ir << 16) | (ig << 8) | ib);
                } else {
                    img.setColorArgb(px, py, 0);
                }
            }
        }

        Identifier id = VoidlessClient.id("vector/ios18_slice_" + (++textureCounter));
        MinecraftClient.getInstance().getTextureManager().registerTexture(
            id,
            new LinearDynamicTexture(() -> id.toString(), img)
        );
        SliceAsset asset = new SliceAsset(id, imgSize, cornerPhys, padPhys);
        SLICE_CACHE.put(key, asset);
        return asset;
    }

    private static Identifier getOrCreateCircleTexture(int diameter, int imgSize, boolean highlightOverlay) {
        CircleKey key = new CircleKey(diameter, imgSize, highlightOverlay);
        Identifier existing = CIRCLE_CACHE.get(key);
        if (existing != null) {
            return existing;
        }

        NativeImage img = new NativeImage(imgSize, imgSize, true);

        int logicalSize = diameter + SHADOW_PAD * 2;
        float scale = imgSize / (float) logicalSize;
        float center = imgSize * 0.5f;
        float radius = diameter * 0.5f * scale;
        float padPx = SHADOW_PAD * scale;
        float borderWidth = Math.max(1.0f, 0.85f * scale);

        final int msaa = 4;
        final float invMsaa = 1.0f / msaa;
        final float invTotal = 1.0f / (msaa * msaa);

        for (int py = 0; py < imgSize; py++) {
            for (int px = 0; px < imgSize; px++) {
                if (highlightOverlay) {
                    float cov = 0.0f;
                    for (int sy = 0; sy < msaa; sy++) {
                        float yRel = (py + (sy + 0.5f) * invMsaa) - center;
                        for (int sx = 0; sx < msaa; sx++) {
                            float xRel = (px + (sx + 0.5f) * invMsaa) - center;
                            if (xRel * xRel + yRel * yRel <= radius * radius) {
                                cov += 1.0f;
                            }
                        }
                    }
                    int a = Math.round(Easing.clamp01(cov * invTotal) * 255.0f);
                    img.setColorArgb(px, py, (a << 24) | 0xFFFFFF);
                    continue;
                }

                float sumR = 0.0f, sumG = 0.0f, sumB = 0.0f, sumA = 0.0f;
                for (int sy = 0; sy < msaa; sy++) {
                    float yRel = (py + (sy + 0.5f) * invMsaa) - center;
                    for (int sx = 0; sx < msaa; sx++) {
                        float xRel = (px + (sx + 0.5f) * invMsaa) - center;
                        float d = (float) Math.hypot(xRel, yRel) - radius;

                        if (d <= 0.0f) {
                            float edgeDist = -d;
                            float borderMix = edgeDist < borderWidth ? 1.0f : 0.0f;

                            // Consistent dark matte Voidless circle (#181B22 fill, crisp #2D3342 border, 88% opaque)
                            float r = Easing.lerp(24.0f, 52.0f, borderMix);
                            float g = Easing.lerp(27.0f, 59.0f, borderMix);
                            float b = Easing.lerp(34.0f, 75.0f, borderMix);
                            float a = Easing.lerp(0.88f, 0.96f, borderMix);

                            sumR += r * a;
                            sumG += g * a;
                            sumB += b * a;
                            sumA += a;
                        } else {
                            float shadowDist = (float) Math.hypot(xRel, yRel - 1.8f * scale) - radius;
                            if (shadowDist > 0.0f && shadowDist < padPx * 0.85f) {
                                float t = 1.0f - shadowDist / (padPx * 0.85f);
                                float a = t * t * t * 0.22f;
                                sumR += 6.0f * a;
                                sumG += 8.0f * a;
                                sumB += 14.0f * a;
                                sumA += a;
                            }
                        }
                    }
                }

                float avgA = sumA * invTotal;
                if (avgA > 0.0005f) {
                    int a = Math.round(Easing.clamp01(avgA) * 255.0f);
                    int ir = Math.round(Math.max(0.0f, Math.min(255.0f, (sumR * invTotal) / avgA)));
                    int ig = Math.round(Math.max(0.0f, Math.min(255.0f, (sumG * invTotal) / avgA)));
                    int ib = Math.round(Math.max(0.0f, Math.min(255.0f, (sumB * invTotal) / avgA)));
                    img.setColorArgb(px, py, (a << 24) | (ir << 16) | (ig << 8) | ib);
                } else {
                    img.setColorArgb(px, py, 0);
                }
            }
        }

        Identifier id = VoidlessClient.id("vector/ios18_circle_" + imgSize + "_" + (++textureCounter));
        MinecraftClient.getInstance().getTextureManager().registerTexture(
            id,
            new LinearDynamicTexture(() -> id.toString(), img)
        );
        CIRCLE_CACHE.put(key, id);
        return id;
    }

    private static float roundedBoxSdf(float px, float py, float halfW, float halfH, float r) {
        float qx = Math.abs(px) - (halfW - r);
        float qy = Math.abs(py) - (halfH - r);
        return (float) Math.hypot(Math.max(qx, 0.0f), Math.max(qy, 0.0f)) + Math.min(Math.max(qx, qy), 0.0f) - r;
    }
}
