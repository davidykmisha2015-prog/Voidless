package com.voidless.feature;

import com.voidless.config.VoidlessConfig;

/**
 * State holder for the Voidless HUD module: "FPS".
 * Uses Minecraft's default font by default with optional Modern Font,
 * optional status dot indicator, and customizable background opacity (default 50%).
 */
public final class FpsHudFeature {
    public static final float DEFAULT_X = 0.014f;
    public static final float DEFAULT_Y = 0.020f;
    public static final float MIN_SCALE = 0.75f;
    public static final float MAX_SCALE = 1.50f;
    public static final float DEFAULT_OPACITY = 0.50f;

    private static boolean enabled = true;
    private static boolean showBackground = true;
    private static boolean showLabel = true;
    private static boolean showIndicator = true;
    private static boolean modernFont = false;
    private static float backgroundOpacity = DEFAULT_OPACITY;
    private static float scale = 1.0f;
    private static float posX = DEFAULT_X;
    private static float posY = DEFAULT_Y;

    private FpsHudFeature() {}

    public static boolean isEnabled() {
        return enabled;
    }

    public static void setEnabled(boolean value) {
        enabled = value;
    }

    public static void toggle() {
        enabled = !enabled;
        VoidlessConfig.save();
    }

    public static boolean isShowBackground() {
        return showBackground;
    }

    public static void setShowBackground(boolean value) {
        showBackground = value;
    }

    public static boolean isShowLabel() {
        return showLabel;
    }

    public static void setShowLabel(boolean value) {
        showLabel = value;
    }

    public static boolean isShowIndicator() {
        return showIndicator;
    }

    public static void setShowIndicator(boolean value) {
        showIndicator = value;
    }

    public static boolean isModernFont() {
        return modernFont;
    }

    public static void setModernFont(boolean value) {
        modernFont = value;
    }

    public static float getBackgroundOpacity() {
        return backgroundOpacity;
    }

    public static void setBackgroundOpacity(float value) {
        backgroundOpacity = Math.max(0.0f, Math.min(1.0f, value));
    }

    public static float getScale() {
        return scale;
    }

    public static void setScale(float value) {
        scale = Math.max(MIN_SCALE, Math.min(MAX_SCALE, value));
    }

    public static float getPosX() {
        return posX;
    }

    public static void setPosX(float value) {
        posX = Math.max(0.0f, Math.min(1.0f, value));
    }

    public static float getPosY() {
        return posY;
    }

    public static void setPosY(float value) {
        posY = Math.max(0.0f, Math.min(1.0f, value));
    }

    public static void resetPosition() {
        posX = DEFAULT_X;
        posY = DEFAULT_Y;
    }
}
