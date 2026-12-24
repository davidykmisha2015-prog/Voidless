package com.voidless.ui.ios;

import com.voidless.ui.animation.Easing;
import com.voidless.ui.animation.SpringValue;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;

/**
 * Minimalist circular iOS 18 frosted action button with pure analytical vector SDF
 * icon rendering, iOS 26 radial fly-in choreography, and spring hover/press feedback.
 */
public final class IosCircleButton {
    private final int x;
    private final int y;
    private final int diameter;
    private final IosVectorIcons.IconType iconType;
    private final Runnable onPress;

    // iOS 26 radial fly-in trajectory parameters
    private final float entranceDelay;
    private final float entranceDuration;
    private final float flyStartOffsetX;
    private final float flyStartOffsetY;
    private final float flyStartScale;

    private final SpringValue hoverSpring = new SpringValue(0.0f, 260.0f, 25.0f);
    private final SpringValue pressSpring = new SpringValue(0.0f, 380.0f, 28.0f);
    private final SpringValue scaleSpring = new SpringValue(1.0f, 380.0f, 26.0f);
    private boolean hovered;
    private boolean pressed;

    public static int standardDiameter(int screenHeight) {
        int size = Math.max(36, Math.min(44, Math.round(screenHeight * 0.115f)));
        return (size % 2 != 0) ? size + 1 : size;
    }

    public IosCircleButton(
        int x,
        int y,
        int diameter,
        IosVectorIcons.IconType iconType,
        float entranceDelay,
        float entranceDuration,
        float flyStartOffsetX,
        float flyStartOffsetY,
        float flyStartScale,
        Runnable onPress
    ) {
        this.x = x;
        this.y = y;
        this.diameter = diameter;
        this.iconType = iconType;
        this.entranceDelay = entranceDelay;
        this.entranceDuration = entranceDuration;
        this.flyStartOffsetX = flyStartOffsetX;
        this.flyStartOffsetY = flyStartOffsetY;
        this.flyStartScale = flyStartScale;
        this.onPress = onPress;
    }

    public void resetAnimation() {
        hoverSpring.snap(0.0f);
        pressSpring.snap(0.0f);
        scaleSpring.snap(1.0f);
        hovered = false;
        pressed = false;
    }

    public boolean contains(double mouseX, double mouseY) {
        double cx = x + diameter * 0.5;
        double cy = y + diameter * 0.5;
        double dx = mouseX - cx;
        double dy = mouseY - cy;
        double r = diameter * 0.5;
        return dx * dx + dy * dy <= r * r;
    }

    public void render(
        DrawContext context,
        int mouseX,
        int mouseY,
        float dt,
        float screenElapsed
    ) {
        float rawProgress = Easing.segment(screenElapsed, entranceDelay, entranceDuration);
        if (rawProgress <= 0.001f) {
            hovered = false;
            return;
        }

        // iOS 26 unlock fly-in: icons swoop radially from foreground perspective into place
        float posSpring = Easing.appleSpring(rawProgress);
        float scaleEase = Easing.easeOutExpo(rawProgress);
        float alpha = Easing.easeOutCubic(Easing.clamp01(rawProgress * 2.4f));

        float flyX = (1.0f - posSpring) * flyStartOffsetX;
        float flyY = (1.0f - posSpring) * flyStartOffsetY;
        float entranceScale = Easing.lerp(flyStartScale, 1.0f, Easing.lerp(scaleEase, posSpring, 0.35f));

        hovered = rawProgress > 0.65f && contains(mouseX, mouseY);

        hoverSpring.setTarget(hovered ? 1.0f : 0.0f);
        pressSpring.setTarget(pressed ? 1.0f : 0.0f);
        scaleSpring.setTarget(pressed ? 0.91f : (hovered ? 1.06f : 1.0f));

        hoverSpring.update(dt);
        pressSpring.update(dt);
        scaleSpring.update(dt);

        float hoverAmt = hoverSpring.get();
        float pressAmt = pressSpring.get();
        float finalScale = entranceScale * scaleSpring.get();
        float offsetX = flyX;
        float offsetY = -hoverAmt * 1.6f + flyY;

        float cx = x + diameter * 0.5f + offsetX;
        float cy = y + diameter * 0.5f + offsetY;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(cx, cy);
        context.getMatrices().scale(finalScale, finalScale);
        context.getMatrices().translate(-x - diameter * 0.5f, -y - diameter * 0.5f);

        IosMaterialRenderer.drawFrostedCircle(
            context,
            x,
            y,
            diameter,
            alpha,
            hoverAmt,
            pressAmt
        );

        int iconSize = Math.round(diameter * 0.48f);
        // Keep exact center symmetry (match parity with diameter)
        if ((diameter - iconSize) % 2 != 0) {
            iconSize--;
        }
        int ix = x + (diameter - iconSize) / 2;
        int iy = y + (diameter - iconSize) / 2;
        int iconColor = Easing.withAlpha(0xF5F7FC, alpha * (0.88f + 0.12f * hoverAmt));

        IosVectorIcons.drawVectorIcon(context, iconType, ix, iy, iconSize, iconColor);

        context.getMatrices().popMatrix();
    }

    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && contains(mouseX, mouseY)) {
            pressed = true;
            scaleSpring.impulse(-1.6f);
            MinecraftClient.getInstance().getSoundManager().play(
                PositionedSoundInstance.ui(SoundEvents.UI_BUTTON_CLICK, 1.1f)
            );
            if (onPress != null) {
                onPress.run();
            }
            return true;
        }
        return false;
    }

    public void mouseReleased() {
        pressed = false;
    }
}
