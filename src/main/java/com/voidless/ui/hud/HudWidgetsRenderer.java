package com.voidless.ui.hud;

import com.voidless.feature.ArmorHudFeature;
import com.voidless.feature.BindMarkFeature;
import com.voidless.feature.CpsHudFeature;
import com.voidless.feature.FpsHudFeature;
import com.voidless.feature.KeystrokesFeature;
import com.voidless.feature.ModernUiFeature;
import com.voidless.feature.PingHudFeature;
import com.voidless.feature.PotionHudFeature;
import com.voidless.ui.animation.Easing;
import com.voidless.ui.font.SmoothFontRenderer;
import com.voidless.ui.matte.MatteUiRenderer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Renders Voidless HUD widgets (FPS, CPS, Ping, Keystrokes, Armor HUD) and hotbar BindMarks
 * using vanilla Minecraft font by default (or optional SmoothFontRenderer Modern Font)
 * and dark matte panels with customizable background opacity (50% by default).
 */
public final class HudWidgetsRenderer {
    private static final int PANEL_RGB       = 0x111318;
    private static final int BORDER_RGB      = 0x262B36;
    private static final int DURABILITY_HIGH = 0xFFEEF2F7;
    private static final int DURABILITY_MID  = 0xFFE2B449;
    private static final int DURABILITY_LOW  = 0xFFD9434F;

    private static final EquipmentSlot[] ARMOR_SLOTS = {
        EquipmentSlot.HEAD,
        EquipmentSlot.CHEST,
        EquipmentSlot.LEGS,
        EquipmentSlot.FEET
    };

    private static List<ItemStack> previewArmor;
    private static List<StatusEffectInstance> previewPotions;

    // Smooth press-fade states for Keystrokes (W, A, S, D, LMB, RMB, SPACE)
    private static final float[] KEY_PRESS_ANIM = new float[7];
    private static long lastKeystrokeNanos = System.nanoTime();

    public record Bounds(int x, int y, int width, int height) {
        public boolean contains(double mx, double my) {
            return mx >= x && mx <= x + width && my >= y && my <= y + height;
        }
    }

    private HudWidgetsRenderer() {}

    public static void renderLive(DrawContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null || client.options.hudHidden) {
            return;
        }
        if (client.currentScreen instanceof HudEditorScreen) {
            return;
        }
        renderWidgets(context, client, false);

