package com.voidless.ui.hud;

import com.voidless.feature.MarkFeature;
import com.voidless.ui.animation.Easing;
import com.voidless.ui.font.SmoothFontRenderer;
import com.voidless.ui.matte.MatteUiRenderer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.Vec3d;

/**
 * Projects the active 3D WorldMark into exact 1:1 native physical screen coordinates
 * and renders a clean dark matte + calm blue (#6E9BE8) highlight beacon, vertical beam,
 * expanding placement pulse, distance badge, and optional off-screen edge indicator.
 */
public final class MarkRenderer {
    private static final int MARK_BG = 0xD8111318;

    private MarkRenderer() {}

    public static void render(DrawContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null || client.options.hudHidden) {
            return;
        }
        MarkFeature.WorldMark mark = MarkFeature.getActiveMark(client);
        if (mark == null) {
            return;
        }

        Camera camera = client.gameRenderer.getCamera();
        Vec3d camPos = camera.getCameraPos();
        double guiScale = Math.max(1.0, client.getWindow().getScaleFactor());
        int fbW = client.getWindow().getFramebufferWidth();
        int fbH = client.getWindow().getFramebufferHeight();
        float invScale = 1.0f / (float) guiScale;
        float dp = Math.max(0.85f, Math.min(1.65f, fbH / 1080.0f));

        // Orthonormal Minecraft camera basis (Forward, Right, Up)
        double yawRad = Math.toRadians(camera.getYaw());
        double pitchRad = Math.toRadians(camera.getPitch());
        double cosP = Math.cos(pitchRad);

        double fx = -Math.sin(yawRad) * cosP;
        double fy = -Math.sin(pitchRad);
        double fz =  Math.cos(yawRad) * cosP;

        double rx = -Math.cos(yawRad);
        double ry = 0.0;
        double rz = -Math.sin(yawRad);

        // U = R x F
        double ux = ry * fz - rz * fy;
        double uy = rz * fx - rx * fz;
        double uz = rx * fy - ry * fx;

