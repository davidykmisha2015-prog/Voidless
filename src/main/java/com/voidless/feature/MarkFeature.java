package com.voidless.feature;

import com.voidless.config.VoidlessConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.entity.Entity;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/**
 * State holder & raycast logic for the Voidless PvE module: "Mark".
 * Pressing a single keybind (default V) marks the targeted block/location in the world
 * and highlights it with a clean glowing beacon, distance readout, and optional off-screen arrow.
 */
public final class MarkFeature {
    public static final float MIN_RANGE = 32.0f;
    public static final float MAX_RANGE = 256.0f;
    public static final float MIN_DURATION = 0.0f;   // 0 = stays until cleared or moved
    public static final float MAX_DURATION = 120.0f;

    public record WorldMark(
        double x,
        double y,
        double z,
        String dimensionKey,
        long createdNanos
    ) {}

    private static boolean enabled = true;
    private static boolean showDistance = true;
    private static boolean showBeam = true;
    private static boolean showOffscreenArrow = true;
    private static float maxRange = 128.0f;
    private static float durationSeconds = 30.0f;

    private static WorldMark activeMark = null;
    private static float lastCapturedFov = 70.0f;

    private MarkFeature() {}

    /**
     * Places a mark at the block the player is looking at (or clears it if sneaking / re-marking same spot).
     */
    public static void triggerMark(MinecraftClient client) {
        if (!enabled || client == null || client.player == null || client.world == null) {
            return;
        }
        // Sneak + Mark key clears the active mark immediately
        if (client.player.isSneaking() && activeMark != null) {
            clearMark();
            client.getSoundManager().play(PositionedSoundInstance.ui(SoundEvents.UI_BUTTON_CLICK, 0.85f));
            return;
        }

        Entity camEntity = client.getCameraEntity();
        if (camEntity == null) {
            camEntity = client.player;
        }

        Vec3d start = camEntity.getCameraPosVec(1.0f);
        Vec3d look = camEntity.getRotationVec(1.0f);
        Vec3d end = start.add(look.multiply(maxRange));

        BlockHitResult hit = client.world.raycast(new RaycastContext(
            start,
            end,
            RaycastContext.ShapeType.OUTLINE,
            RaycastContext.FluidHandling.NONE,
            camEntity
        ));

        double mx;
        double my;
        double mz;
        if (hit != null && hit.getType() == HitResult.Type.BLOCK) {
            BlockPos bp = hit.getBlockPos();
            mx = bp.getX() + 0.5;
            my = bp.getY() + 1.02;
            mz = bp.getZ() + 0.5;
        } else {
            // If pointing into open air, mark a clean spot at half range along sightline
            Vec3d fallback = start.add(look.multiply(Math.min(48.0, maxRange * 0.5)));
            mx = fallback.x;
            my = fallback.y;
            mz = fallback.z;
        }

        String dimKey = client.world.getRegistryKey().getValue().toString();
        // Clicking mark again on the exact same spot toggles it off cleanly
        if (activeMark != null
            && dimKey.equals(activeMark.dimensionKey())
            && Math.hypot(mx - activeMark.x(), mz - activeMark.z()) < 1.1
            && Math.abs(my - activeMark.y()) < 1.3) {
            clearMark();
            client.getSoundManager().play(PositionedSoundInstance.ui(SoundEvents.UI_BUTTON_CLICK, 0.85f));
            return;
        }

        activeMark = new WorldMark(mx, my, mz, dimKey, System.nanoTime());
        client.getSoundManager().play(PositionedSoundInstance.ui(SoundEvents.UI_BUTTON_CLICK, 1.55f));
    }

    public static WorldMark getActiveMark(MinecraftClient client) {
        if (!enabled || activeMark == null || client == null || client.world == null) {
            return null;
        }
        String currentDim = client.world.getRegistryKey().getValue().toString();
        if (!currentDim.equals(activeMark.dimensionKey())) {
            return null;
        }
        if (durationSeconds > 0.5f) {
            float ageSec = (System.nanoTime() - activeMark.createdNanos()) / 1_000_000_000.0f;
            if (ageSec >= durationSeconds) {
                activeMark = null;
                return null;
            }
        }
        return activeMark;
    }

    public static void clearMark() {
        activeMark = null;
    }

    public static void setLastFov(float fov) {
        if (fov > 5.0f && fov < 175.0f) {
            lastCapturedFov = fov;
        }
    }

    public static float getLastFov() {
        return lastCapturedFov;
    }

    public static boolean isEnabled() { return enabled; }
    public static void setEnabled(boolean v) { enabled = v; }
    public static void toggle() { enabled = !enabled; VoidlessConfig.save(); }

    public static boolean isShowDistance() { return showDistance; }
    public static void setShowDistance(boolean v) { showDistance = v; }

    public static boolean isShowBeam() { return showBeam; }
    public static void setShowBeam(boolean v) { showBeam = v; }

    public static boolean isShowOffscreenArrow() { return showOffscreenArrow; }
    public static void setShowOffscreenArrow(boolean v) { showOffscreenArrow = v; }

    public static float getMaxRange() { return maxRange; }
    public static void setMaxRange(float v) { maxRange = Math.max(MIN_RANGE, Math.min(MAX_RANGE, v)); }

    public static float getDurationSeconds() { return durationSeconds; }
    public static void setDurationSeconds(float v) { durationSeconds = Math.max(MIN_DURATION, Math.min(MAX_DURATION, v)); }
}
