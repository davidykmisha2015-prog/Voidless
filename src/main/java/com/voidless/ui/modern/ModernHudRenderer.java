package com.voidless.ui.modern;

import com.voidless.feature.BindMarkFeature;
import com.voidless.feature.ModernUiFeature;
import com.voidless.ui.animation.Easing;
import com.voidless.ui.font.SmoothFontRenderer;
import com.voidless.ui.hud.HudWidgetsRenderer;
import com.voidless.ui.matte.MatteUiRenderer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;

/**
 * Minimalist dark matte Modern HUD rendered in 1:1 native physical pixels
 * while scaling directly with Minecraft's GUI Scale setting (Розмір інтерфейсу).
 */
public final class ModernHudRenderer {
    private static final int TRACK_FILL    = 0xEB111318;
    private static final int XP_GREEN      = 0xFF8CD65A;
    private static final int HP_RED        = 0xFFD9434F;
    private static final int HP_TRAIL      = 0xFFEE868E;
    private static final int HP_ABSORPTION = 0xFFE2B449;
    private static final int HUNGER_BROWN  = 0xFFA26B41;
    private static final int AIR_CYAN      = 0xFF5DA8E8;

    private static float animatedSlot = 0.0f;
    private static float animatedXp = 0.0f;
    private static float animatedHealth = 1.0f;
    private static float damageTrailHealth = 1.0f;
    private static float animatedHunger = 1.0f;
    private static long lastFrameNanos = System.nanoTime();

    private ModernHudRenderer() {}

