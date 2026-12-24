package com.voidless.ui.hud;

import com.voidless.VoidlessClient;
import com.voidless.config.VoidlessConfig;
import com.voidless.feature.ArmorHudFeature;
import com.voidless.feature.CpsHudFeature;
import com.voidless.feature.FpsHudFeature;
import com.voidless.feature.KeystrokesFeature;
import com.voidless.feature.PingHudFeature;
import com.voidless.feature.PotionHudFeature;
import com.voidless.ui.animation.Easing;
import com.voidless.ui.font.SmoothFontRenderer;
import com.voidless.ui.matte.MatteUiRenderer;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import org.lwjgl.glfw.GLFW;

/**
 * Interactive dark matte HUD Layout Editor ("Edit HUD").
 * Lets the player drag FPS, CPS, Ping, and Armor HUD widgets freely across the screen
 * with gentle center snap guides, reset positions, and live preview.
 */
public final class HudEditorScreen extends Screen {
    private enum WidgetId {
        FPS("voidless.module.fps.name"),
        CPS("voidless.module.cps.name"),
        PING("voidless.module.ping.name"),
        KEYSTROKES("voidless.module.keystrokes.name"),
        ARMOR("voidless.module.armor_hud.name"),
        POTION("voidless.module.potion_hud.name");

        final String labelKey;

        WidgetId(String labelKey) {
            this.labelKey = labelKey;
        }
    }

    private final Screen parent;
    private WidgetId dragging;
    private float grabOffsetX;
    private float grabOffsetY;

    private double guiScale = 1.0;
    private int fbW = 1280;
    private int fbH = 720;
    private float dp = 1.0f;

    private int resetX, resetY, resetW, resetH;
    private int doneX, doneY, doneW, doneH;

