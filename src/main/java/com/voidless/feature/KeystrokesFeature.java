package com.voidless.feature;

import com.voidless.config.VoidlessConfig;

/**
 * State holder for the Voidless HUD module: "Keystrokes".
 * Displays live WASD + optional LMB/RMB (with CPS) + Space key presses in dark matte style.
 */
public final class KeystrokesFeature {
    public static final float DEFAULT_X = 0.014f;
    public static final float DEFAULT_Y = 0.185f;
    public static final float MIN_SCALE = 0.75f;
    public static final float MAX_SCALE = 1.50f;
    public static final float DEFAULT_OPACITY = 0.50f;

    private static boolean enabled = true;
    private static boolean showMouse = true;
    private static boolean showCps = true;
    private static boolean showSpace = true;
    private static boolean modernFont = false;
    private static float backgroundOpacity = DEFAULT_OPACITY;
    private static float scale = 1.0f;
    private static float posX = DEFAULT_X;
    private static float posY = DEFAULT_Y;

    private KeystrokesFeature() {}

    public static boolean isEnabled() { return enabled; }
    public static void setEnabled(boolean v) { enabled = v; }
    public static void toggle() { enabled = !enabled; VoidlessConfig.save(); }

    public static boolean isShowMouse() { return showMouse; }
    public static void setShowMouse(boolean v) { showMouse = v; }

    public static boolean isShowCps() { return showCps; }
    public static void setShowCps(boolean v) { showCps = v; }

    public static boolean isShowSpace() { return showSpace; }
    public static void setShowSpace(boolean v) { showSpace = v; }

    public static boolean isModernFont() { return modernFont; }
    public static void setModernFont(boolean v) { modernFont = v; }

    public static float getBackgroundOpacity() { return backgroundOpacity; }
    public static void setBackgroundOpacity(float v) { backgroundOpacity = Math.max(0.0f, Math.min(1.0f, v)); }

    public static float getScale() { return scale; }
    public static void setScale(float v) { scale = Math.max(MIN_SCALE, Math.min(MAX_SCALE, v)); }

    public static float getPosX() { return posX; }
    public static void setPosX(float v) { posX = Math.max(0.0f, Math.min(1.0f, v)); }

    public static float getPosY() { return posY; }
    public static void setPosY(float v) { posY = Math.max(0.0f, Math.min(1.0f, v)); }

    public static void resetPosition() {
        posX = DEFAULT_X;
        posY = DEFAULT_Y;
    }
}