        double dx = mark.x() - camPos.x;
        double dy = mark.y() - camPos.y;
        double dz = mark.z() - camPos.z;
        double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);

        double camZ = dx * fx + dy * fy + dz * fz;
        double camX = dx * rx + dy * ry + dz * rz;
        double camY = dx * ux + dy * uy + dz * uz;

        float fovDeg = MarkFeature.getLastFov();
        double tanHalfFov = Math.tan(Math.toRadians(fovDeg * 0.5));
        double aspect = fbW / (double) Math.max(1, fbH);

        float ageSec = (System.nanoTime() - mark.createdNanos()) / 1_000_000_000.0f;
        float appear = Easing.easeOutCubic(Easing.clamp01(ageSec / 0.18f));
        float pulseProg = Easing.clamp01(ageSec / 0.65f);

        // Smooth fade out during the last 1.5s if a finite duration is active
        float fadeOut = 1.0f;
        float dur = MarkFeature.getDurationSeconds();
        if (dur > 0.5f && dur - ageSec < 1.5f) {
            fadeOut = Easing.clamp01((dur - ageSec) / 1.5f);
        }
        float alpha = appear * fadeOut;
        if (alpha <= 0.01f) {
            return;
        }

        boolean inFront = camZ > 0.15;
        float sx;
        float sy;
        boolean onScreen = false;
        int margin = Math.round(40 * dp);

        if (inFront) {
            double ndcX = camX / (camZ * tanHalfFov * aspect);
            double ndcY = camY / (camZ * tanHalfFov);
            sx = (float) ((ndcX * 0.5 + 0.5) * fbW);
            sy = (float) ((0.5 - ndcY * 0.5) * fbH);
            onScreen = sx >= margin && sx <= fbW - margin && sy >= margin && sy <= fbH - margin;
        } else {
            sx = -1000.0f;
            sy = -1000.0f;
        }

        if (!onScreen && !MarkFeature.isShowOffscreenArrow()) {
            return;
        }

        String distLabel = Math.round(dist) + "m";
        int markAccent = MatteUiRenderer.accent();

        context.getMatrices().pushMatrix();
        context.getMatrices().scale(invScale, invScale);

        if (onScreen) {
            int cx = Math.round(sx);
            int cy = Math.round(sy);

            // 1. Subtle vertical highlight beam rising from the marked block
            if (MarkFeature.isShowBeam()) {
                double topDy = (mark.y() + 3.2) - camPos.y;
                double topZ = dx * fx + topDy * fy + dz * fz;
                if (topZ > 0.15) {
                    double topX = dx * rx + topDy * ry + dz * rz;
                    double topY = dx * ux + topDy * uy + dz * uz;
                    double topNdcX = topX / (topZ * tanHalfFov * aspect);
                    double topNdcY = topY / (topZ * tanHalfFov);
                    int tx = Math.round((float) ((topNdcX * 0.5 + 0.5) * fbW));
                    int ty = Math.round((float) ((0.5 - topNdcY * 0.5) * fbH));
                    int beamH = Math.max(Math.round(28 * dp), Math.min(Math.round(260 * dp), cy - ty));
                    int beamW = Math.max(2, Math.round(2.0f * dp));
                    int segs = 12;
                    for (int s = 0; s < segs; s++) {
                        float t0 = s / (float) segs;
                        float t1 = (s + 1) / (float) segs;
                        int y0 = cy - Math.round(beamH * t1);
                        int y1 = cy - Math.round(beamH * t0);
                        int xInterp = Math.round(Easing.lerp(cx, tx, (t0 + t1) * 0.5f));
                        float segAlpha = (1.0f - t0) * 0.65f * alpha;
                        context.fill(xInterp - beamW / 2, y0, xInterp - beamW / 2 + beamW, y1, Easing.withAlpha(markAccent, segAlpha));
                    }
                }
            }

            // 2. Expanding ping pulse ring on placement
            if (pulseProg < 1.0f) {
                float easeP = Easing.easeOutCubic(pulseProg);
                int ringD = Math.round(Easing.lerp(14 * dp, 56 * dp, easeP));
                float ringAlpha = (1.0f - easeP) * 0.75f * alpha;
                MatteUiRenderer.drawPanel(
                    context,
                    cx - ringD / 2,
                    cy - ringD / 2,
                    ringD,
                    ringD,
                    ringD / 2,
                    0x00000000,
                    Easing.withAlpha(markAccent, ringAlpha),
                    1.0f
                );
            }

            // 3. Crisp glowing circular/pill beacon target locked to the block
            float breathe = 0.5f + 0.5f * (float) Math.sin(ageSec * 3.8f);
            int outerD = Math.round(18 * dp);
            int innerD = Math.round(7 * dp);
            MatteUiRenderer.drawPanel(
                context,
                cx - outerD / 2,
                cy - outerD / 2,
                outerD,
                outerD,
                outerD / 2,
                Easing.withAlpha(0x111318, 0.88f * alpha),
                Easing.withAlpha(markAccent, alpha),
                1.0f
            );
            MatteUiRenderer.drawPanel(
                context,
                cx - innerD / 2,
                cy - innerD / 2,
                innerD,
                innerD,
                innerD / 2,
                Easing.withAlpha(0xEEF2F7, (0.80f + 0.20f * breathe) * alpha),
                0x00000000,
                1.0f
            );

            // 4. Compact dark matte distance pill directly above the mark
            if (MarkFeature.isShowDistance()) {
                float px = 15.0f * dp;
                int padX = Math.round(8 * dp);
                int pillW = Math.round(SmoothFontRenderer.measureWidthNative(SmoothFontRenderer.Weight.MONO, distLabel, px)) + padX * 2;
                int pillH = Math.round(24 * dp);
                int pillX = cx - pillW / 2;
                int pillY = cy - outerD / 2 - Math.round(8 * dp) - pillH;

                MatteUiRenderer.drawPanel(
                    context, pillX, pillY, pillW, pillH, 6,
                    Easing.withAlpha(MARK_BG, alpha),
                    Easing.withAlpha(markAccent, 0.85f * alpha),
                    1.0f
                );
                SmoothFontRenderer.drawNativeCentered(
                    context, SmoothFontRenderer.Weight.MONO, distLabel,
                    cx, pillY + pillH * 0.5f, px,
                    Easing.withAlpha(MatteUiRenderer.TEXT_PRIMARY, alpha)
                );
            }
        } else {
            // Off-screen edge indicator: compute direction vector on screen plane
            double dirX = camX;
            double dirY = -camY; // screen Y goes downward
            if (Math.abs(dirX) < 1e-4 && Math.abs(dirY) < 1e-4) {
                dirY = 1.0;
            }
            double len = Math.hypot(dirX, dirY);
            dirX /= len;
            dirY /= len;

            float halfW = fbW * 0.5f - margin;
            float halfH = fbH * 0.5f - margin;
            double tX = Math.abs(dirX) > 1e-5 ? halfW / Math.abs(dirX) : 1e9;
            double tY = Math.abs(dirY) > 1e-5 ? halfH / Math.abs(dirY) : 1e9;
            double t = Math.min(tX, tY);

            int ex = Math.round((float) (fbW * 0.5 + dirX * t));
            int ey = Math.round((float) (fbH * 0.5 + dirY * t));

            float px = 14.5f * dp;
            String label = MarkFeature.isShowDistance() ? distLabel : "●";
            int dotD = Math.round(7 * dp);
            int padX = Math.round(8 * dp);
            int textW = Math.round(SmoothFontRenderer.measureWidthNative(SmoothFontRenderer.Weight.MONO, label, px));
            int pillW = padX * 2 + dotD + Math.round(6 * dp) + textW;
            int pillH = Math.round(26 * dp);
            int pillX = Math.max(8, Math.min(fbW - pillW - 8, ex - pillW / 2));
            int pillY = Math.max(8, Math.min(fbH - pillH - 8, ey - pillH / 2));

            MatteUiRenderer.drawPanel(
                context, pillX, pillY, pillW, pillH, 7,
                Easing.withAlpha(MARK_BG, 0.90f * alpha),
                Easing.withAlpha(markAccent, 0.85f * alpha),
                1.0f
            );
            MatteUiRenderer.drawPanel(
                context, pillX + padX, pillY + (pillH - dotD) / 2, dotD, dotD, dotD / 2,
                Easing.withAlpha(markAccent, alpha), 0x00000000, 1.0f
            );
            SmoothFontRenderer.drawNative(
                context, SmoothFontRenderer.Weight.MONO, label,
                pillX + padX + dotD + Math.round(6 * dp), pillY + pillH * 0.5f, px,
                Easing.withAlpha(MatteUiRenderer.TEXT_PRIMARY, alpha)
            );
        }

        context.getMatrices().popMatrix();
    }
}