    public HudEditorScreen(Screen parent) {
        super(VoidlessClient.semiboldTranslatable("voidless.hud_editor.title"));
        this.parent = parent;
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        // Pure flat dark scrim drawn in render()
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        if (this.client == null) {
            return;
        }
        guiScale = Math.max(1.0, this.client.getWindow().getScaleFactor());
        fbW = this.client.getWindow().getFramebufferWidth();
        fbH = this.client.getWindow().getFramebufferHeight();
        dp = Math.max(0.85f, Math.min(1.65f, fbH / 1080.0f));
        float invScale = 1.0f / (float) guiScale;

        double mx = mouseX * guiScale;
        double my = mouseY * guiScale;

        boolean snappedX = false;
        boolean snappedY = false;
        if (dragging != null) {
            HudWidgetsRenderer.Bounds cur = getWidgetBounds(dragging);
            int maxX = Math.max(1, fbW - cur.width());
            int maxY = Math.max(1, fbH - cur.height());

            float rawX = (float) (mx - grabOffsetX);
            float rawY = (float) (my - grabOffsetY);

            float snapThreshold = 10.0f * dp;
            float centerTargetX = (fbW - cur.width()) * 0.5f;
            float centerTargetY = (fbH - cur.height()) * 0.5f;
            if (Math.abs(rawX - centerTargetX) <= snapThreshold) {
                rawX = centerTargetX;
                snappedX = true;
            }
            if (Math.abs(rawY - centerTargetY) <= snapThreshold) {
                rawY = centerTargetY;
                snappedY = true;
            }

            float normX = Easing.clamp01(rawX / maxX);
            float normY = Easing.clamp01(rawY / maxY);
            setWidgetPos(dragging, normX, normY);
        }

        context.fill(0, 0, this.width, this.height, 0x66090B0F);

        HudWidgetsRenderer.renderPreview(context);

        context.getMatrices().pushMatrix();
        context.getMatrices().scale(invScale, invScale);

        if (dragging != null) {
            int cx = fbW / 2;
            int cy = fbH / 2;
            int snapCol = Easing.withAlpha(MatteUiRenderer.accent(), 0.80f);
            context.fill(cx, 0, cx + 1, fbH, snappedX ? snapCol : 0x26EEF2F7);
            context.fill(0, cy, fbW, cy + 1, snappedY ? snapCol : 0x26EEF2F7);
        }

        for (WidgetId id : WidgetId.values()) {
            if (isWidgetEnabled(id)) {
                drawWidgetFrame(context, id, SmoothFontRenderer.tr(id.labelKey), mx, my);
            }
        }

        // Top hint pill
        String hint = SmoothFontRenderer.tr("voidless.hud_editor.hint");
        float hintPx = 17.0f * dp;
        int hintW = Math.round(SmoothFontRenderer.measureWidthNative(SmoothFontRenderer.Weight.REGULAR, hint, hintPx)) + Math.round(32 * dp);
        int hintH = Math.round(34 * dp);
        int hintX = (fbW - hintW) / 2;
        int hintY = Math.round(18 * dp);
        MatteUiRenderer.drawPanel(context, hintX, hintY, hintW, hintH, 8, MatteUiRenderer.SURFACE_BASE, MatteUiRenderer.BORDER_SUBTLE, 0.94f);
        SmoothFontRenderer.drawNativeCentered(context, SmoothFontRenderer.Weight.REGULAR, hint, fbW * 0.5f, hintY + hintH * 0.5f, hintPx, MatteUiRenderer.TEXT_SECONDARY);

        // Bottom toolbar: Reset + Done
        int btnH = Math.round(38 * dp);
        int gap = Math.round(10 * dp);
        float btnPx = 18.0f * dp;
        String resetLabel = SmoothFontRenderer.tr("voidless.hud_editor.reset");
        String doneLabel = SmoothFontRenderer.tr("voidless.hud_editor.done");
        resetW = Math.max(Math.round(110 * dp), Math.round(SmoothFontRenderer.measureWidthNative(SmoothFontRenderer.Weight.SEMIBOLD, resetLabel, btnPx)) + Math.round(32 * dp));
        doneW = Math.max(Math.round(110 * dp), Math.round(SmoothFontRenderer.measureWidthNative(SmoothFontRenderer.Weight.SEMIBOLD, doneLabel, btnPx)) + Math.round(32 * dp));
        resetH = btnH;
        doneH = btnH;

        int barPad = Math.round(8 * dp);
        int barW = resetW + doneW + gap + barPad * 2;
        int barH = btnH + barPad * 2;
        int barX = (fbW - barW) / 2;
        int barY = fbH - Math.round(28 * dp) - barH;

        MatteUiRenderer.drawPanel(context, barX, barY, barW, barH, 10, MatteUiRenderer.SURFACE_BASE, MatteUiRenderer.BORDER_SUBTLE, 0.96f);

        resetX = barX + barPad;
        resetY = barY + barPad;
        doneX = resetX + resetW + gap;
        doneY = barY + barPad;

        boolean resetHover = isInside(mx, my, resetX, resetY, resetW, resetH);
        MatteUiRenderer.drawPanel(
            context, resetX, resetY, resetW, resetH, 7,
            resetHover ? MatteUiRenderer.SURFACE_HOVER : MatteUiRenderer.SURFACE_ELEVATED,
            resetHover ? MatteUiRenderer.BORDER_STRONG : MatteUiRenderer.BORDER_SUBTLE,
            1.0f
        );
        SmoothFontRenderer.drawNativeCentered(
            context, SmoothFontRenderer.Weight.SEMIBOLD, resetLabel,
            resetX + resetW * 0.5f, resetY + resetH * 0.5f, btnPx, MatteUiRenderer.TEXT_SECONDARY
        );

        boolean doneHover = isInside(mx, my, doneX, doneY, doneW, doneH);
        MatteUiRenderer.drawPanel(
            context, doneX, doneY, doneW, doneH, 7,
            doneHover ? MatteUiRenderer.accentHover() : MatteUiRenderer.accent(),
            0x00000000,
            1.0f
        );
        SmoothFontRenderer.drawNativeCentered(
            context, SmoothFontRenderer.Weight.SEMIBOLD, doneLabel,
            doneX + doneW * 0.5f, doneY + doneH * 0.5f, btnPx, MatteUiRenderer.accentContrastText()
        );

        context.getMatrices().popMatrix();
    }

    private void drawWidgetFrame(DrawContext context, WidgetId id, String label, double mx, double my) {
        HudWidgetsRenderer.Bounds b = getWidgetBounds(id);
        if (b.width() <= 0 || b.height() <= 0) {
            return;
        }
        boolean active = (dragging == id);
        boolean hovered = dragging == null && b.contains(mx, my);

        int accent = MatteUiRenderer.accent();
        int borderColor = active
            ? accent
            : (hovered ? MatteUiRenderer.BORDER_STRONG : 0x88363D4E);
        int fillColor = active ? Easing.withAlpha(accent, 0.14f) : (hovered ? 0x14EEF2F7 : 0x00000000);

        MatteUiRenderer.drawPanel(context, b.x() - 3, b.y() - 3, b.width() + 6, b.height() + 6, 5, fillColor, borderColor, 1.0f);

        if (active || hovered) {
            float tagPx = 14.0f * dp;
            int tagW = Math.round(SmoothFontRenderer.measureWidthNative(SmoothFontRenderer.Weight.SEMIBOLD, label, tagPx)) + Math.round(14 * dp);
            int tagH = Math.round(22 * dp);
            int tagX = b.x();
            int tagY = b.y() - tagH - 6;
            if (tagY < 4) {
                tagY = b.y() + b.height() + 6;
            }
            MatteUiRenderer.drawPanel(context, tagX, tagY, tagW, tagH, 5, MatteUiRenderer.SURFACE_BASE, accent, 0.96f);
            SmoothFontRenderer.drawNativeCentered(context, SmoothFontRenderer.Weight.SEMIBOLD, label, tagX + tagW * 0.5f, tagY + tagH * 0.5f, tagPx, MatteUiRenderer.TEXT_PRIMARY);
        }
    }

