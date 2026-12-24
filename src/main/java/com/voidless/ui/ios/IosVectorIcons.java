package com.voidless.ui.ios;

import com.voidless.VoidlessClient;
import com.voidless.ui.animation.Easing;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.util.Identifier;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/**
 * Pure analytical Vector Signed Distance Field (SDF) icon renderer with
 * 4x4 stratified MSAA (16x supersampling per physical pixel) and hardware
 * GL_LINEAR filtering — razor-sharp monochrome icons at native resolution.
 */
public final class IosVectorIcons {
    public enum IconType {
        // Main Menu & Welcome
        SINGLEPLAYER,
        MULTIPLAYER,
        OPTIONS,
        QUIT,
        ARROW_RIGHT,

        // Brand & UI Chrome
        VOIDLESS_V,
        SEARCH,
        CLOSE,
        CHEVRON_DOWN,
        EDIT_HUD,

        // Sidebar Categories & Modules
        CAT_HUD,
        CAT_PVE,
        CAT_VISUALS,
        CAT_WORLD,
        MOD_FPS,
        MOD_ARMOR,
        MOD_VIEWMODEL,
        MOD_BINDS,
        MOD_RENDER,
        MOD_CPS,
        MOD_PING,
        MOD_MARK,
        MOD_THEME,
        MOD_BINDMARK,
        MOD_KEYSTROKES,
        MOD_POTION
    }

    private record VectorKey(IconType type, int physicalPx) {}

    private static final Map<VectorKey, Identifier> CACHE = new HashMap<>();
    private static final Map<IconType, Integer> ICON_COUNTER = new EnumMap<>(IconType.class);

    private IosVectorIcons() {}

    /**
     * Draws a vector icon in Minecraft GUI-scaled coordinate space.
     */
    public static void drawVectorIcon(
        DrawContext context,
        IconType type,
        int x,
        int y,
        int size,
        int argbColor
    ) {
        if (size <= 0 || ((argbColor >>> 24) & 0xFF) == 0) {
            return;
        }
        double dpiScale = Math.max(1.0, MinecraftClient.getInstance().getWindow().getScaleFactor());
        int physicalPx = Math.max(24, Math.min(256, (int) Math.round(size * dpiScale)));
        drawInternal(context, type, x, y, size, physicalPx, argbColor);
    }

    /**
     * Draws a vector icon in 1:1 native physical framebuffer pixel space (exact pixel-to-pixel sharpness).
     */
    public static void drawVectorIconNative(
        DrawContext context,
        IconType type,
        int x,
        int y,
        int physicalSize,
        int argbColor
    ) {
        if (physicalSize <= 0 || ((argbColor >>> 24) & 0xFF) == 0) {
            return;
        }
        int clampedPx = Math.max(16, Math.min(256, physicalSize));
        drawInternal(context, type, x, y, physicalSize, clampedPx, argbColor);
    }

    private static void drawInternal(
        DrawContext context,
        IconType type,
        int x,
        int y,
        int drawSize,
        int physicalPx,
        int argbColor
    ) {
        Identifier texId = getOrBuildVector(type, physicalPx);
        context.drawTexture(
            RenderPipelines.GUI_TEXTURED,
            texId,
            x,
            y,
            0.0f,
            0.0f,
            drawSize,
            drawSize,
            physicalPx,
            physicalPx,
            physicalPx,
            physicalPx,
            argbColor
        );
    }

    private static Identifier getOrBuildVector(IconType type, int px) {
        VectorKey key = new VectorKey(type, px);
        Identifier existing = CACHE.get(key);
        if (existing != null) {
            return existing;
        }

        NativeImage img = new NativeImage(px, px, true);
        final int msaa = 4;
        final float invMsaa = 1.0f / msaa;
        final float invTotal = 1.0f / (msaa * msaa);
        final float invPx2 = 2.0f / (float) px;

        for (int py = 0; py < px; py++) {
            for (int pxCoord = 0; pxCoord < px; pxCoord++) {
                float accum = 0.0f;
                for (int sy = 0; sy < msaa; sy++) {
                    float ny = (py + (sy + 0.5f) * invMsaa) * invPx2 - 1.0f;
                    for (int sx = 0; sx < msaa; sx++) {
                        float nx = (pxCoord + (sx + 0.5f) * invMsaa) * invPx2 - 1.0f;
                        accum += sampleVectorIcon(type, nx, ny);
                    }
                }
                int a = Math.round(Easing.clamp01(accum * invTotal) * 255.0f);
                img.setColorArgb(pxCoord, py, (a << 24) | 0xFFFFFF);
            }
        }

        int num = ICON_COUNTER.merge(type, 1, Integer::sum);
        Identifier id = VoidlessClient.id("vector/icon_" + type.name().toLowerCase() + "_" + px + "_" + num);
        MinecraftClient.getInstance().getTextureManager().registerTexture(
            id,
            new LinearDynamicTexture(() -> id.toString(), img)
        );
        CACHE.put(key, id);
        return id;
    }

