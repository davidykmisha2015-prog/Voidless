package com.voidless.feature;

import com.voidless.config.VoidlessConfig;

/**
 * State holder for the Voidless Visuals module: "Modern UI".
 * Controls the minimalist dark matte Hotbar, XP Bar, Solid Red HP bar, and Solid Brown Hunger bar.
 */
public final class ModernUiFeature {
    private static boolean enabled = true;
    private static boolean modernHotbar = true;
    private static boolean modernHealth = true;
    private static boolean modernHunger = true;
    private static boolean showValues = true;

    private ModernUiFeature() {}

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

    public static boolean isHotbarActive() {
        return enabled && modernHotbar;
    }

    public static boolean isModernHotbar() {
        return modernHotbar;
    }

    public static void setModernHotbar(boolean value) {
        modernHotbar = value;
    }

    public static boolean isHealthActive() {
        return enabled && modernHealth;
    }

    public static boolean isModernHealth() {
        return modernHealth;
    }

    public static void setModernHealth(boolean value) {
        modernHealth = value;
    }

    public static boolean isHungerActive() {
        return enabled && modernHunger;
    }

    public static boolean isModernHunger() {
        return modernHunger;
    }

    public static void setModernHunger(boolean value) {
        modernHunger = value;
    }

    public static boolean isAnyStatusBarActive() {
        return isHealthActive() || isHungerActive();
    }

    public static boolean isShowValues() {
        return showValues;
    }

    public static void setShowValues(boolean value) {
        showValues = value;
    }
}
