package com.voidless.feature;

import com.voidless.config.VoidlessConfig;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import net.minecraft.util.math.RotationAxis;

/**
 * State holder & transform logic for the Voidless Visuals module: "ViewModel".
 * Adjusts first-person held item offset, scale, and rotation cleanly for both hands.
 */
public final class ViewModelFeature {
    public static final float MIN_OFFSET = -1.0f;
    public static final float MAX_OFFSET = 1.0f;
    public static final float MIN_SCALE  = 0.30f;
    public static final float MAX_SCALE  = 1.50f;
    public static final float MIN_ROT    = -90.0f;
    public static final float MAX_ROT    = 90.0f;

    private static boolean enabled = false;

    // Main hand offsets, scale, and Euler rotations
    private static float mainX = 0.0f;
    private static float mainY = -0.06f;
    private static float mainZ = 0.0f;
    private static float mainScale = 0.90f;
    private static float mainRotX = 0.0f;
    private static float mainRotY = 0.0f;
    private static float mainRotZ = 0.0f;

    // Off hand mirroring or custom offsets
    private static boolean mirrorOffhand = true;
    private static float offX = 0.0f;
    private static float offY = -0.06f;
    private static float offZ = 0.0f;
    private static float offScale = 0.90f;

    private ViewModelFeature() {}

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

    public static float getMainX() { return mainX; }
    public static void setMainX(float v) { mainX = clamp(v, MIN_OFFSET, MAX_OFFSET); }

    public static float getMainY() { return mainY; }
    public static void setMainY(float v) { mainY = clamp(v, MIN_OFFSET, MAX_OFFSET); }

    public static float getMainZ() { return mainZ; }
    public static void setMainZ(float v) { mainZ = clamp(v, MIN_OFFSET, MAX_OFFSET); }

    public static float getMainScale() { return mainScale; }
    public static void setMainScale(float v) { mainScale = clamp(v, MIN_SCALE, MAX_SCALE); }

    public static float getMainRotX() { return mainRotX; }
    public static void setMainRotX(float v) { mainRotX = clamp(v, MIN_ROT, MAX_ROT); }

    public static float getMainRotY() { return mainRotY; }
    public static void setMainRotY(float v) { mainRotY = clamp(v, MIN_ROT, MAX_ROT); }

    public static float getMainRotZ() { return mainRotZ; }
    public static void setMainRotZ(float v) { mainRotZ = clamp(v, MIN_ROT, MAX_ROT); }

    public static boolean isMirrorOffhand() { return mirrorOffhand; }
    public static void setMirrorOffhand(boolean v) { mirrorOffhand = v; }

    public static float getOffX() { return offX; }
    public static void setOffX(float v) { offX = clamp(v, MIN_OFFSET, MAX_OFFSET); }

    public static float getOffY() { return offY; }
    public static void setOffY(float v) { offY = clamp(v, MIN_OFFSET, MAX_OFFSET); }

    public static float getOffZ() { return offZ; }
    public static void setOffZ(float v) { offZ = clamp(v, MIN_OFFSET, MAX_OFFSET); }

    public static float getOffScale() { return offScale; }
    public static void setOffScale(float v) { offScale = clamp(v, MIN_SCALE, MAX_SCALE); }

    public static void resetDefaults() {
        mainX = 0.0f;
        mainY = 0.0f;
        mainZ = 0.0f;
        mainScale = 1.0f;
        mainRotX = 0.0f;
        mainRotY = 0.0f;
        mainRotZ = 0.0f;
        mirrorOffhand = true;
        offX = 0.0f;
        offY = 0.0f;
        offZ = 0.0f;
        offScale = 1.0f;
        VoidlessConfig.save();
    }

    /**
     * Applies ViewModel translation, rotation, and scale in first-person camera space.
     */
    public static void applyTransform(MatrixStack matrices, Hand hand, Arm mainArm) {
        boolean isMainHand = (hand == Hand.MAIN_HAND);
        boolean isRightArm = isMainHand ? (mainArm == Arm.RIGHT) : (mainArm == Arm.LEFT);
        float armSign = isRightArm ? 1.0f : -1.0f;

        float tx;
        float ty;
        float tz;
        float sc;
        float rx;
        float ry;
        float rz;

        if (isMainHand || mirrorOffhand) {
            tx = mainX * armSign;
            ty = mainY;
            tz = mainZ;
            sc = mainScale;
            rx = mainRotX;
            ry = mainRotY * armSign;
            rz = mainRotZ * armSign;
        } else {
            tx = offX * armSign;
            ty = offY;
            tz = offZ;
            sc = offScale;
            rx = 0.0f;
            ry = 0.0f;
            rz = 0.0f;
        }

        if (tx != 0.0f || ty != 0.0f || tz != 0.0f) {
            matrices.translate(tx, ty, tz);
        }
        if (rx != 0.0f) {
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(rx));
        }
        if (ry != 0.0f) {
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(ry));
        }
        if (rz != 0.0f) {
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(rz));
        }
        if (sc != 1.0f) {
            matrices.scale(sc, sc, sc);
        }
    }

    private static float clamp(float v, float min, float max) {
        return Math.max(min, Math.min(max, v));
    }
}