    private static float sampleVectorIcon(IconType type, float x, float y) {
        return switch (type) {
            case SINGLEPLAYER -> sdfSingleplayer(x, y) <= 0.0f ? 1.0f : 0.0f;
            case MULTIPLAYER -> sampleMultiplayer(x, y);
            case OPTIONS -> sdfOptions(x, y) <= 0.0f ? 1.0f : 0.0f;
            case QUIT -> sdfQuit(x, y) <= 0.0f ? 1.0f : 0.0f;
            case ARROW_RIGHT -> sdfArrowRight(x, y) <= 0.0f ? 1.0f : 0.0f;
            case VOIDLESS_V -> sdfVoidlessV(x, y) <= 0.0f ? 1.0f : 0.0f;
            case SEARCH -> sdfSearch(x, y) <= 0.0f ? 1.0f : 0.0f;
            case CLOSE -> sdfClose(x, y) <= 0.0f ? 1.0f : 0.0f;
            case CHEVRON_DOWN -> sdfChevronDown(x, y) <= 0.0f ? 1.0f : 0.0f;
            case EDIT_HUD, CAT_HUD -> sdfLayout(x, y) <= 0.0f ? 1.0f : 0.0f;
            case CAT_PVE -> sdfShield(x, y) <= 0.0f ? 1.0f : 0.0f;
            case CAT_VISUALS -> sdfEye(x, y) <= 0.0f ? 1.0f : 0.0f;
            case CAT_WORLD -> sdfGlobe(x, y) <= 0.0f ? 1.0f : 0.0f;
            case MOD_FPS -> sdfGauge(x, y) <= 0.0f ? 1.0f : 0.0f;
            case MOD_ARMOR -> sdfArmorVest(x, y) <= 0.0f ? 1.0f : 0.0f;
            case MOD_VIEWMODEL -> sdfSword(x, y) <= 0.0f ? 1.0f : 0.0f;
            case MOD_BINDS -> sdfKeycap(x, y) <= 0.0f ? 1.0f : 0.0f;
            case MOD_RENDER -> sdfEyeOff(x, y) <= 0.0f ? 1.0f : 0.0f;
            case MOD_CPS -> sdfMouse(x, y) <= 0.0f ? 1.0f : 0.0f;
            case MOD_PING -> sdfSignal(x, y) <= 0.0f ? 1.0f : 0.0f;
            case MOD_MARK -> sdfPin(x, y) <= 0.0f ? 1.0f : 0.0f;
            case MOD_THEME -> sdfPalette(x, y) <= 0.0f ? 1.0f : 0.0f;
            case MOD_BINDMARK -> sdfHotbarTag(x, y) <= 0.0f ? 1.0f : 0.0f;
            case MOD_KEYSTROKES -> sdfWasd(x, y) <= 0.0f ? 1.0f : 0.0f;
            case MOD_POTION -> sdfPotion(x, y) <= 0.0f ? 1.0f : 0.0f;
        };
    }

    private static float sdfVoidlessV(float x, float y) {
        float r = 0.145f;
        float leftStroke = sdfSegment(x, y, -0.56f, -0.58f, -0.01f, 0.62f) - r;
        float rightStroke = sdfSegment(x, y, 0.21f, 0.18f, 0.58f, -0.58f) - r;
        return Math.min(leftStroke, rightStroke);
    }

    private static float sdfSingleplayer(float x, float y) {
        return sdfPerson(x, y, 0.0f, -0.35f, 0.285f, 0.62f, 0.57f, 0.54f, 0.07f);
    }