        // Render BindMark on vanilla hotbar when Modern UI hotbar is disabled
        if (BindMarkFeature.isEnabled() && !ModernUiFeature.isHotbarActive() && !client.player.isSpectator()) {
            renderVanillaBindMarks(context, client, client.player);
        }
    }

    public static void renderPreview(DrawContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        renderWidgets(context, client, true);
    }

    private static void renderWidgets(DrawContext context, MinecraftClient client, boolean previewMode) {
        double guiScale = Math.max(1.0, client.getWindow().getScaleFactor());
        int fbW = client.getWindow().getFramebufferWidth();
        int fbH = client.getWindow().getFramebufferHeight();

        if (FpsHudFeature.isEnabled()) {
            renderFpsWidget(context, client, fbW, fbH, guiScale);
        }
        if (CpsHudFeature.isEnabled()) {
            renderCpsWidget(context, client, fbW, fbH, guiScale);
        }
        if (PingHudFeature.isEnabled()) {
            renderPingWidget(context, client, fbW, fbH, guiScale);
        }
        if (KeystrokesFeature.isEnabled()) {
            renderKeystrokesWidget(context, client, fbW, fbH, guiScale);
        }
        if (ArmorHudFeature.isEnabled()) {
            renderArmorWidget(context, client, fbW, fbH, guiScale, previewMode);
        }
        if (PotionHudFeature.isEnabled()) {
            renderPotionWidget(context, client, fbW, fbH, guiScale, previewMode);
        }
    }

    // -------------------------------------------------------------------------
    // BINDMARK (HOTBAR KEY LABELS - MODERN UI & VANILLA HOTBAR)
    // -------------------------------------------------------------------------

    /**
     * Called inside ModernHudRenderer's 1:1 native pixel pass above hotbar items.
     */
    public static void renderModernBindMarks(
        DrawContext context,
        MinecraftClient client,
        PlayerEntity player,
        int barX, int barY,
        int slotSize,
        float u
    ) {
        if (!BindMarkFeature.isEnabled() || client.options == null || client.options.hotbarKeys == null) {
            return;
        }
        int selected = player.getInventory().getSelectedSlot();
        KeyBinding[] hotbarKeys = client.options.hotbarKeys;

        for (int i = 0; i < Math.min(9, hotbarKeys.length); i++) {
            String label = BindMarkFeature.formatHotbarKey(hotbarKeys[i], i);
            if (label.isEmpty()) continue;

            int sx = barX + i * slotSize + Math.max(2, Math.round(2.0f * u));
            int sy = barY + Math.max(2, Math.round(2.0f * u));
            boolean isSel = (i == selected) && BindMarkFeature.isHighlightSelected();
            int color = isSel ? MatteUiRenderer.accent() : 0xDCEEF2F7;
            drawBindMarkBadge(context, client.textRenderer, label, sx, sy, u, color);
        }

        if (BindMarkFeature.isShowOffhand() && !player.getOffHandStack().isEmpty()) {
            String offLabel = BindMarkFeature.formatHotbarKey(client.options.swapHandsKey, -1);
            if (!offLabel.isEmpty()) {
                int offGap = Math.round(4.0f * u);
                int offX = barX - offGap - slotSize;
                int sx = offX + Math.max(2, Math.round(2.0f * u));
                int sy = barY + Math.max(2, Math.round(2.0f * u));
                drawBindMarkBadge(context, client.textRenderer, offLabel, sx, sy, u, 0xDCEEF2F7);
            }
        }
    }

    private static void renderVanillaBindMarks(DrawContext context, MinecraftClient client, PlayerEntity player) {
        if (client.options == null || client.options.hotbarKeys == null) {
            return;
        }
        double guiScale = Math.max(1.0, client.getWindow().getScaleFactor());
        int fbW = client.getWindow().getFramebufferWidth();
        int fbH = client.getWindow().getFramebufferHeight();
        float invScale = 1.0f / (float) guiScale;
        float u = (float) guiScale;

        // Vanilla hotbar geometry: 182x22 GUI units centered at bottom, slots 20 GUI units apart starting at +3
        int barW = Math.round(182.0f * u);
        int barH = Math.round(22.0f * u);
        int barX = (fbW - barW) / 2;
        int barY = fbH - barH;
        int slotStep = Math.round(20.0f * u);
        int selected = player.getInventory().getSelectedSlot();
        KeyBinding[] hotbarKeys = client.options.hotbarKeys;

        context.getMatrices().pushMatrix();
        context.getMatrices().scale(invScale, invScale);

        for (int i = 0; i < Math.min(9, hotbarKeys.length); i++) {
            String label = BindMarkFeature.formatHotbarKey(hotbarKeys[i], i);
            if (label.isEmpty()) continue;

            int sx = barX + Math.round(3.0f * u) + i * slotStep + Math.max(1, Math.round(1.0f * u));
            int sy = barY + Math.round(3.0f * u);
            boolean isSel = (i == selected) && BindMarkFeature.isHighlightSelected();
            int color = isSel ? MatteUiRenderer.accent() : 0xDCEEF2F7;
            drawBindMarkBadge(context, client.textRenderer, label, sx, sy, u, color);
        }

        if (BindMarkFeature.isShowOffhand() && !player.getOffHandStack().isEmpty()) {
            String offLabel = BindMarkFeature.formatHotbarKey(client.options.swapHandsKey, -1);
            if (!offLabel.isEmpty()) {
                int offX = barX - Math.round(29.0f * u) + Math.round(4.0f * u);
                int offY = barY + Math.round(3.0f * u);
                drawBindMarkBadge(context, client.textRenderer, offLabel, offX, offY, u, 0xDCEEF2F7);
            }
        }

        context.getMatrices().popMatrix();
    }

    private static void drawBindMarkBadge(
        DrawContext context,
        TextRenderer tr,
        String label,
        int x, int y,
        float u,
        int color
    ) {
        if (BindMarkFeature.isModernFont()) {
            float px = Math.max(9.0f, 6.4f * u);
            float cy = y + px * 0.42f;
            SmoothFontRenderer.drawNative(context, SmoothFontRenderer.Weight.SEMIBOLD, label, x + 1.0f, cy + 1.0f, px, 0xBB000000);
            SmoothFontRenderer.drawNative(context, SmoothFontRenderer.Weight.SEMIBOLD, label, x, cy, px, color);
        } else {
            float scale = 0.56f * u;
            context.getMatrices().pushMatrix();
            context.getMatrices().translate(x, y);
            context.getMatrices().scale(scale, scale);
            context.drawText(tr, label, 0, 0, color, true);
            context.getMatrices().popMatrix();
        }
    }

    // -------------------------------------------------------------------------
    // KEYSTROKES WIDGET
    // -------------------------------------------------------------------------

    public static Bounds computeKeystrokesBounds(int fbW, int fbH, double guiScale) {
        float u = (float) guiScale * KeystrokesFeature.getScale();
        int keySize = Math.round(22.0f * u);
        int gap = Math.max(2, Math.round(2.5f * u));
        int mouseH = Math.round(18.0f * u);
        int spaceH = Math.round(13.0f * u);

        int w = keySize * 3 + gap * 2;
        int h = keySize * 2 + gap;
        if (KeystrokesFeature.isShowMouse()) {
            h += gap + mouseH;
        }
        if (KeystrokesFeature.isShowSpace()) {
            h += gap + spaceH;
        }

        int maxX = Math.max(0, fbW - w);
        int maxY = Math.max(0, fbH - h);
        int x = Math.round(Easing.clamp01(KeystrokesFeature.getPosX()) * maxX);
        int y = Math.round(Easing.clamp01(KeystrokesFeature.getPosY()) * maxY);
        return new Bounds(x, y, w, h);
    }

    private static void renderKeystrokesWidget(DrawContext context, MinecraftClient client, int fbW, int fbH, double guiScale) {
        long now = System.nanoTime();
        float dt = Math.min(0.05f, Math.max(0.0005f, (now - lastKeystrokeNanos) / 1_000_000_000.0f));
        lastKeystrokeNanos = now;

        boolean[] pressed = {
            client.options.forwardKey.isPressed(),
            client.options.leftKey.isPressed(),
            client.options.backKey.isPressed(),
            client.options.rightKey.isPressed(),
            client.options.attackKey.isPressed(),
            client.options.useKey.isPressed(),
            client.options.jumpKey.isPressed()
        };
        float speed = 14.0f;
        for (int i = 0; i < KEY_PRESS_ANIM.length; i++) {
            float target = pressed[i] ? 1.0f : 0.0f;
            KEY_PRESS_ANIM[i] += (target - KEY_PRESS_ANIM[i]) * Math.min(1.0f, dt * speed);
            if (Math.abs(target - KEY_PRESS_ANIM[i]) < 0.01f) {
                KEY_PRESS_ANIM[i] = target;
            }
        }

        Bounds b = computeKeystrokesBounds(fbW, fbH, guiScale);
        float invScale = 1.0f / (float) guiScale;
        float u = (float) guiScale * KeystrokesFeature.getScale();
        float opacity = KeystrokesFeature.getBackgroundOpacity();
        boolean modern = KeystrokesFeature.isModernFont();
        TextRenderer tr = client.textRenderer;

        int keySize = Math.round(22.0f * u);
        int gap = Math.max(2, Math.round(2.5f * u));
        int rad = Math.max(3, Math.round(3.2f * u));

        String wLbl = safeKeyChar(client.options.forwardKey, "W");
        String aLbl = safeKeyChar(client.options.leftKey, "A");
        String sLbl = safeKeyChar(client.options.backKey, "S");
        String dLbl = safeKeyChar(client.options.rightKey, "D");

        context.getMatrices().pushMatrix();
        context.getMatrices().scale(invScale, invScale);

        // Row 1: W
        drawKeyCap(context, tr, b.x() + keySize + gap, b.y(), keySize, keySize, rad, wLbl, null, KEY_PRESS_ANIM[0], opacity, modern, u);

        // Row 2: A, S, D
        int row2Y = b.y() + keySize + gap;
        drawKeyCap(context, tr, b.x(), row2Y, keySize, keySize, rad, aLbl, null, KEY_PRESS_ANIM[1], opacity, modern, u);
        drawKeyCap(context, tr, b.x() + keySize + gap, row2Y, keySize, keySize, rad, sLbl, null, KEY_PRESS_ANIM[2], opacity, modern, u);
        drawKeyCap(context, tr, b.x() + (keySize + gap) * 2, row2Y, keySize, keySize, rad, dLbl, null, KEY_PRESS_ANIM[3], opacity, modern, u);

        int nextY = row2Y + keySize + gap;

        // Row 3: LMB / RMB (with optional live CPS)
        if (KeystrokesFeature.isShowMouse()) {
            int mouseH = Math.round(18.0f * u);
            int halfW = (b.width() - gap) / 2;
            String lSub = KeystrokesFeature.isShowCps() ? (CpsHudFeature.getLeftCps() + " CPS") : null;
            String rSub = KeystrokesFeature.isShowCps() ? (CpsHudFeature.getRightCps() + " CPS") : null;
            drawKeyCap(context, tr, b.x(), nextY, halfW, mouseH, rad, "LMB", lSub, KEY_PRESS_ANIM[4], opacity, modern, u);
            drawKeyCap(context, tr, b.x() + b.width() - halfW, nextY, halfW, mouseH, rad, "RMB", rSub, KEY_PRESS_ANIM[5], opacity, modern, u);
            nextY += mouseH + gap;
        }

        // Row 4: Space Bar
        if (KeystrokesFeature.isShowSpace()) {
            int spaceH = Math.round(13.0f * u);
            drawSpaceCap(context, b.x(), nextY, b.width(), spaceH, rad, KEY_PRESS_ANIM[6], opacity, u);
        }

        context.getMatrices().popMatrix();
    }

    private static void drawKeyCap(
        DrawContext context, TextRenderer tr,
        int x, int y, int w, int h, int rad,
        String mainLabel, String subLabel,
        float press, float baseOpacity, boolean modern, float u
    ) {
        int accent = MatteUiRenderer.accent();
        int fill = blendKeyFill(baseOpacity, press, accent);
        int border = blendColor(Easing.withAlpha(BORDER_RGB, Math.max(0.25f, baseOpacity)), accent, press);
        int textColor = press > 0.55f ? MatteUiRenderer.accentContrastText() : MatteUiRenderer.TEXT_PRIMARY;
        int subColor = press > 0.55f ? Easing.withAlpha(MatteUiRenderer.accentContrastText(), 0.78f) : MatteUiRenderer.TEXT_SECONDARY;

        MatteUiRenderer.drawPanel(context, x, y, w, h, rad, fill, border, 1.0f);

        float cx = x + w * 0.5f;
        boolean hasSub = subLabel != null && !subLabel.isEmpty();
        float mainY = hasSub ? (y + h * 0.36f) : (y + h * 0.5f);

        if (modern) {
            float mainPx = Math.max(10.0f, (hasSub ? 7.6f : 9.4f) * u);
            SmoothFontRenderer.drawNativeCentered(context, SmoothFontRenderer.Weight.SEMIBOLD, mainLabel, cx, mainY, mainPx, textColor);
            if (hasSub) {
                float subPx = Math.max(8.5f, 5.8f * u);
                SmoothFontRenderer.drawNativeCentered(context, SmoothFontRenderer.Weight.MONO, subLabel, cx, y + h * 0.72f, subPx, subColor);
            }
        } else {
            float mainScale = (hasSub ? 0.72f : 0.90f) * u;
            float mw = tr.getWidth(mainLabel) * mainScale;
            drawMcText(context, tr, mainLabel, cx - mw * 0.5f, mainY, mainScale, textColor);
            if (hasSub) {
                float subScale = 0.52f * u;
                float sw = tr.getWidth(subLabel) * subScale;
                drawMcText(context, tr, subLabel, cx - sw * 0.5f, y + h * 0.73f, subScale, subColor);
            }
        }
    }

    private static void drawSpaceCap(
        DrawContext context,
        int x, int y, int w, int h, int rad,
        float press, float baseOpacity, float u
    ) {
        int accent = MatteUiRenderer.accent();
        int fill = blendKeyFill(baseOpacity, press, accent);
        int border = blendColor(Easing.withAlpha(BORDER_RGB, Math.max(0.25f, baseOpacity)), accent, press);
        int barCol = press > 0.55f ? MatteUiRenderer.accentContrastText() : MatteUiRenderer.TEXT_PRIMARY;

        MatteUiRenderer.drawPanel(context, x, y, w, h, rad, fill, border, 1.0f);

        int barW = Math.round(w * 0.44f);
        int barH = Math.max(2, Math.round(1.6f * u));
        int bx = x + (w - barW) / 2;
        int by = y + (h - barH) / 2;
        context.fill(bx, by, bx + barW, by + barH, barCol);
    }

    private static int blendKeyFill(float baseOpacity, float press, int accent) {
        float a = Easing.lerp(baseOpacity, Math.max(0.84f, baseOpacity), press);
        int br = (PANEL_RGB >> 16) & 0xFF;
        int bg = (PANEL_RGB >> 8) & 0xFF;
        int bb = PANEL_RGB & 0xFF;
        int ar = (accent >> 16) & 0xFF;
        int ag = (accent >> 8) & 0xFF;
        int ab = accent & 0xFF;
        int r = Math.round(Easing.lerp(br, ar, press));
        int g = Math.round(Easing.lerp(bg, ag, press));
        int b = Math.round(Easing.lerp(bb, ab, press));
        int ai = Math.round(Easing.clamp01(a) * 255.0f);
        return (ai << 24) | (r << 16) | (g << 8) | b;
    }

    private static int blendColor(int c1, int c2, float t) {
        float k = Easing.clamp01(t);
        int a = Math.round(Easing.lerp((c1 >>> 24) & 0xFF, (c2 >>> 24) & 0xFF, k));
        int r = Math.round(Easing.lerp((c1 >> 16) & 0xFF, (c2 >> 16) & 0xFF, k));
        int g = Math.round(Easing.lerp((c1 >> 8) & 0xFF, (c2 >> 8) & 0xFF, k));
        int b = Math.round(Easing.lerp(c1 & 0xFF, c2 & 0xFF, k));
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static String safeKeyChar(KeyBinding kb, String fallback) {
        if (kb == null) return fallback;
        String compact = BindMarkFeature.formatCompactKey(kb.getBoundKeyTranslationKey());
        return compact.isEmpty() ? fallback : compact;
    }

    // -------------------------------------------------------------------------
    // SHARED COMPACT TEXT PILL HELPER (FPS, CPS, Ping)
    // -------------------------------------------------------------------------

    private static Bounds computePillBounds(
        TextRenderer tr,
        int fbW, int fbH, double guiScale,
        float widgetScale, boolean modern,
        String valueStr, String minSampleStr,
        String suffixLabel, boolean showIndicator,
        float normX, float normY
    ) {
        float u = (float) guiScale * widgetScale;
        float numPx = Math.max(12.0f, 10.5f * u);
        float labelPx = Math.max(10.0f, 8.6f * u);

        float valW;
        float labelW = 0.0f;
        float lineH;
        if (modern) {
            float sampleW = SmoothFontRenderer.measureWidthNative(SmoothFontRenderer.Weight.MONO, minSampleStr, numPx);
            float actualW = SmoothFontRenderer.measureWidthNative(SmoothFontRenderer.Weight.MONO, valueStr, numPx);
            valW = Math.max(sampleW, actualW);
            if (suffixLabel != null && !suffixLabel.isEmpty()) {
                labelW = SmoothFontRenderer.measureWidthNative(SmoothFontRenderer.Weight.SEMIBOLD, suffixLabel, labelPx);
            }
            lineH = numPx;
        } else {
            float sampleW = tr.getWidth(minSampleStr) * u;
            float actualW = tr.getWidth(valueStr) * u;
            valW = Math.max(sampleW, actualW);
            if (suffixLabel != null && !suffixLabel.isEmpty()) {
                labelW = tr.getWidth(suffixLabel) * u;
            }
            lineH = 7.0f * u;
        }

        float padX = Math.round(6.5f * u);
        float padY = Math.round(4.0f * u);

        float contentW = valW;
        if (showIndicator) {
            int dotSize = Math.max(3, Math.round(2.5f * u));
            contentW += dotSize + Math.round(4.5f * u);
        }
        if (labelW > 0.0f) {
            contentW += Math.round(3.5f * u) + labelW;
        }

        int w = Math.max(24, Math.round(contentW + padX * 2.0f));
        int h = Math.max(16, Math.round(lineH + padY * 2.0f));

        int maxX = Math.max(0, fbW - w);
        int maxY = Math.max(0, fbH - h);
        int x = Math.round(Easing.clamp01(normX) * maxX);
        int y = Math.round(Easing.clamp01(normY) * maxY);
        return new Bounds(x, y, w, h);
    }

    private static void renderPillWidget(
        DrawContext context, TextRenderer tr,
        Bounds b, double guiScale, float widgetScale,
        boolean modern, boolean showBg, float opacity,
        boolean showIndicator, int dotColor,
        String valueStr, String suffixLabel
    ) {
        float invScale = 1.0f / (float) guiScale;
        float u = (float) guiScale * widgetScale;
        boolean drawBg = showBg && opacity > 0.01f;
        boolean lowBg = !drawBg || opacity < 0.35f;

        context.getMatrices().pushMatrix();
        context.getMatrices().scale(invScale, invScale);

        if (drawBg) {
            int rad = Math.max(3, Math.round(3.5f * u));
            MatteUiRenderer.drawPanel(
                context, b.x(), b.y(), b.width(), b.height(), rad,
                Easing.withAlpha(PANEL_RGB, opacity),
                Easing.withAlpha(BORDER_RGB, opacity),
                1.0f
            );
        }

        float cursorX = b.x() + Math.round(6.5f * u);
        if (showIndicator) {
            int dotSize = Math.max(3, Math.round(2.5f * u));
            int dotX = Math.round(cursorX);
            int dotY = b.y() + (b.height() - dotSize) / 2;
            MatteUiRenderer.drawPanel(context, dotX, dotY, dotSize, dotSize, Math.max(1, dotSize / 2), dotColor, 0x00000000, 1.0f);
            cursorX += dotSize + Math.round(4.5f * u);
        }

        float centerY = b.y() + b.height() * 0.5f;
        boolean hasSuffix = suffixLabel != null && !suffixLabel.isEmpty();

        if (modern) {
            float numPx = Math.max(12.0f, 10.5f * u);
            float labelPx = Math.max(10.0f, 8.6f * u);
            if (lowBg) {
                SmoothFontRenderer.drawNative(context, SmoothFontRenderer.Weight.MONO, valueStr, cursorX + 1.0f, centerY + 1.0f, numPx, 0x99000000);
            }
            SmoothFontRenderer.drawNative(context, SmoothFontRenderer.Weight.MONO, valueStr, cursorX, centerY, numPx, MatteUiRenderer.TEXT_PRIMARY);

            if (hasSuffix) {
                float valW = SmoothFontRenderer.measureWidthNative(SmoothFontRenderer.Weight.MONO, valueStr, numPx);
                float labelX = cursorX + valW + Math.round(3.5f * u);
                if (lowBg) {
                    SmoothFontRenderer.drawNative(context, SmoothFontRenderer.Weight.SEMIBOLD, suffixLabel, labelX + 1.0f, centerY + 1.0f, labelPx, 0x99000000);
                }
                SmoothFontRenderer.drawNative(context, SmoothFontRenderer.Weight.SEMIBOLD, suffixLabel, labelX, centerY, labelPx, MatteUiRenderer.TEXT_SECONDARY);
            }
        } else {
            drawMcText(context, tr, valueStr, cursorX, centerY, u, MatteUiRenderer.TEXT_PRIMARY);
            if (hasSuffix) {
                float valW = tr.getWidth(valueStr) * u;
                float labelX = cursorX + valW + Math.round(3.5f * u);
                drawMcText(context, tr, suffixLabel, labelX, centerY, u, MatteUiRenderer.TEXT_SECONDARY);
            }
        }

        context.getMatrices().popMatrix();
    }

    // -------------------------------------------------------------------------
    // FPS / CPS / PING WIDGETS
    // -------------------------------------------------------------------------

    public static Bounds computeFpsBounds(MinecraftClient client, int fbW, int fbH, double guiScale) {
        int fps = Math.max(0, client.getCurrentFps());
        return computePillBounds(
            client.textRenderer, fbW, fbH, guiScale,
            FpsHudFeature.getScale(), FpsHudFeature.isModernFont(),
            String.valueOf(fps), "888",
            FpsHudFeature.isShowLabel() ? "FPS" : null,
            FpsHudFeature.isShowIndicator(),
            FpsHudFeature.getPosX(), FpsHudFeature.getPosY()
        );
    }

    private static void renderFpsWidget(DrawContext context, MinecraftClient client, int fbW, int fbH, double guiScale) {
        int fps = Math.max(0, client.getCurrentFps());
        Bounds b = computeFpsBounds(client, fbW, fbH, guiScale);
        int dotColor = fps >= 60 ? MatteUiRenderer.accent() : (fps >= 30 ? DURABILITY_MID : DURABILITY_LOW);
        renderPillWidget(
            context, client.textRenderer, b, guiScale,
            FpsHudFeature.getScale(), FpsHudFeature.isModernFont(),
            FpsHudFeature.isShowBackground(), FpsHudFeature.getBackgroundOpacity(),
            FpsHudFeature.isShowIndicator(), dotColor,
            String.valueOf(fps), FpsHudFeature.isShowLabel() ? "FPS" : null
        );
    }

    private static String formatCpsValue() {
        int lmb = CpsHudFeature.getLeftCps();
        if (CpsHudFeature.isShowRightClick()) {
            return lmb + " | " + CpsHudFeature.getRightCps();
        }
        return String.valueOf(lmb);
    }

    public static Bounds computeCpsBounds(MinecraftClient client, int fbW, int fbH, double guiScale) {
        String val = formatCpsValue();
        String sample = CpsHudFeature.isShowRightClick() ? "88 | 88" : "88";
        return computePillBounds(
            client.textRenderer, fbW, fbH, guiScale,
            CpsHudFeature.getScale(), CpsHudFeature.isModernFont(),
            val, sample,
            CpsHudFeature.isShowLabel() ? "CPS" : null,
            false,
            CpsHudFeature.getPosX(), CpsHudFeature.getPosY()
        );
    }

    private static void renderCpsWidget(DrawContext context, MinecraftClient client, int fbW, int fbH, double guiScale) {
        String val = formatCpsValue();
        Bounds b = computeCpsBounds(client, fbW, fbH, guiScale);
        renderPillWidget(
            context, client.textRenderer, b, guiScale,
            CpsHudFeature.getScale(), CpsHudFeature.isModernFont(),
            CpsHudFeature.isShowBackground(), CpsHudFeature.getBackgroundOpacity(),
            false, MatteUiRenderer.accent(),
            val, CpsHudFeature.isShowLabel() ? "CPS" : null
        );
    }

    public static Bounds computePingBounds(MinecraftClient client, int fbW, int fbH, double guiScale) {
        int ping = PingHudFeature.getCurrentPing(client);
        return computePillBounds(
            client.textRenderer, fbW, fbH, guiScale,
            PingHudFeature.getScale(), PingHudFeature.isModernFont(),
            String.valueOf(ping), "888",
            PingHudFeature.isShowLabel() ? "ms" : null,
            PingHudFeature.isShowIndicator(),
            PingHudFeature.getPosX(), PingHudFeature.getPosY()
        );
    }

    private static void renderPingWidget(DrawContext context, MinecraftClient client, int fbW, int fbH, double guiScale) {
        int ping = PingHudFeature.getCurrentPing(client);
        Bounds b = computePingBounds(client, fbW, fbH, guiScale);
        int dotColor = ping <= 70 ? MatteUiRenderer.accent() : (ping <= 140 ? DURABILITY_MID : DURABILITY_LOW);
        renderPillWidget(
            context, client.textRenderer, b, guiScale,
            PingHudFeature.getScale(), PingHudFeature.isModernFont(),
            PingHudFeature.isShowBackground(), PingHudFeature.getBackgroundOpacity(),
            PingHudFeature.isShowIndicator(), dotColor,
            String.valueOf(ping), PingHudFeature.isShowLabel() ? "ms" : null
        );
    }

    // -------------------------------------------------------------------------
    // ARMOR HUD WIDGET
    // -------------------------------------------------------------------------

    public static Bounds computeArmorBounds(MinecraftClient client, int fbW, int fbH, double guiScale, boolean previewMode) {
        List<ItemStack> items = collectArmorItems(client, previewMode);
        if (items.isEmpty()) {
            return new Bounds(0, 0, 0, 0);
        }

        TextRenderer tr = client.textRenderer;
        float u = (float) guiScale * ArmorHudFeature.getScale();
        boolean modern = ArmorHudFeature.isModernFont();
        boolean vertical = ArmorHudFeature.isVerticalLayout();
        boolean showDur = ArmorHudFeature.isShowDurability();

        int pad = Math.round(5.0f * u);
        int iconBox = Math.round(16.0f * u);
        int gap = Math.round(3.5f * u);
        String sampleStr = ArmorHudFeature.isShowPercent() ? "100%" : "9999";

        float durPx = Math.max(10.0f, 8.8f * u);
        float mcScale = 0.85f * u;
        int durWidth = 0;
        int durHeight = 0;
        if (showDur) {
            if (modern) {
                durWidth = Math.round(SmoothFontRenderer.measureWidthNative(SmoothFontRenderer.Weight.MONO, sampleStr, durPx));
                durHeight = Math.round(durPx);
            } else {
                durWidth = Math.round(tr.getWidth(sampleStr) * mcScale);
                durHeight = Math.round(7.0f * mcScale);
            }
        }

        int w;
        int h;
        if (vertical) {
            int rowH = Math.round(18.0f * u);
            int innerW = iconBox + (showDur ? Math.round(4.5f * u) + durWidth : 0);
            w = pad * 2 + innerW;
            h = pad * 2 + items.size() * rowH + Math.max(0, items.size() - 1) * gap;
        } else {
            int colW = Math.max(iconBox + Math.round(4.0f * u), showDur ? durWidth + Math.round(2.0f * u) : iconBox);
            int colH = iconBox + (showDur ? Math.round(3.0f * u) + durHeight : 0);
            w = pad * 2 + items.size() * colW + Math.max(0, items.size() - 1) * gap;
            h = pad * 2 + colH;
        }

        int maxX = Math.max(0, fbW - w);
        int maxY = Math.max(0, fbH - h);
        int x = Math.round(Easing.clamp01(ArmorHudFeature.getPosX()) * maxX);
        int y = Math.round(Easing.clamp01(ArmorHudFeature.getPosY()) * maxY);
        return new Bounds(x, y, w, h);
    }

    private static void renderArmorWidget(
        DrawContext context,
        MinecraftClient client,
        int fbW,
        int fbH,
        double guiScale,
        boolean previewMode
    ) {
        List<ItemStack> items = collectArmorItems(client, previewMode);
        if (items.isEmpty()) {
            return;
        }

        TextRenderer tr = client.textRenderer;
        Bounds b = computeArmorBounds(client, fbW, fbH, guiScale, previewMode);
        float invScale = 1.0f / (float) guiScale;
        float widgetScale = ArmorHudFeature.getScale();
        float u = (float) guiScale * widgetScale;
        boolean modern = ArmorHudFeature.isModernFont();
        boolean vertical = ArmorHudFeature.isVerticalLayout();
        boolean showDur = ArmorHudFeature.isShowDurability();
        float opacity = ArmorHudFeature.getBackgroundOpacity();
        boolean drawBg = ArmorHudFeature.isShowBackground() && opacity > 0.01f;
        boolean lowBg = !drawBg || opacity < 0.35f;

        int pad = Math.round(5.0f * u);
        int iconBox = Math.round(16.0f * u);
        int gap = Math.round(3.5f * u);
        String sampleStr = ArmorHudFeature.isShowPercent() ? "100%" : "9999";

        float durPx = Math.max(10.0f, 8.8f * u);
        float mcScale = 0.85f * u;
        int durWidth = showDur
            ? (modern
                ? Math.round(SmoothFontRenderer.measureWidthNative(SmoothFontRenderer.Weight.MONO, sampleStr, durPx))
                : Math.round(tr.getWidth(sampleStr) * mcScale))
            : 0;

        int rowH = Math.round(18.0f * u);
        int colW = Math.max(iconBox + Math.round(4.0f * u), showDur ? durWidth + Math.round(2.0f * u) : iconBox);

        context.getMatrices().pushMatrix();
        context.getMatrices().scale(invScale, invScale);

        if (drawBg) {
            int rad = Math.max(3, Math.round(4.0f * u));
            MatteUiRenderer.drawPanel(
                context, b.x(), b.y(), b.width(), b.height(), rad,
                Easing.withAlpha(PANEL_RGB, opacity),
                Easing.withAlpha(BORDER_RGB, opacity),
                1.0f
            );
        }

        for (int i = 0; i < items.size(); i++) {
            ItemStack stack = items.get(i);
            if (!showDur) {
                continue;
            }
            String durText = formatDurability(stack);
            if (durText.isEmpty()) {
                continue;
            }
            int durColor = durabilityColor(stack);

            if (vertical) {
                int ry = b.y() + pad + i * (rowH + gap);
                float textX = b.x() + pad + iconBox + Math.round(4.5f * u);
                float cy = ry + rowH * 0.5f - Math.round(1.0f * u);

                if (modern) {
                    if (lowBg) {
                        SmoothFontRenderer.drawNative(context, SmoothFontRenderer.Weight.MONO, durText, textX + 1.0f, cy + 1.0f, durPx, 0x99000000);
                    }
                    SmoothFontRenderer.drawNative(context, SmoothFontRenderer.Weight.MONO, durText, textX, cy, durPx, durColor);
                } else {
                    drawMcText(context, tr, durText, textX, cy, mcScale, durColor);
                }

                if (stack.isDamageable() && stack.getMaxDamage() > 0) {
                    float ratio = Easing.clamp01(1.0f - (stack.getDamage() / (float) stack.getMaxDamage()));
                    int barW = Math.max(12, durWidth);
                    int barH = Math.max(2, Math.round(1.4f * u));
                    int bx = Math.round(textX);
                    int by = ry + rowH - barH - Math.max(1, Math.round(1.0f * u));
                    context.fill(bx, by, bx + barW, by + barH, 0x44262B36);
                    int fillW = Math.round(barW * ratio);
                    if (fillW > 0) {
                        context.fill(bx, by, bx + fillW, by + barH, durColor);
                    }
                }
            } else {
                int cx = b.x() + pad + i * (colW + gap) + colW / 2;
                if (modern) {
                    float textY = b.y() + pad + iconBox + Math.round(3.0f * u) + durPx * 0.5f;
                    if (lowBg) {
                        SmoothFontRenderer.drawNativeCentered(context, SmoothFontRenderer.Weight.MONO, durText, cx + 1.0f, textY + 1.0f, durPx, 0x99000000);
                    }
                    SmoothFontRenderer.drawNativeCentered(context, SmoothFontRenderer.Weight.MONO, durText, cx, textY, durPx, durColor);
                } else {
                    float textW = tr.getWidth(durText) * mcScale;
                    float textY = b.y() + pad + iconBox + Math.round(3.0f * u) + 3.5f * mcScale;
                    drawMcText(context, tr, durText, cx - textW * 0.5f, textY, mcScale, durColor);
                }
            }
        }

        context.getMatrices().popMatrix();

        for (int i = 0; i < items.size(); i++) {
            ItemStack stack = items.get(i);
            float centerPhysX;
            float centerPhysY;

            if (vertical) {
                int ry = b.y() + pad + i * (rowH + gap);
                centerPhysX = b.x() + pad + iconBox * 0.5f;
                centerPhysY = ry + rowH * 0.5f;
            } else {
                int rx = b.x() + pad + i * (colW + gap);
                centerPhysX = rx + colW * 0.5f;
                centerPhysY = b.y() + pad + iconBox * 0.5f;
            }

            context.getMatrices().pushMatrix();
            context.getMatrices().translate((float) (centerPhysX / guiScale), (float) (centerPhysY / guiScale));
            context.getMatrices().scale(widgetScale, widgetScale);
            context.drawItem(stack, -8, -8);
            context.getMatrices().popMatrix();
        }
    }

    private static void drawMcText(
        DrawContext context,
        TextRenderer tr,
        String text,
        float x,
        float centerY,
        float scale,
        int color
    ) {
        float y = centerY - 3.5f * scale;
        context.getMatrices().pushMatrix();
        context.getMatrices().translate(x, y);
        context.getMatrices().scale(scale, scale);
        context.drawText(tr, text, 0, 0, color, true);
        context.getMatrices().popMatrix();
    }

    private static List<ItemStack> collectArmorItems(MinecraftClient client, boolean previewMode) {
        List<ItemStack> list = new ArrayList<>(5);
        PlayerEntity player = client.player;
        if (player != null) {
            for (EquipmentSlot slot : ARMOR_SLOTS) {
                ItemStack stack = player.getEquippedStack(slot);
                if (!stack.isEmpty()) {
                    list.add(stack);
                }
            }
            if (ArmorHudFeature.isShowMainHand()) {
                ItemStack held = player.getEquippedStack(EquipmentSlot.MAINHAND);
                if (!held.isEmpty() && held.isDamageable()) {
                    list.add(held);
                }
            }
        }
        if (list.isEmpty() && previewMode) {
            return getPreviewArmor();
        }
        return list;
    }

    private static List<ItemStack> getPreviewArmor() {
        if (previewArmor == null) {
            List<ItemStack> demo = new ArrayList<>(4);
            ItemStack helm = new ItemStack(Items.NETHERITE_HELMET);
            helm.setDamage(42);
            ItemStack chest = new ItemStack(Items.NETHERITE_CHESTPLATE);
            chest.setDamage(95);
            ItemStack legs = new ItemStack(Items.NETHERITE_LEGGINGS);
            legs.setDamage(290);
            ItemStack boots = new ItemStack(Items.NETHERITE_BOOTS);
            boots.setDamage(410);
            demo.add(helm);
            demo.add(chest);
            demo.add(legs);
            demo.add(boots);
            previewArmor = demo;
        }
        return previewArmor;
    }

    private static String formatDurability(ItemStack stack) {
        if (!stack.isDamageable() || stack.getMaxDamage() <= 0) {
            return "";
        }
        int max = stack.getMaxDamage();
        int remaining = Math.max(0, max - stack.getDamage());
        if (ArmorHudFeature.isShowPercent()) {
            int pct = Math.max(0, Math.min(100, Math.round((remaining * 100.0f) / max)));
            return pct + "%";
        }
        return String.valueOf(remaining);
    }

    private static int durabilityColor(ItemStack stack) {
        if (!stack.isDamageable() || stack.getMaxDamage() <= 0) {
            return DURABILITY_HIGH;
        }
        float ratio = 1.0f - (stack.getDamage() / (float) stack.getMaxDamage());
        if (ratio <= 0.20f) {
            return DURABILITY_LOW;
        }
        if (ratio <= 0.50f) {
            return DURABILITY_MID;
        }
        return DURABILITY_HIGH;
    }

    // -------------------------------------------------------------------------
    // POTION HUD WIDGET (STATUS EFFECTS)
    // -------------------------------------------------------------------------

    public static Bounds computePotionBounds(MinecraftClient client, int fbW, int fbH, double guiScale, boolean previewMode) {
        List<StatusEffectInstance> effects = collectStatusEffects(client, previewMode);
        if (effects.isEmpty()) {
            return new Bounds(0, 0, 0, 0);
        }

        TextRenderer tr = client.textRenderer;
        float u = (float) guiScale * PotionHudFeature.getScale();
        boolean modern = PotionHudFeature.isModernFont();
        boolean showName = PotionHudFeature.isShowName();

        int pad = Math.round(5.5f * u);
        int iconSize = Math.round(16.0f * u);
        int gap = Math.round(4.0f * u);
        int rowH = Math.round((showName ? 20.0f : 18.0f) * u);

        float namePx = Math.max(10.0f, 8.6f * u);
        float timePx = Math.max(9.5f, 7.8f * u);
        float nameMcScale = 0.82f * u;
        float timeMcScale = 0.75f * u;

        int maxTextW = 0;
        for (StatusEffectInstance inst : effects) {
            String timeStr = formatEffectDuration(inst);
            int tw = modern
                ? Math.round(SmoothFontRenderer.measureWidthNative(SmoothFontRenderer.Weight.MONO, timeStr, timePx))
                : Math.round(tr.getWidth(timeStr) * timeMcScale);
            if (showName) {
                String nameStr = formatEffectTitle(inst);
                int nw = modern
                    ? Math.round(SmoothFontRenderer.measureWidthNative(SmoothFontRenderer.Weight.SEMIBOLD, nameStr, namePx))
                    : Math.round(tr.getWidth(nameStr) * nameMcScale);
                maxTextW = Math.max(maxTextW, Math.max(nw, tw));
            } else {
                maxTextW = Math.max(maxTextW, tw);
            }
        }

        int accentStrip = Math.max(2, Math.round(2.0f * u));
        int w = pad * 2 + accentStrip + Math.round(4.5f * u) + iconSize + Math.round(5.5f * u) + maxTextW;
        int h = pad * 2 + effects.size() * rowH + Math.max(0, effects.size() - 1) * gap;

        int maxX = Math.max(0, fbW - w);
        int maxY = Math.max(0, fbH - h);
        int x = Math.round(Easing.clamp01(PotionHudFeature.getPosX()) * maxX);
        int y = Math.round(Easing.clamp01(PotionHudFeature.getPosY()) * maxY);
        return new Bounds(x, y, w, h);
    }

    private static void renderPotionWidget(
        DrawContext context,
        MinecraftClient client,
        int fbW,
        int fbH,
        double guiScale,
        boolean previewMode
    ) {
        List<StatusEffectInstance> effects = collectStatusEffects(client, previewMode);
        if (effects.isEmpty()) {
            return;
        }

        TextRenderer tr = client.textRenderer;
        Bounds b = computePotionBounds(client, fbW, fbH, guiScale, previewMode);
        float invScale = 1.0f / (float) guiScale;
        float u = (float) guiScale * PotionHudFeature.getScale();
        boolean modern = PotionHudFeature.isModernFont();
        boolean showName = PotionHudFeature.isShowName();
        float opacity = PotionHudFeature.getBackgroundOpacity();
        boolean drawBg = PotionHudFeature.isShowBackground() && opacity > 0.01f;
        boolean lowBg = !drawBg || opacity < 0.35f;

        int pad = Math.round(5.5f * u);
        int iconSize = Math.round(16.0f * u);
        int gap = Math.round(4.0f * u);
        int rowH = Math.round((showName ? 20.0f : 18.0f) * u);
        int accentStrip = Math.max(2, Math.round(2.0f * u));

        float namePx = Math.max(10.0f, 8.6f * u);
        float timePx = Math.max(9.5f, 7.8f * u);
        float nameMcScale = 0.82f * u;
        float timeMcScale = 0.75f * u;

        context.getMatrices().pushMatrix();
        context.getMatrices().scale(invScale, invScale);

        if (drawBg) {
            int rad = Math.max(3, Math.round(4.0f * u));
            MatteUiRenderer.drawPanel(
                context, b.x(), b.y(), b.width(), b.height(), rad,
                Easing.withAlpha(PANEL_RGB, opacity),
                Easing.withAlpha(BORDER_RGB, opacity),
                1.0f
            );
        }

        for (int i = 0; i < effects.size(); i++) {
            StatusEffectInstance inst = effects.get(i);
            RegistryEntry<StatusEffect> entry = inst.getEffectType();
            int effectColor = 0xFF000000 | (entry.value().getColor() & 0x00FFFFFF);

            int ry = b.y() + pad + i * (rowH + gap);
            int stripX = b.x() + pad;
            int iconX = stripX + accentStrip + Math.round(4.5f * u);
            int iconY = ry + (rowH - iconSize) / 2;
            float textX = iconX + iconSize + Math.round(5.5f * u);

            // Subtle potion-colored left indicator strip
            context.fill(stripX, ry + 2, stripX + accentStrip, ry + rowH - 2, effectColor);

            // Official Minecraft status effect sprite
            Identifier spriteId = InGameHud.getEffectTexture(entry);
            context.drawGuiTexture(RenderPipelines.GUI_TEXTURED, spriteId, iconX, iconY, iconSize, iconSize);

            String timeStr = formatEffectDuration(inst);
            int timeColor = effectTimerColor(inst);

            if (showName) {
                String nameStr = formatEffectTitle(inst);
                float nameY = ry + rowH * 0.30f;
                float timeY = ry + rowH * 0.74f;
                if (modern) {
                    if (lowBg) {
                        SmoothFontRenderer.drawNative(context, SmoothFontRenderer.Weight.SEMIBOLD, nameStr, textX + 1.0f, nameY + 1.0f, namePx, 0x99000000);
                        SmoothFontRenderer.drawNative(context, SmoothFontRenderer.Weight.MONO, timeStr, textX + 1.0f, timeY + 1.0f, timePx, 0x99000000);
                    }
                    SmoothFontRenderer.drawNative(context, SmoothFontRenderer.Weight.SEMIBOLD, nameStr, textX, nameY, namePx, MatteUiRenderer.TEXT_PRIMARY);
                    SmoothFontRenderer.drawNative(context, SmoothFontRenderer.Weight.MONO, timeStr, textX, timeY, timePx, timeColor);
                } else {
                    drawMcText(context, tr, nameStr, textX, nameY, nameMcScale, MatteUiRenderer.TEXT_PRIMARY);
                    drawMcText(context, tr, timeStr, textX, timeY, timeMcScale, timeColor);
                }
            } else {
                float cy = ry + rowH * 0.5f;
                if (modern) {
                    if (lowBg) {
                        SmoothFontRenderer.drawNative(context, SmoothFontRenderer.Weight.MONO, timeStr, textX + 1.0f, cy + 1.0f, timePx, 0x99000000);
                    }
                    SmoothFontRenderer.drawNative(context, SmoothFontRenderer.Weight.MONO, timeStr, textX, cy, timePx, timeColor);
                } else {
                    drawMcText(context, tr, timeStr, textX, cy, timeMcScale, timeColor);
                }
            }
        }

        context.getMatrices().popMatrix();
    }

    private static List<StatusEffectInstance> collectStatusEffects(MinecraftClient client, boolean previewMode) {
        List<StatusEffectInstance> list = new ArrayList<>();
        PlayerEntity player = client.player;
        if (player != null) {
            for (StatusEffectInstance inst : player.getStatusEffects()) {
                if (inst.shouldShowIcon()) {
                    list.add(inst);
                }
            }
            list.sort(Comparator.comparingInt(e -> e.isInfinite() ? Integer.MAX_VALUE : e.getDuration()));
        }
        if (list.isEmpty() && previewMode) {
            return getPreviewPotions();
        }
        return list;
    }

    private static List<StatusEffectInstance> getPreviewPotions() {
        if (previewPotions == null) {
            List<StatusEffectInstance> demo = new ArrayList<>(3);
            demo.add(new StatusEffectInstance(StatusEffects.SPEED, 3300, 1));
            demo.add(new StatusEffectInstance(StatusEffects.STRENGTH, 1560, 0));
            demo.add(new StatusEffectInstance(StatusEffects.FIRE_RESISTANCE, 180, 0));
            previewPotions = demo;
        }
        return previewPotions;
    }

    private static String formatEffectTitle(StatusEffectInstance inst) {
        String base = inst.getEffectType().value().getName().getString();
        int amp = inst.getAmplifier();
        if (amp <= 0) {
            return base;
        }
        String roman = switch (amp) {
            case 1 -> "II";
            case 2 -> "III";
            case 3 -> "IV";
            case 4 -> "V";
            default -> String.valueOf(amp + 1);
        };
        return base + " " + roman;
    }

    private static String formatEffectDuration(StatusEffectInstance inst) {
        if (inst.isInfinite()) {
            return "∞";
        }
        int totalSec = Math.max(0, inst.getDuration() / 20);
        int mins = totalSec / 60;
        int secs = totalSec % 60;
        return String.format("%d:%02d", mins, secs);
    }

    private static int effectTimerColor(StatusEffectInstance inst) {
        if (inst.isInfinite()) {
            return MatteUiRenderer.TEXT_SECONDARY;
        }
        int ticks = inst.getDuration();
        if (ticks <= 200) {
            return DURABILITY_LOW;
        }
        if (ticks <= 600) {
            return DURABILITY_MID;
        }
        return MatteUiRenderer.TEXT_SECONDARY;
    }
}
