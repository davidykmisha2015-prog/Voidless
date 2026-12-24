package com.voidless.feature;

import com.voidless.config.VoidlessConfig;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * State holder and real-time sliding-window click counter for the HUD module "CPS".
 */
public final class CpsHudFeature {
    public static final float DEFAULT_X = 0.014f;
    public static final float DEFAULT_Y = 0.072f;
    public static final float MIN_SCALE = 0.75f;
    public static final float MAX_SCALE = 1.50f;
    public static final float DEFAULT_OPACITY = 0.50f;

    private static final Deque<Long> LEFT_CLICKS = new ArrayDeque<>();
    private static final Deque<Long> RIGHT_CLICKS = new ArrayDeque<>();

    private static boolean enabled = true;
    private static boolean showBackground = true;
    private static boolean showLabel = true;
    private static boolean showRightClick = true;
    private static boolean modernFont = false;
    private static float backgroundOpacity = DEFAULT_OPACITY;
    private static float scale = 1.0f;
    private static float posX = DEFAULT_X;
    private static float posY = DEFAULT_Y;

    private CpsHudFeature() {}

    public static synchronized void recordLeftClick() {
        long now = System.currentTimeMillis();
        LEFT_CLICKS.addLast(now);
        prune(LEFT_CLICKS, now);
    }

    public static synchronized void recordRightClick() {
        long now = System.currentTimeMillis();
        RIGHT_CLICKS.addLast(now);
        prune(RIGHT_CLICKS, now);
    }

    public static synchronized int getLeftCps() {
        long now = System.currentTimeMillis();
        prune(LEFT_CLICKS, now);
        return LEFT_CLICKS.size();
    }

    public static synchronized int getRightCps() {
        long now = System.currentTimeMillis();
        prune(RIGHT_CLICKS, now);
        return RIGHT_CLICKS.size();
    }

    private static void prune(Deque<Long> deque, long now) {
        long cutoff = now - 1000L;
        while (!deque.isEmpty() && deque.peekFirst() < cutoff) {
            deque.pollFirst();
        }
    }

    public static boolean isEnabled() { return enabled; }
    public static void setEnabled(boolean v) { enabled = v; }
    public static void toggle() { enabled = !enabled; VoidlessConfig.save(); }

    public static boolean isShowBackground() { return showBackground; }
    public static void setShowBackground(boolean v) { showBackground = v; }

    public static boolean isShowLabel() { return showLabel; }
    public static void setShowLabel(boolean v) { showLabel = v; }

    public static boolean isShowRightClick() { return showRightClick; }
    public static void setShowRightClick(boolean v) { showRightClick = v; }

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
