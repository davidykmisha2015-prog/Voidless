package com.voidless.ui.menu;

import com.voidless.VoidlessClient;
import com.voidless.ui.animation.Easing;
import com.voidless.ui.font.SmoothFontRenderer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Minimalist iOS / macOS Lock Screen clock and localized date centerpiece.
 */
public final class LockScreenClock {
    private static final Identifier CLOCK_DIGITS_TEXTURE = VoidlessClient.id("textures/gui/clock_digits.png");
    private static final int ATLAS_WIDTH = 1760;
    private static final int ATLAS_HEIGHT = 240;
    private static final int CELL_WIDTH = 160;
    private static final int CELL_HEIGHT = 240;

    private String cachedLanguageCode = "";
    private Locale cachedLocale = Locale.forLanguageTag("uk-UA");
    private DateTimeFormatter cachedDateFormatter;

    public void render(
        DrawContext context,
        TextRenderer textRenderer,
        int screenWidth,
        int centerY,
        int screenHeight,
        float elapsedSeconds
    ) {
        float rawProg = Easing.segment(elapsedSeconds, 0.06f, 0.76f);
        if (rawProg <= 0.001f) {
            return;
        }

        // iOS 26 unlock depth swoop: clock flies smoothly in from slightly foreground-top
        float posSpring = Easing.appleSpring(rawProg);
        float revealEase = Easing.easeOutExpo(rawProg);
        float alpha = Easing.easeOutCubic(Easing.clamp01(rawProg * 2.1f));
        float slideY = -(1.0f - posSpring) * 22.0f;
        float scale = Easing.lerp(1.16f, 1.0f, Easing.lerp(revealEase, posSpring, 0.30f));

        LocalDateTime now = LocalDateTime.now();
        String timeStr = String.format("%02d:%02d", now.getHour(), now.getMinute());
        String dateStr = formatLocalizedDate(now);

        // Bold Lock Screen proportions matching reference layout
        int digitHeight = Math.max(54, Math.min(82, Math.round(screenHeight * 0.235f)));
        int digitCellW = Math.round(digitHeight * (CELL_WIDTH / (float) CELL_HEIGHT));
        int digitAdvance = Math.round(digitCellW * 0.78f);
        int colonAdvance = Math.round(digitCellW * 0.42f);

        int totalClockWidth = digitAdvance * 4 + colonAdvance;
        float clockOriginX = (screenWidth - totalClockWidth) * 0.5f;
        float clockOriginY = centerY - digitHeight * 0.5f;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(screenWidth * 0.5f, centerY + slideY);
        context.getMatrices().scale(scale, scale);
        context.getMatrices().translate(-screenWidth * 0.5f, -centerY);

        // 1. Clean Apple Lock Screen Date Header directly above the clock (native smooth TrueType)
        float dateSize = Math.max(12.5f, Math.min(16.5f, digitHeight * 0.22f));
        float dateY = clockOriginY - 12.0f;

        SmoothFontRenderer.drawGuiCentered(
            context, SmoothFontRenderer.Weight.SEMIBOLD, dateStr,
            screenWidth * 0.5f, dateY + 0.8f, dateSize,
            Easing.withAlpha(0x040814, alpha * 0.42f)
        );
        SmoothFontRenderer.drawGuiCentered(
            context, SmoothFontRenderer.Weight.SEMIBOLD, dateStr,
            screenWidth * 0.5f, dateY, dateSize,
            Easing.withAlpha(0xEAEFF8, alpha * 0.92f)
        );

        // 2. Giant Bold iOS 18 Lock Screen Clock Numerals (HH:mm)
        float cursorX = clockOriginX;
        for (int i = 0; i < timeStr.length(); i++) {
            char ch = timeStr.charAt(i);
            int glyphIndex = (ch == ':') ? 10 : (ch - '0');
            if (glyphIndex < 0 || glyphIndex > 10) continue;

            int adv = (ch == ':') ? colonAdvance : digitAdvance;
            int drawX = Math.round(cursorX + (adv - digitCellW) * 0.5f);
            int drawY = Math.round(clockOriginY);

            float u = glyphIndex * CELL_WIDTH;

            context.drawTexture(
                RenderPipelines.GUI_TEXTURED,
                CLOCK_DIGITS_TEXTURE,
                drawX,
                drawY,
                u,
                0.0f,
                digitCellW,
                digitHeight,
                CELL_WIDTH,
                CELL_HEIGHT,
                ATLAS_WIDTH,
                ATLAS_HEIGHT,
                Easing.withAlpha(0xFFFFFF, alpha * 0.96f)
            );

            cursorX += adv;
        }

        context.getMatrices().popMatrix();
    }

    private String formatLocalizedDate(LocalDateTime now) {
        String langCode = MinecraftClient.getInstance().getLanguageManager().getLanguage();
        if (!langCode.equals(cachedLanguageCode) || cachedDateFormatter == null) {
            cachedLanguageCode = langCode;
            if (langCode.startsWith("uk")) {
                cachedLocale = Locale.forLanguageTag("uk-UA");
            } else if (langCode.startsWith("en")) {
                cachedLocale = Locale.ENGLISH;
            } else {
                cachedLocale = Locale.forLanguageTag(langCode.replace('_', '-'));
            }
            String pattern = cachedLocale.getLanguage().equals("en") ? "EEEE, MMMM d" : "EEEE, d MMMM";
            cachedDateFormatter = DateTimeFormatter.ofPattern(pattern, cachedLocale);
        }

        String formatted = now.format(cachedDateFormatter);
        if (formatted.isEmpty()) {
            return formatted;
        }
        return Character.toUpperCase(formatted.charAt(0)) + formatted.substring(1);
    }
}
