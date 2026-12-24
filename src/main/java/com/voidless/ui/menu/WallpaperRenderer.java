package com.voidless.ui.menu;

import com.voidless.VoidlessClient;
import com.voidless.ui.animation.Easing;
import com.voidless.ui.animation.SpringValue;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;

/**
 * Renders the smoothly blurred custom Apple wallpaper in cover (aspect-fill) mode
 * with a calm iOS 18 wake fade/zoom animation and gentle cursor parallax.
 */
public final class WallpaperRenderer {
    public static final Identifier WALLPAPER_BG_BLUR_TEXTURE = VoidlessClient.id("textures/gui/wallpaper_bg_blur.png");

    public static final int BG_BLUR_WIDTH = 1920;
    public static final int BG_BLUR_HEIGHT = 1080;

    private static final float ASPECT_RATIO = (float) BG_BLUR_WIDTH / (float) BG_BLUR_HEIGHT;
    private static final float PARALLAX_X_RANGE = 9.0f;
    private static final float PARALLAX_Y_RANGE = 6.0f;

    private final SpringValue parallaxX = new SpringValue(0.0f, 34.0f, 11.0f);
    private final SpringValue parallaxY = new SpringValue(0.0f, 34.0f, 11.0f);

    public void reset() {
        parallaxX.snap(0.0f);
        parallaxY.snap(0.0f);
    }

    public void render(
        DrawContext context,
        int screenWidth,
        int screenHeight,
        int mouseX,
        int mouseY,
        float dt,
        float elapsedSeconds
    ) {
        // Deep neutral iOS dark backdrop during initial fade-in
        context.fill(0, 0, screenWidth, screenHeight, 0xFF0A0B10);

        float normX = screenWidth > 0 ? ((mouseX / (float) screenWidth) - 0.5f) * 2.0f : 0.0f;
        float normY = screenHeight > 0 ? ((mouseY / (float) screenHeight) - 0.5f) * 2.0f : 0.0f;
        normX = Math.max(-1.0f, Math.min(1.0f, normX));
        normY = Math.max(-1.0f, Math.min(1.0f, normY));

        parallaxX.setTarget(-normX * PARALLAX_X_RANGE);
        parallaxY.setTarget(-normY * PARALLAX_Y_RANGE);
        parallaxX.update(dt);
        parallaxY.update(dt);

        // Smooth iOS 18 wake settle (1.095x -> 1.035x) + gentle ambient breathing
        float zoomProg = Easing.easeOutQuart(Easing.segment(elapsedSeconds, 0.0f, 0.90f));
        float breath = (float) Math.sin(elapsedSeconds * 0.30f) * 0.003f;
        float scale = Easing.lerp(1.095f, 1.035f, zoomProg) + breath;

        float screenAspect = screenWidth / (float) Math.max(1, screenHeight);
        float baseW;
        float baseH;
        if (screenAspect > ASPECT_RATIO) {
            baseW = screenWidth;
            baseH = screenWidth / ASPECT_RATIO;
        } else {
            baseH = screenHeight;
            baseW = screenHeight * ASPECT_RATIO;
        }

        float drawW = baseW * scale;
        float drawH = baseH * scale;
        float driftX = (float) Math.sin(elapsedSeconds * 0.22f) * 2.0f;
        float driftY = (float) Math.cos(elapsedSeconds * 0.17f) * 1.4f;

        float drawX = (screenWidth - drawW) * 0.5f + parallaxX.get() + driftX;
        float drawY = (screenHeight - drawH) * 0.5f + parallaxY.get() + driftY;

        int ix = Math.round(drawX);
        int iy = Math.round(drawY);
        int iw = Math.round(drawW);
        int ih = Math.round(drawH);

        context.drawTexture(
            RenderPipelines.GUI_TEXTURED,
            WALLPAPER_BG_BLUR_TEXTURE,
            ix,
            iy,
            0.0f,
            0.0f,
            iw,
            ih,
            BG_BLUR_WIDTH,
            BG_BLUR_HEIGHT,
            BG_BLUR_WIDTH,
            BG_BLUR_HEIGHT,
            0xFFFFFFFF
        );

        // Subtle iOS 18 Lock Screen contrast veil so date, clock, and buttons stay legible everywhere
        context.fill(0, 0, screenWidth, screenHeight, Easing.withAlpha(0x060812, 0.14f));

        int topScrimH = Math.max(48, (int) (screenHeight * 0.32f));
        context.fillGradient(0, 0, screenWidth, topScrimH, Easing.withAlpha(0x050710, 0.24f), 0x00050710);

        int bottomScrimH = Math.max(48, (int) (screenHeight * 0.24f));
        context.fillGradient(0, screenHeight - bottomScrimH, screenWidth, screenHeight, 0x00050710, Easing.withAlpha(0x050710, 0.26f));
    }
}