    private static float sampleMultiplayer(float x, float y) {
        float dCenter = sdfPerson(x, y, 0.0f, -0.30f, 0.225f, 0.58f, 0.43f, 0.52f, 0.055f);
        if (dCenter <= 0.0f) return 1.0f;
        if (dCenter - 0.055f <= 0.0f) return 0.0f;
        float dSide = sdfPerson(Math.abs(x), y, 0.52f, -0.19f, 0.175f, 0.49f, 0.32f, 0.44f, 0.045f);
        return dSide <= 0.0f ? 0.78f : 0.0f;
    }

    private static float sdfOptions(float x, float y) {
        float r = (float) Math.hypot(x, y);
        float angle = (float) Math.atan2(y, x);
        float sector = (float) (Math.PI / 3.0);
        float folded = (float) ((((angle + sector * 0.5) % sector) + sector) % sector - sector * 0.5);
        float rx = r * (float) Math.cos(folded);
        float ry = r * (float) Math.sin(folded);
        float dTooth = sdfRoundedBox(rx - 0.54f, ry, 0.21f, 0.145f, 0.075f);
        float dOuter = smin(r - 0.54f, dTooth, 0.045f);
        return Math.max(dOuter, -(r - 0.235f));
    }

    private static float sdfQuit(float x, float y) {
        float strokeRadius = 0.088f;
        float ay = -(y - 0.05f);
        float halfArcRad = (float) (Math.PI - Math.toRadians(38.0));
        float dArc = sdfArc(x, -ay, (float) Math.sin(halfArcRad), (float) Math.cos(halfArcRad), 0.55f, strokeRadius);
        float dBar = sdfSegment(x, y, 0.0f, -0.66f, 0.0f, -0.05f) - strokeRadius;
        return Math.min(dArc, dBar);
    }

    private static float sdfArrowRight(float x, float y) {
        float r = 0.095f;
        float dShaft = sdfSegment(x, y, -0.52f, 0.0f, 0.48f, 0.0f) - r;
        float dUpper = sdfSegment(x, y, 0.08f, -0.42f, 0.50f, 0.0f) - r;
        float dLower = sdfSegment(x, y, 0.08f, 0.42f, 0.50f, 0.0f) - r;
        return Math.min(dShaft, Math.min(dUpper, dLower));
    }

    private static float sdfSearch(float x, float y) {
        float ring = Math.abs((float) Math.hypot(x + 0.12f, y + 0.12f) - 0.40f) - 0.085f;
        float handle = sdfSegment(x, y, 0.19f, 0.19f, 0.58f, 0.58f) - 0.095f;
        return Math.min(ring, handle);
    }

    private static float sdfClose(float x, float y) {
        float r = 0.09f;
        return Math.min(
            sdfSegment(x, y, -0.42f, -0.42f, 0.42f, 0.42f) - r,
            sdfSegment(x, y, 0.42f, -0.42f, -0.42f, 0.42f) - r
        );
    }

    private static float sdfChevronDown(float x, float y) {
        float r = 0.09f;
        return Math.min(
            sdfSegment(x, y, -0.42f, -0.16f, 0.0f, 0.26f) - r,
            sdfSegment(x, y, 0.42f, -0.16f, 0.0f, 0.26f) - r
        );
    }

    private static float sdfLayout(float x, float y) {
        float tl = sdfRoundedBox(x + 0.34f, y + 0.34f, 0.23f, 0.23f, 0.08f);
        float tr = sdfRoundedBox(x - 0.34f, y + 0.34f, 0.23f, 0.23f, 0.08f);
        float bl = sdfRoundedBox(x + 0.34f, y - 0.34f, 0.23f, 0.23f, 0.08f);
        float br = sdfRoundedBox(x - 0.34f, y - 0.34f, 0.23f, 0.23f, 0.08f);
        return Math.min(Math.min(tl, tr), Math.min(bl, br));
    }

    private static float sdfShield(float x, float y) {
        float ax = Math.abs(x);
        float top = sdfSegment(ax, y, 0.0f, -0.62f, 0.52f, -0.44f) - 0.085f;
        float side = sdfSegment(ax, y, 0.52f, -0.44f, 0.46f, 0.08f) - 0.085f;
        float bottom = sdfSegment(ax, y, 0.46f, 0.08f, 0.0f, 0.62f) - 0.085f;
        return Math.min(top, Math.min(side, bottom));
    }

    private static float sdfEye(float x, float y) {
        float ax = Math.abs(x);
        float upper = Math.abs((float) Math.hypot(ax, y - 0.48f) - 0.86f) - 0.08f;
        float lower = Math.abs((float) Math.hypot(ax, y + 0.48f) - 0.86f) - 0.08f;
        float rim = Math.max(Math.min(upper, lower), ax - 0.68f);
        float pupil = (float) Math.hypot(x, y) - 0.21f;
        return Math.min(rim, pupil);
    }

