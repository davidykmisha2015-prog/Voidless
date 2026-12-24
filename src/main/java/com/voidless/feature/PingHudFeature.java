package com.voidless.feature;

import com.voidless.config.VoidlessConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.PlayerListEntry;

/**
 * State holder and live latency reader for the HUD module "Ping".
 */
public final class PingHudFeature {
    public static final float DEFAULT_X = 0.014f;
    public static final float DEFAULT_Y = 0.124f;
    public static final float MIN_SCALE = 0.75f;
    public static final float MAX_SCALE = 1.50f;
    public static final float DEFAULT_OPACITY = 0.50f;

    private static boolean enabled = true;
    private static boolean showBackground = true;
    private static boolean showLabel = true;
    private static boolean showIndicator = false;
    private static boolean modernFont = false;
    private static float backgroundOpacity = DEFAULT_OPACITY;
    private static float scale = 1.0f;
    private static float posX = DEFAULT_X;
    private static float posY = DEFAULT_Y;

    private PingHudFeature() {}

    public static int getCurrentPing(MinecraftClient client) {
        if (client == null || client.player == null) {
            return 0;
        }
        ClientPlayNetworkHandler handler = client.getNetworkHandler();
        if (handler == null) {
            return 0;
        }
        PlayerListEntry entry = handler.getPlayerListEntry(client.player.getUuid());
        return entry != null ? Math.max(0, entry.getLatency()) : 0;
    }

    public static boolean isEnabled() { return enabled; }
    public static void setEnabled(boolean v) { enabled = v; }
    public static void toggle() { enabled = !enabled; VoidlessConfig.save(); }

    public static boolean isShowBackground() { return showBackground; }
    public static void setShowBackground(boolean v) { showBackground = v; }

    public static boolean isShowLabel() { return showLabel; }
    public static void setShowLabel(boolean v) { showLabel = v; }

    public static boolean isShowIndicator() { return showIndicator; }
    public static void setShowIndicator(boolean v) { showIndicator = v; }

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
