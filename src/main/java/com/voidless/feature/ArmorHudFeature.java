package com.voidless.feature;

import com.voidless.config.VoidlessConfig;

/**
 * State holder for the Voidless HUD module: "Armor HUD".
 * Displays equipped armor pieces (and optional held item) with durability using
 * Minecraft's default font (or optional Modern Font) and adjustable background opacity.
 */
public final class ArmorHudFeature {
    public static final float DEFAULT_X = 0.014f;
    public static final float DEFAULT_Y = 0.420f;
    public static final float MIN_SCALE = 0.75f;
    public static final float MAX_SCALE = 1.50f;
    public static final float DEFAULT_OPACITY = 0.50f;

    private static boolean enabled = true;
    private static boolean showBackground = true;
    private static boolean showDurability = true;
    private static boolean showPercent = false;
    private static boolean showMainHand = false;
    private static boolean verticalLayout = true;
    private static boolean modernFont = false;
    private static float backgroundOpacity = DEFAULT_OPACITY;
    private static float scale = 1.0f;
    private static float posX = DEFAULT_X;
    private static float posY = DEFAULT_Y;

    private ArmorHudFeature() {}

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

    public static boolean isShowDurability() {
        return showDurability;
    }

    public static void setShowDurability(boolean value) {
        showDurability = value;
    }

    public static boolean isShowPercent() {
        return showPercent;
    }

    public static void setShowPercent(boolean value) {
        showPercent = value;
    }

    public static boolean isShowMainHand() {
        return showMainHand;
    }

    public static void setShowMainHand(boolean value) {
        showMainHand = value;
    }

    public static boolean isVerticalLayout() {
        return verticalLayout;
    }

    public static void setVerticalLayout(boolean value) {
        verticalLayout = value;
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
