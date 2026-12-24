package com.voidless.feature;

import com.voidless.config.VoidlessConfig;

/**
 * Global Voidless UI accent theme controller (Settings -> Theme).
 * Controls the primary accent color across all Voidless menus, toggles, sliders,
 * Modern UI hotbar outline, HUD indicators, Keystrokes highlight, and Mark beacons.
 */
public final class ThemeFeature {
    public static final int DEFAULT_ACCENT = 0xFF6E9BE8;

    public static final int[] PRESETS = {
        0xFF6E9BE8, // Voidless Blue (default)
        0xFFEEF2F7, // Apple Ice Silver
        0xFF5CD6A0, // Mint Emerald
        0xFF9C84F2, // Iris Violet
        0xFFE87886, // Coral Rose
        0xFFE5B45B, // Warm Amber
        0xFF5AC8E8, // Cyan Sky
        0xFF86C86E  // Sage Green
    };

    private static int accentColor = DEFAULT_ACCENT;

    private ThemeFeature() {}

    public static int getAccentColor() {
        return accentColor;
    }

    public static int getAccentRgb() {
        return accentColor & 0x00FFFFFF;
    }

    public static void setAccentColor(int argb) {
        accentColor = 0xFF000000 | (argb & 0x00FFFFFF);
    }

    public static void selectPreset(int argb) {
        setAccentColor(argb);
        VoidlessConfig.save();
    }

    public static void setFromHue(float hueDegrees) {
        float h = ((hueDegrees % 360.0f) + 360.0f) % 360.0f;
        // Keep saturation and value calm & refined for dark matte surfaces (never harsh neon)
        accentColor = hsvToArgb(h, 0.52f, 0.92f);
    }

    public static float getHueDegrees() {
        int r = (accentColor >> 16) & 0xFF;
        int g = (accentColor >> 8) & 0xFF;
        int b = accentColor & 0xFF;
        float rf = r / 255.0f;
        float gf = g / 255.0f;
        float bf = b / 255.0f;
        float max = Math.max(rf, Math.max(gf, bf));
        float min = Math.min(rf, Math.min(gf, bf));
        float d = max - min;
        if (d < 1e-4f) {
            return 215.0f;
        }
        float h;
        if (max == rf) {
            h = 60.0f * (((gf - bf) / d) % 6.0f);
        } else if (max == gf) {
            h = 60.0f * (((bf - rf) / d) + 2.0f);
        } else {
            h = 60.0f * (((rf - gf) / d) + 4.0f);
        }
        return h < 0.0f ? h + 360.0f : h;
    }

    /**
     * Slightly brighter hover shade for accent-filled buttons.
     */
    public static int getAccentHoverColor() {
        int r = Math.min(255, ((accentColor >> 16) & 0xFF) + 18);
        int g = Math.min(255, ((accentColor >> 8) & 0xFF) + 18);
        int b = Math.min(255, (accentColor & 0xFF) + 18);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    /**
     * Returns dark ink (#0E1117) on light accents or light ink (#EEF2F7) on dark accents.
     */
    public static int getContrastTextColor() {
        int r = (accentColor >> 16) & 0xFF;
        int g = (accentColor >> 8) & 0xFF;
        int b = accentColor & 0xFF;
        double luma = 0.299 * r + 0.587 * g + 0.114 * b;
        return luma >= 145.0 ? 0xFF0E1117 : 0xFFEEF2F7;
    }

    public static void resetDefault() {
        accentColor = DEFAULT_ACCENT;
        VoidlessConfig.save();
    }

    private static int hsvToArgb(float h, float s, float v) {
        float c = v * s;
        float x = c * (1.0f - Math.abs((h / 60.0f) % 2.0f - 1.0f));
        float m = v - c;
        float r, g, b;
        if (h < 60.0f)       { r = c; g = x; b = 0; }
        else if (h < 120.0f) { r = x; g = c; b = 0; }
        else if (h < 180.0f) { r = 0; g = c; b = x; }
        else if (h < 240.0f) { r = 0; g = x; b = c; }
        else if (h < 300.0f) { r = x; g = 0; b = c; }
        else                 { r = c; g = 0; b = x; }
        int ri = Math.round((r + m) * 255.0f);
        int gi = Math.round((g + m) * 255.0f);
        int bi = Math.round((b + m) * 255.0f);
        return 0xFF000000 | (ri << 16) | (gi << 8) | bi;
    }
}