    private boolean isWidgetEnabled(WidgetId id) {
        return switch (id) {
            case FPS -> FpsHudFeature.isEnabled();
            case CPS -> CpsHudFeature.isEnabled();
            case PING -> PingHudFeature.isEnabled();
            case KEYSTROKES -> KeystrokesFeature.isEnabled();
            case ARMOR -> ArmorHudFeature.isEnabled();
            case POTION -> PotionHudFeature.isEnabled();
        };
    }

    private void setWidgetPos(WidgetId id, float normX, float normY) {
        switch (id) {
            case FPS -> { FpsHudFeature.setPosX(normX); FpsHudFeature.setPosY(normY); }
            case CPS -> { CpsHudFeature.setPosX(normX); CpsHudFeature.setPosY(normY); }
            case PING -> { PingHudFeature.setPosX(normX); PingHudFeature.setPosY(normY); }
            case KEYSTROKES -> { KeystrokesFeature.setPosX(normX); KeystrokesFeature.setPosY(normY); }
            case ARMOR -> { ArmorHudFeature.setPosX(normX); ArmorHudFeature.setPosY(normY); }
            case POTION -> { PotionHudFeature.setPosX(normX); PotionHudFeature.setPosY(normY); }
        }
    }

    private HudWidgetsRenderer.Bounds getWidgetBounds(WidgetId id) {
        if (this.client == null) {
            return new HudWidgetsRenderer.Bounds(0, 0, 0, 0);
        }
        return switch (id) {
            case FPS -> HudWidgetsRenderer.computeFpsBounds(this.client, fbW, fbH, guiScale);
            case CPS -> HudWidgetsRenderer.computeCpsBounds(this.client, fbW, fbH, guiScale);
            case PING -> HudWidgetsRenderer.computePingBounds(this.client, fbW, fbH, guiScale);
            case KEYSTROKES -> HudWidgetsRenderer.computeKeystrokesBounds(fbW, fbH, guiScale);
            case ARMOR -> HudWidgetsRenderer.computeArmorBounds(this.client, fbW, fbH, guiScale, true);
            case POTION -> HudWidgetsRenderer.computePotionBounds(this.client, fbW, fbH, guiScale, true);
        };
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (this.client == null || click.button() != 0) {
            return super.mouseClicked(click, doubled);
        }
        double mx = click.x() * guiScale;
        double my = click.y() * guiScale;

        if (isInside(mx, my, doneX, doneY, doneW, doneH)) {
            playClick();
            close();
            return true;
        }
        if (isInside(mx, my, resetX, resetY, resetW, resetH)) {
            FpsHudFeature.resetPosition();
            CpsHudFeature.resetPosition();
            PingHudFeature.resetPosition();
            KeystrokesFeature.resetPosition();
            ArmorHudFeature.resetPosition();
            PotionHudFeature.resetPosition();
            VoidlessConfig.save();
            playClick();
            return true;
        }

        // Hit-test widgets in reverse render order so top-most widget grabs first
        WidgetId[] order = {WidgetId.POTION, WidgetId.ARMOR, WidgetId.KEYSTROKES, WidgetId.PING, WidgetId.CPS, WidgetId.FPS};
        for (WidgetId id : order) {
            if (isWidgetEnabled(id)) {
                HudWidgetsRenderer.Bounds b = getWidgetBounds(id);
                if (b.contains(mx, my)) {
                    dragging = id;
                    grabOffsetX = (float) (mx - b.x());
                    grabOffsetY = (float) (my - b.y());
                    return true;
                }
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (dragging != null) {
            dragging = null;
            VoidlessConfig.save();
            return true;
        }
        return super.mouseReleased(click);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public void close() {
        VoidlessConfig.save();
        if (this.client != null) {
            this.client.setScreen(parent);
        }
    }

    private void playClick() {
        if (this.client != null) {
            this.client.getSoundManager().play(PositionedSoundInstance.ui(SoundEvents.UI_BUTTON_CLICK, 1.15f));
        }
    }

    private static boolean isInside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