    private static float sdfGlobe(float x, float y) {
        float ring = Math.abs((float) Math.hypot(x, y) - 0.60f) - 0.08f;
        float eq = Math.max(Math.abs(y) - 0.065f, (float) Math.hypot(x, y) - 0.60f);
        float mer = Math.max(Math.abs((float) Math.hypot(x * 1.9f, y) - 0.60f) - 0.075f, (float) Math.hypot(x, y) - 0.60f);
        return Math.min(ring, Math.min(eq, mer));
    }

    private static float sdfGauge(float x, float y) {
        float cy = y - 0.12f;
        float halfArc = (float) Math.toRadians(118.0);
        float arc = sdfArc(x, -cy, (float) Math.sin(halfArc), (float) Math.cos(halfArc), 0.56f, 0.085f);
        float needle = sdfSegment(x, cy, 0.0f, 0.0f, 0.34f, -0.32f) - 0.075f;
        float hub = (float) Math.hypot(x, cy) - 0.13f;
        return Math.min(arc, Math.min(needle, hub));
    }

    private static float sdfArmorVest(float x, float y) {
        float ax = Math.abs(x);
        // Clean geometric chestplate silhouette
        float torso = sdfRoundedBox(ax, y - 0.10f, 0.36f, 0.48f, 0.09f);
        float shoulder = sdfRoundedBox(ax - 0.38f, y + 0.24f, 0.22f, 0.22f, 0.09f);
        float body = smin(torso, shoulder, 0.06f);
        float collarCut = (float) Math.hypot(ax, y + 0.50f) - 0.22f;
        return Math.max(body, -collarCut);
    }

    private static float sdfSword(float x, float y) {
        // Minimalist diagonal blade + crossguard + grip
        float blade = sdfSegment(x, y, -0.18f, 0.18f, 0.56f, -0.56f) - 0.095f;
        float guard = sdfSegment(x, y, -0.38f, -0.02f, 0.02f, 0.38f) - 0.075f;
        float grip = sdfSegment(x, y, -0.22f, 0.22f, -0.54f, 0.54f) - 0.075f;
        return Math.min(blade, Math.min(guard, grip));
    }

    private static float sdfKeycap(float x, float y) {
        // Clean rounded keyboard keycap outline + inner key glyph dot/bar
        float outer = Math.abs(sdfRoundedBox(x, y, 0.58f, 0.52f, 0.16f)) - 0.075f;
        float barTop = sdfSegment(x, y, -0.22f, -0.10f, 0.22f, -0.10f) - 0.065f;
        float barBot = sdfSegment(x, y, -0.14f, 0.16f, 0.14f, 0.16f) - 0.065f;
        return Math.min(outer, Math.min(barTop, barBot));
    }

    private static float sdfEyeOff(float x, float y) {
        // Minimalist crossed-out eye for Render / Hide HUD clutter
        float eye = sdfEye(x, y);
        float slash = sdfSegment(x, y, -0.58f, 0.52f, 0.58f, -0.52f) - 0.085f;
        return Math.min(eye, slash);
    }

    private static float sdfMouse(float x, float y) {
        // Minimalist computer mouse outline + scroll wheel bar
        float body = Math.abs(sdfRoundedBox(x, y, 0.44f, 0.62f, 0.36f)) - 0.075f;
        float wheel = sdfSegment(x, y, 0.0f, -0.34f, 0.0f, -0.10f) - 0.075f;
        return Math.min(body, wheel);
    }

    private static float sdfSignal(float x, float y) {
        // Three ascending signal strength bars
        float b1 = sdfRoundedBox(x + 0.42f, y - 0.26f, 0.11f, 0.26f, 0.05f);
        float b2 = sdfRoundedBox(x,         y - 0.10f, 0.11f, 0.42f, 0.05f);
        float b3 = sdfRoundedBox(x - 0.42f, y + 0.06f, 0.11f, 0.58f, 0.05f);
        return Math.min(b1, Math.min(b2, b3));
    }

