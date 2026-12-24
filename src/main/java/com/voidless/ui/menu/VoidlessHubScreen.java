package com.voidless.ui.menu;

import com.voidless.VoidlessClient;
import com.voidless.ui.animation.Easing;
import com.voidless.ui.font.SmoothFontRenderer;
import com.voidless.ui.ios.IosCircleButton;
import com.voidless.ui.ios.IosVectorIcons;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import org.lwjgl.glfw.GLFW;

/**
 * First-stage in-game voidless hub (opened via Right Shift).
 * Minimalist Apple iOS 18 interpretation: centered vector V logo, clean brand title,
 * and a single circular frosted gear button that opens the main client window.
 */
public final class VoidlessHubScreen extends Screen {
    private IosCircleButton settingsCircleButton;

    private long openNanos;
    private long lastFrameNanos;

    public VoidlessHubScreen() {
        super(VoidlessClient.semiboldTranslatable("voidless.menu.title"));
    }

    @Override
    protected void init() {
        super.init();
        if (openNanos == 0L) {
            openNanos = System.nanoTime();
            lastFrameNanos = openNanos;
        }
        rebuildLayout();
    }

    private void rebuildLayout() {
        int circleSize = IosCircleButton.standardDiameter(this.height);
        int btnX = (this.width - circleSize) / 2;
        int btnY = this.height / 2 + 24;

        this.settingsCircleButton = new IosCircleButton(
            btnX,
            btnY,
            circleSize,
            IosVectorIcons.IconType.OPTIONS,
            0.08f,
            0.52f,
            0.0f,
            14.0f,
            0.86f,
            () -> {
                if (this.client != null) {
                    this.client.setScreen(new VoidlessClientScreen());
                }
            }
        );
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        // Rendered smoothly in render()
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        long now = System.nanoTime();
        float dt = (now - lastFrameNanos) / 1_000_000_000.0f;
        lastFrameNanos = now;
        float elapsed = (now - openNanos) / 1_000_000_000.0f;

        float revealRaw = Easing.segment(elapsed, 0.0f, 0.36f);
        float alpha = Easing.easeOutCubic(revealRaw);
        float spring = Easing.appleSpring(revealRaw);
        float scale = Easing.lerp(0.93f, 1.0f, spring);
        float slideY = (1.0f - Easing.easeOutExpo(revealRaw)) * 10.0f;

        // Calm iOS 18 translucent backdrop over live gameplay
        context.fill(0, 0, this.width, this.height, Easing.withAlpha(0x080A12, 0.50f * alpha));

        int cx = this.width / 2;
        int cy = this.height / 2;

        // Centered Brand Mark (Variant 2 Vector Broken "V") + "voidless CLIENT"
        context.getMatrices().pushMatrix();
        context.getMatrices().translate(cx, cy - 28 + slideY);
        context.getMatrices().scale(scale, scale);

        int logoSize = 44;
        IosVectorIcons.drawVectorIcon(
            context,
            IosVectorIcons.IconType.VOIDLESS_V,
            -logoSize / 2,
            -logoSize / 2 - 14,
            logoSize,
            Easing.withAlpha(0xF5F7FC, alpha * 0.98f)
        );

        String brandPrimary = "VOIDLESS ";
        String brandSecondary = "CLIENT";
        float titleSize = 14.5f;
        float w1 = SmoothFontRenderer.measureWidthGui(SmoothFontRenderer.Weight.SEMIBOLD, brandPrimary, titleSize);
        float w2 = SmoothFontRenderer.measureWidthGui(SmoothFontRenderer.Weight.REGULAR, brandSecondary, titleSize);
        float tx = -(w1 + w2) * 0.5f;

        SmoothFontRenderer.drawGui(
            context, SmoothFontRenderer.Weight.SEMIBOLD, brandPrimary,
            tx, 22.0f, titleSize, Easing.withAlpha(0xFFFFFF, alpha * 0.96f)
        );
        SmoothFontRenderer.drawGui(
            context, SmoothFontRenderer.Weight.REGULAR, brandSecondary,
            tx + w1, 22.0f, titleSize, Easing.withAlpha(0xDCE6FF, alpha * 0.62f)
        );

        context.getMatrices().popMatrix();

        // Single circular iOS 18 Gear button below the brand
        if (settingsCircleButton != null) {
            settingsCircleButton.render(context, mouseX, mouseY, dt, elapsed);
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (settingsCircleButton != null && settingsCircleButton.mouseClicked(click.x(), click.y(), click.button())) {
            return true;
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (settingsCircleButton != null) {
            settingsCircleButton.mouseReleased();
        }
        return super.mouseReleased(click);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key();
        if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            close();
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
