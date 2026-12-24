package com.voidless.ui.animation;

/**
 * Apple-inspired easing curves and timing utilities for Liquid Glass motion choreography.
 */
public final class Easing {
    private Easing() {}

    public static float clamp01(float v) {
        return Math.max(0.0f, Math.min(1.0f, v));
    }

    public static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    /**
     * Computes normalized [0, 1] progress for a staggered animation segment.
     */
    public static float segment(float elapsedSeconds, float delaySeconds, float durationSeconds) {
        if (durationSeconds <= 0.0f) {
            return elapsedSeconds >= delaySeconds ? 1.0f : 0.0f;
        }
        return clamp01((elapsedSeconds - delaySeconds) / durationSeconds);
    }

    /**
     * Ultra-smooth exponential deceleration used across macOS / iOS window reveals.
     */
    public static float easeOutExpo(float t) {
        t = clamp01(t);
        return t >= 1.0f ? 1.0f : 1.0f - (float) Math.pow(2.0, -10.0 * t);
    }

    /**
     * Smooth cubic deceleration.
     */
    public static float easeOutCubic(float t) {
        t = clamp01(t);
        float inv = 1.0f - t;
        return 1.0f - inv * inv * inv;
    }

    /**
     * Quartic ease-out for weighty optical settles (wallpaper zoom, blur reveal).
     */
    public static float easeOutQuart(float t) {
        t = clamp01(t);
        float inv = 1.0f - t;
        return 1.0f - inv * inv * inv * inv;
    }

    /**
     * Soft sinusoidal ease-in-out for breathing light effects.
     */
    public static float easeInOutSine(float t) {
        t = clamp01(t);
        return (float) (-(Math.cos(Math.PI * t) - 1.0) * 0.5);
    }

    /**
     * Analytical underdamped Apple spring curve (slight elastic settle, ~3% overshoot).
     */
    public static float appleSpring(float t) {
        t = clamp01(t);
        if (t <= 0.0f) return 0.0f;
        if (t >= 1.0f) return 1.0f;
        double decay = Math.exp(-7.2 * t);
        double oscillation = Math.cos(10.5 * t) + (7.2 / 10.5) * Math.sin(10.5 * t);
        float val = (float) (1.0 - decay * oscillation);
        // Smoothly blend to exact 1.0 near the end to avoid a jump at t=1
        float tail = clamp01((t - 0.85f) / 0.15f);
        return lerp(val, 1.0f, tail * tail);
    }

    /**
     * Packs alpha [0..1] and RGB into an ARGB integer.
     */
    public static int withAlpha(int rgb, float alpha) {
        int a = Math.round(clamp01(alpha) * 255.0f);
        return (a << 24) | (rgb & 0x00FFFFFF);
    }

    /**
     * Multiplies the alpha channel of an ARGB color by a scalar [0..1].
     */
    public static int multiplyAlpha(int argb, float factor) {
        int baseA = (argb >>> 24) & 0xFF;
        int newA = Math.round(baseA * clamp01(factor));
        return (newA << 24) | (argb & 0x00FFFFFF);
    }
}