    private static float sdfPin(float x, float y) {
        // Minimalist map-pin / waypoint beacon
        float head = (float) Math.hypot(x, y + 0.20f) - 0.40f;
        float tail = sdfSegment(x, y, 0.0f, 0.08f, 0.0f, 0.62f) - 0.11f;
        float pin = smin(head, tail, 0.14f);
        float hole = (float) Math.hypot(x, y + 0.20f) - 0.15f;
        return Math.max(pin, -hole);
    }

    private static float sdfPalette(float x, float y) {
        // Minimalist color droplet / theme ring
        float outer = Math.abs((float) Math.hypot(x, y) - 0.56f) - 0.085f;
        float center = (float) Math.hypot(x, y) - 0.24f;
        return Math.min(outer, center);
    }

    private static float sdfHotbarTag(float x, float y) {
        // Minimalist hotbar row with highlighted corner key badge
        float bar = Math.abs(sdfRoundedBox(x, y, 0.66f, 0.30f, 0.11f)) - 0.07f;
        float div1 = Math.max(Math.abs(x + 0.22f) - 0.045f, Math.abs(y) - 0.26f);
        float div2 = Math.max(Math.abs(x - 0.22f) - 0.045f, Math.abs(y) - 0.26f);
        float badge = sdfRoundedBox(x + 0.44f, y + 0.06f, 0.10f, 0.10f, 0.03f);
        return Math.min(Math.min(bar, badge), Math.min(div1, div2));
    }

    private static float sdfWasd(float x, float y) {
        // Classic 4-key WASD cluster
        float kW = sdfRoundedBox(x,         y + 0.28f, 0.17f, 0.17f, 0.055f);
        float kA = sdfRoundedBox(x + 0.44f, y - 0.24f, 0.17f, 0.17f, 0.055f);
        float kS = sdfRoundedBox(x,         y - 0.24f, 0.17f, 0.17f, 0.055f);
        float kD = sdfRoundedBox(x - 0.44f, y - 0.24f, 0.17f, 0.17f, 0.055f);
        return Math.min(Math.min(kW, kA), Math.min(kS, kD));
    }

    private static float sdfPotion(float x, float y) {
        // Minimalist round-bottom potion flask silhouette
        float bulb = (float) Math.hypot(x, y - 0.20f) - 0.42f;
        float neck = sdfRoundedBox(x, y + 0.30f, 0.15f, 0.24f, 0.05f);
        float rim = sdfRoundedBox(x, y + 0.56f, 0.24f, 0.07f, 0.04f);
        return Math.min(smin(bulb, neck, 0.08f), rim);
    }

    private static float sdfPerson(
        float x, float y,
        float cx, float headY, float headR,
        float domeCenterY, float domeR, float bottomY, float cornerR
    ) {
        float dx = x - cx;
        float dHead = (float) Math.hypot(dx, y - headY) - headR;
        float dDome = (float) Math.hypot(dx, y - domeCenterY) - domeR;
        float dBottom = y - bottomY;
        float dBody = smax(dDome, dBottom, cornerR);
        return Math.min(dHead, dBody);
    }

    private static float sdfRoundedBox(float px, float py, float halfW, float halfH, float r) {
        float qx = Math.abs(px) - (halfW - r);
        float qy = Math.abs(py) - (halfH - r);
        float ox = Math.max(qx, 0.0f);
        float oy = Math.max(qy, 0.0f);
        return (float) Math.hypot(ox, oy) + Math.min(Math.max(qx, qy), 0.0f) - r;
    }

    private static float sdfSegment(float px, float py, float ax, float ay, float bx, float by) {
        float pax = px - ax;
        float pay = py - ay;
        float bax = bx - ax;
        float bay = by - ay;
        float h = Easing.clamp01((pax * bax + pay * bay) / (bax * bax + bay * bay));
        return (float) Math.hypot(pax - bax * h, pay - bay * h);
    }

    private static float sdfArc(float px, float py, float sinHalf, float cosHalf, float radius, float thickness) {
        float ax = Math.abs(px);
        if (cosHalf * ax > sinHalf * py) {
            return (float) Math.hypot(ax - sinHalf * radius, py - cosHalf * radius) - thickness;
        }
        return Math.abs((float) Math.hypot(ax, py) - radius) - thickness;
    }

    private static float smin(float a, float b, float k) {
        if (k <= 0.0f) return Math.min(a, b);
        float h = Math.max(k - Math.abs(a - b), 0.0f) / k;
        return Math.min(a, b) - h * h * k * 0.25f;
    }

    private static float smax(float a, float b, float k) {
        return -smin(-a, -b, k);
    }
}
