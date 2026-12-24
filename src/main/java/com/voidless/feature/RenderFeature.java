package com.voidless.feature;

import com.voidless.config.VoidlessConfig;

/**
 * State holder for the Voidless Visuals module: "Render".
 * Lets players selectively hide distracting HUD elements and visual overlays
 * (Scoreboard, Boss/Dragon Bar, Fire, Pumpkin blur, Portal, Potion icons, Vignette, Hurt shake, Crosshair).
 */
public final class RenderFeature {
    private static boolean enabled = true;
    private static boolean hideScoreboard = false;
    private static boolean hideBossBar = false;
    private static boolean hideFire = false;
    private static boolean hidePumpkin = false;
    private static boolean hidePortal = false;
    private static boolean hideStatusEffects = false;
    private static boolean hideVignette = false;
    private static boolean noHurtShake = false;
    private static boolean hideCrosshair = false;

    private RenderFeature() {}

    public static boolean isEnabled() { return enabled; }
    public static void setEnabled(boolean v) { enabled = v; }
    public static void toggle() { enabled = !enabled; VoidlessConfig.save(); }

    public static boolean isHideScoreboard() { return hideScoreboard; }
    public static void setHideScoreboard(boolean v) { hideScoreboard = v; }
    public static boolean shouldHideScoreboard() { return enabled && hideScoreboard; }

    public static boolean isHideBossBar() { return hideBossBar; }
    public static void setHideBossBar(boolean v) { hideBossBar = v; }
    public static boolean shouldHideBossBar() { return enabled && hideBossBar; }

    public static boolean isHideFire() { return hideFire; }
    public static void setHideFire(boolean v) { hideFire = v; }
    public static boolean shouldHideFire() { return enabled && hideFire; }

    public static boolean isHidePumpkin() { return hidePumpkin; }
    public static void setHidePumpkin(boolean v) { hidePumpkin = v; }
    public static boolean shouldHidePumpkin() { return enabled && hidePumpkin; }

    public static boolean isHidePortal() { return hidePortal; }
    public static void setHidePortal(boolean v) { hidePortal = v; }
    public static boolean shouldHidePortal() { return enabled && hidePortal; }

    public static boolean isHideStatusEffects() { return hideStatusEffects; }
    public static void setHideStatusEffects(boolean v) { hideStatusEffects = v; }
    public static boolean shouldHideStatusEffects() { return enabled && hideStatusEffects; }

    public static boolean isHideVignette() { return hideVignette; }
    public static void setHideVignette(boolean v) { hideVignette = v; }
    public static boolean shouldHideVignette() { return enabled && hideVignette; }

    public static boolean isNoHurtShake() { return noHurtShake; }
    public static void setNoHurtShake(boolean v) { noHurtShake = v; }
    public static boolean shouldDisableHurtShake() { return enabled && noHurtShake; }

    public static boolean isHideCrosshair() { return hideCrosshair; }
    public static void setHideCrosshair(boolean v) { hideCrosshair = v; }
    public static boolean shouldHideCrosshair() { return enabled && hideCrosshair; }
}