    public static void render(DrawContext context) {
        if (!ModernUiFeature.isEnabled()) {
            return;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        PlayerEntity player = client.player;
        if (player == null || client.world == null || client.options.hudHidden || player.isSpectator()) {
            return;
        }

        long now = System.nanoTime();
        float dt = Math.min(0.05f, Math.max(0.0005f, (now - lastFrameNanos) / 1_000_000_000.0f));
        lastFrameNanos = now;

        double guiScale = Math.max(1.0, client.getWindow().getScaleFactor());
        int fbW = client.getWindow().getFramebufferWidth();
        int fbH = client.getWindow().getFramebufferHeight();
        float invScale = 1.0f / (float) guiScale;

        // Scale directly with Minecraft's GUI Scale (1 GUI unit = u physical pixels)
        // while keeping crisp 1:1 native physical rendering (zero pixelation)
        float u = (float) guiScale;

        int slotSize = Math.round(20.0f * u);
        int barW = slotSize * 9;
        int barH = Math.round(21.0f * u);
        int barX = (fbW - barW) / 2;
        int bottomMargin = Math.round(6.0f * u);
        int barY = fbH - bottomMargin - barH;

        // Smooth native-FPS animations
        int selectedSlot = player.getInventory().getSelectedSlot();
        animatedSlot += (selectedSlot - animatedSlot) * Math.min(1.0f, dt * 22.0f);
        if (Math.abs(selectedSlot - animatedSlot) < 0.005f) {
            animatedSlot = selectedSlot;
        }

        float targetXp = Easing.clamp01(player.experienceProgress);
        animatedXp += (targetXp - animatedXp) * Math.min(1.0f, dt * 14.0f);

        float maxHp = Math.max(1.0f, player.getMaxHealth());
        float targetHp = Easing.clamp01(player.getHealth() / maxHp);
        animatedHealth += (targetHp - animatedHealth) * Math.min(1.0f, dt * 16.0f);
        if (damageTrailHealth < targetHp) {
            damageTrailHealth = targetHp;
        } else {
            damageTrailHealth += (targetHp - damageTrailHealth) * Math.min(1.0f, dt * 4.5f);
        }

        float targetHunger = Easing.clamp01(player.getHungerManager().getFoodLevel() / 20.0f);
        animatedHunger += (targetHunger - animatedHunger) * Math.min(1.0f, dt * 14.0f);

        boolean survival = !player.getAbilities().creativeMode && !player.isSpectator();

        // PASS 1: 1:1 Native Physical Pixel Bars & Typography
        context.getMatrices().pushMatrix();
        context.getMatrices().scale(invScale, invScale);

        if (ModernUiFeature.isHotbarActive()) {
            renderHotbar(context, player, barX, barY, barW, barH, slotSize, u);
        }

        if (survival) {
            int xpH = Math.round(8.0f * u);
            int rowGap = Math.max(2, Math.round(3.0f * u));
            int xpY = barY - rowGap - xpH;

            if (ModernUiFeature.isHotbarActive()) {
                renderXpBar(context, client.textRenderer, player, barX, xpY, barW, xpH, u);
            }

            if (ModernUiFeature.isAnyStatusBarActive()) {
                // Thicker, bold HP & Hunger bars (11 GUI units tall, scaling directly with GUI Scale)
                int statusH = Math.round(11.0f * u);
                int statusY = (ModernUiFeature.isHotbarActive() ? xpY : barY) - rowGap - statusH;
                renderHealthAndHunger(context, client.textRenderer, player, barX, statusY, barW, statusH, u);
            }
        }

        context.getMatrices().popMatrix();

        // PASS 2: Real 3D Hotbar Items centered cleanly in each slot
        if (ModernUiFeature.isHotbarActive()) {
            renderHotbarItems(context, client.textRenderer, player, barX, barY, barH, slotSize, guiScale, u);

            // PASS 3: BindMark keycap overlays above hotbar items
            if (BindMarkFeature.isEnabled()) {
                context.getMatrices().pushMatrix();
                context.getMatrices().scale(invScale, invScale);
                HudWidgetsRenderer.renderModernBindMarks(context, client, player, barX, barY, slotSize, u);
                context.getMatrices().popMatrix();
            }
        }
    }

    private static void renderHotbar(
        DrawContext context,
        PlayerEntity player,
        int barX, int barY, int barW, int barH,
        int slotSize,
        float u
    ) {
        int rad = Math.max(3, Math.round(3.2f * u));

        // Single clean dark matte rounded bar
        MatteUiRenderer.drawPanel(context, barX, barY, barW, barH, rad, TRACK_FILL, MatteUiRenderer.BORDER_SUBTLE, 1.0f);

        // Smooth-sliding rounded accent selection outline (2px crisp border)
        int accent = MatteUiRenderer.accent();
        int selX = Math.round(barX + animatedSlot * slotSize);
        MatteUiRenderer.drawPanel(context, selX, barY, slotSize, barH, rad, 0x00000000, accent, 1.0f);
        MatteUiRenderer.drawPanel(context, selX + 1, barY + 1, slotSize - 2, barH - 2, Math.max(2, rad - 1), Easing.withAlpha(accent, 0.10f), accent, 1.0f);

        // Offhand slot to the left when holding an offhand item
        if (!player.getOffHandStack().isEmpty()) {
            int offGap = Math.round(4.0f * u);
            int offX = barX - offGap - slotSize;
            MatteUiRenderer.drawPanel(context, offX, barY, slotSize, barH, rad, TRACK_FILL, MatteUiRenderer.BORDER_SUBTLE, 1.0f);
        }
    }

    private static void renderXpBar(
        DrawContext context,
        TextRenderer tr,
        PlayerEntity player,
        int x, int y, int w, int h,
        float u
    ) {
        int rad = Math.max(2, Math.round(2.4f * u));
        MatteUiRenderer.drawPanel(context, x, y, w, h, rad, TRACK_FILL, MatteUiRenderer.BORDER_SUBTLE, 1.0f);

        int fillW = Math.round(w * animatedXp);
        if (fillW >= rad * 2) {
            MatteUiRenderer.drawPanel(context, x, y, fillW, h, rad, XP_GREEN, 0x00000000, 1.0f);
        } else if (fillW > 2) {
            MatteUiRenderer.drawPanel(context, x, y, fillW, h, Math.max(2, fillW / 2), XP_GREEN, 0x00000000, 1.0f);
        }

        if (player.experienceLevel > 0) {
            String lvl = String.valueOf(player.experienceLevel);
            float fontPx = Math.max(10.0f, 7.4f * u);
            float tw = SmoothFontRenderer.measureWidthNative(SmoothFontRenderer.Weight.MONO, lvl, fontPx);
            SmoothFontRenderer.drawNative(
                context, SmoothFontRenderer.Weight.MONO, lvl,
                x + w - Math.round(3.5f * u) - tw,
                y + h * 0.5f,
                fontPx, MatteUiRenderer.TEXT_PRIMARY
            );
        }
    }

    private static void renderHealthAndHunger(
        DrawContext context,
        TextRenderer tr,
        PlayerEntity player,
        int barX, int statusY, int barW, int statusH,
        float u
    ) {
        int gap = Math.max(3, Math.round(3.5f * u));
        int halfW = (barW - gap) / 2;
        int rad = Math.max(2, Math.round(2.8f * u));

        // LEFT: Thicker Solid Red Health Bar (HP)
        if (ModernUiFeature.isHealthActive()) {
            int hpX = barX;
            MatteUiRenderer.drawPanel(context, hpX, statusY, halfW, statusH, rad, TRACK_FILL, MatteUiRenderer.BORDER_SUBTLE, 1.0f);

            int trailW = Math.round(halfW * damageTrailHealth);
            if (trailW > 2) {
                MatteUiRenderer.drawPanel(context, hpX, statusY, trailW, statusH, Math.min(rad, trailW / 2), HP_TRAIL, 0x00000000, 1.0f);
            }

            int hpW = Math.round(halfW * animatedHealth);
            if (hpW > 2) {
                MatteUiRenderer.drawPanel(context, hpX, statusY, hpW, statusH, Math.min(rad, hpW / 2), HP_RED, 0x00000000, 1.0f);
            }

            float absorption = player.getAbsorptionAmount();
            if (absorption > 0.0f) {
                float absRatio = Easing.clamp01(absorption / Math.max(1.0f, player.getMaxHealth()));
                int absW = Math.max(4, Math.round((halfW - 4) * absRatio));
                int absH = Math.max(2, Math.round(1.5f * u));
                context.fill(hpX + 2, statusY + 1, hpX + 2 + absW, statusY + 1 + absH, HP_ABSORPTION);
            }

            if (ModernUiFeature.isShowValues()) {
                int curHp = (int) Math.ceil(player.getHealth());
                int maxHp = (int) Math.ceil(player.getMaxHealth());
                String label = absorption > 0.0f ? (curHp + "+" + (int) Math.ceil(absorption)) : (curHp + "/" + maxHp);
                float fontPx = Math.max(10.0f, 8.4f * u);
                float tw = SmoothFontRenderer.measureWidthNative(SmoothFontRenderer.Weight.MONO, label, fontPx);
                SmoothFontRenderer.drawNative(
                    context, SmoothFontRenderer.Weight.MONO, label,
                    hpX + halfW - Math.round(4.0f * u) - tw,
                    statusY + statusH * 0.5f,
                    fontPx, MatteUiRenderer.TEXT_PRIMARY
                );
            }
        }

        // RIGHT: Thicker Solid Brown Hunger Bar (Food)
        if (ModernUiFeature.isHungerActive()) {
            int foodX = barX + barW - halfW;
            MatteUiRenderer.drawPanel(context, foodX, statusY, halfW, statusH, rad, TRACK_FILL, MatteUiRenderer.BORDER_SUBTLE, 1.0f);

            int foodW = Math.round(halfW * animatedHunger);
            if (foodW > 2) {
                MatteUiRenderer.drawPanel(context, foodX, statusY, foodW, statusH, Math.min(rad, foodW / 2), HUNGER_BROWN, 0x00000000, 1.0f);
            }

            if (ModernUiFeature.isShowValues()) {
                int food = player.getHungerManager().getFoodLevel();
                String label = food + "/20";
                float fontPx = Math.max(10.0f, 8.4f * u);
                float tw = SmoothFontRenderer.measureWidthNative(SmoothFontRenderer.Weight.MONO, label, fontPx);
                SmoothFontRenderer.drawNative(
                    context, SmoothFontRenderer.Weight.MONO, label,
                    foodX + halfW - Math.round(4.0f * u) - tw,
                    statusY + statusH * 0.5f,
                    fontPx, MatteUiRenderer.TEXT_PRIMARY
                );
            }

            // Slim air bar above Hunger when underwater
            int air = player.getAir();
            int maxAir = Math.max(1, player.getMaxAir());
            if (air < maxAir) {
                int airH = Math.max(2, Math.round(2.0f * u));
                int airY = statusY - Math.max(2, Math.round(2.0f * u)) - airH;
                MatteUiRenderer.drawPanel(context, foodX, airY, halfW, airH, 1, TRACK_FILL, MatteUiRenderer.BORDER_SUBTLE, 1.0f);
                int airW = Math.round((halfW - 2) * Easing.clamp01(air / (float) maxAir));
                if (airW > 0) {
                    context.fill(foodX + 1, airY + 1, foodX + 1 + airW, airY + airH - 1, AIR_CYAN);
                }
            }
        }
    }

    private static void renderHotbarItems(
        DrawContext context,
        TextRenderer tr,
        PlayerEntity player,
        int barX, int barY, int barH,
        int slotSize,
        double guiScale,
        float u
    ) {
        // Exact 1.0x vanilla item size relative to Minecraft's GUI scale
        for (int i = 0; i < 9; i++) {
            ItemStack stack = player.getInventory().getStack(i);
            if (stack.isEmpty()) continue;

            float cx = barX + i * slotSize + slotSize * 0.5f;
            float cy = barY + barH * 0.5f;
            drawCenteredItem(context, tr, stack, cx, cy, guiScale);
        }

        ItemStack offhand = player.getOffHandStack();
        if (!offhand.isEmpty()) {
            int offGap = Math.round(4.0f * u);
            int offX = barX - offGap - slotSize;
            drawCenteredItem(context, tr, offhand, offX + slotSize * 0.5f, barY + barH * 0.5f, guiScale);
        }
    }

    private static void drawCenteredItem(
        DrawContext context,
        TextRenderer tr,
        ItemStack stack,
        float centerPhysX,
        float centerPhysY,
        double guiScale
    ) {
        int guiX = Math.round((float) (centerPhysX / guiScale)) - 8;
        int guiY = Math.round((float) (centerPhysY / guiScale)) - 8;
        context.drawItem(stack, guiX, guiY);
        context.drawStackOverlay(tr, stack, guiX, guiY);
    }
}
