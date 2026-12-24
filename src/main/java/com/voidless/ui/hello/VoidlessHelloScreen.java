package com.voidless.ui.hello;

import com.voidless.VoidlessClient;
import com.voidless.config.VoidlessConfig;
import com.voidless.ui.animation.Easing;
import com.voidless.ui.font.SmoothFontRenderer;
import com.voidless.ui.ios.IosCircleButton;
import com.voidless.ui.ios.IosVectorIcons;
import com.voidless.ui.menu.VoidlessTitleScreen;
import com.voidless.ui.menu.WallpaperRenderer;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import org.lwjgl.glfw.GLFW;

/**
 * First-launch Apple "hello" welcome screen for voidless.
 *
 * Waits for Minecraft's Mojang splash overlay to finish, then writes the legendary
 * cursive "hello" stroke-by-stroke across the blurred wallpaper, reveals the minimalist
 * circular Apple continue button, and transitions seamlessly into VoidlessTitleScreen
 * where the iOS 26 icon fly-in immediately plays.
 */
public final class VoidlessHelloScreen extends Screen {
    private static final float WRITE_DELAY = 0.22f;
    private static final float WRITE_DURATION = 2.25f;
    private static final float EXIT_DURATION = 0.46f;

    /** Shows the "hello" welcome screen once on every game launch (in-memory per session). */
    private static boolean shownThisSession = false;

    private final WallpaperRenderer wallpaperRenderer = new WallpaperRenderer();
    private final HelloStrokeRenderer helloRenderer = new HelloStrokeRenderer();

    private IosCircleButton continueButton;

    private long startNanos;
    private long lastFrameNanos;
    private boolean initializedTiming;
    private boolean waitingForSplashOverlay;

    private boolean exiting;
    private long exitStartNanos;

    public VoidlessHelloScreen() {
        super(VoidlessClient.semiboldTranslatable("voidless.hello.title"));
    }

    @Override
    protected void init() {
        super.init();
        if (!initializedTiming) {
            long now = System.nanoTime();
            this.lastFrameNanos = now;
            this.initializedTiming = true;

            if (this.client != null && this.client.getOverlay() != null) {
                this.waitingForSplashOverlay = true;
                this.startNanos = now;
            } else {
                beginHelloAnimation(now);
            }
        }
        rebuildLayout();
    }

    private void beginHelloAnimation(long now) {
        this.waitingForSplashOverlay = false;
        this.exiting = false;
        this.startNanos = now;
        this.lastFrameNanos = now;
        this.wallpaperRenderer.reset();
        this.helloRenderer.reset();
        if (this.continueButton != null) {
            this.continueButton.resetAnimation();
        }
    }

    private void rebuildLayout() {
        int btnSize = IosCircleButton.standardDiameter(this.height);
        int btnX = (this.width - btnSize) / 2;
        int btnY = Math.round(this.height * 0.77f) - btnSize / 2;

        // Minimalist circular iOS 18 "Continue ->" button revealed right as "hello" finishes writing
        this.continueButton = new IosCircleButton(
            btnX,
            btnY,
            btnSize,
            IosVectorIcons.IconType.ARROW_RIGHT,
            2.18f,
            0.70f,
            0.0f,
            20.0f,
            0.86f,
            this::triggerExitToMenu
        );
    }

    public static boolean hasShownThisSession() {
        return shownThisSession;
    }

    public static void resetSessionFlag() {
        shownThisSession = false;
    }

    private void triggerExitToMenu() {
        if (exiting || waitingForSplashOverlay) {
            return;
        }
        shownThisSession = true;
        VoidlessConfig.markHelloCompleted();
        this.exiting = true;
        this.exitStartNanos = System.nanoTime();
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        // Rendered continuously via WallpaperRenderer
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        long now = System.nanoTime();
        float dt = (now - lastFrameNanos) / 1_000_000_000.0f;
        lastFrameNanos = now;

        if (waitingForSplashOverlay) {
            if (this.client == null || this.client.getOverlay() == null) {
                beginHelloAnimation(now);
            }
        }

        float elapsed = waitingForSplashOverlay ? 0.0f : (now - startNanos) / 1_000_000_000.0f;

        // Handle smooth exit dissolve into the main menu
        float exitAlpha = 1.0f;
        float exitShiftY = 0.0f;
        float exitScale = 1.0f;
        if (exiting) {
            float exitProg = Easing.clamp01(((now - exitStartNanos) / 1_000_000_000.0f) / EXIT_DURATION);
            if (exitProg >= 1.0f) {
                if (this.client != null) {
                    // Hand off seamlessly into VoidlessTitleScreen (triggers iOS 26 icon fly-in!)
                    this.client.setScreen(new VoidlessTitleScreen());
                }
                return;
            }
            float ease = Easing.easeOutCubic(exitProg);
            exitAlpha = 1.0f - ease;
            exitShiftY = -ease * 18.0f;
            exitScale = Easing.lerp(1.0f, 1.05f, ease);
        }

        // 1. Continuous blurred blue wave wallpaper
        wallpaperRenderer.render(
            context,
            this.width,
            this.height,
            mouseX,
            mouseY,
            dt,
            elapsed
        );

        if (waitingForSplashOverlay) {
            return;
        }

        // 2. Iconic Apple cursive "hello" calligraphic handwriting animation
        float rawWrite = Easing.segment(elapsed, WRITE_DELAY, WRITE_DURATION);
        // Smooth organic calligraphy tempo (gentle ease-in, flowing mid-word, graceful flourish)
        float writeProg = Easing.lerp(rawWrite, Easing.easeInOutSine(rawWrite), 0.55f);
        float helloRevealAlpha = Easing.easeOutCubic(Easing.clamp01(rawWrite * 6.0f)) * exitAlpha;

        // Size proportionally to screen height so aspect ratio stays compact & crisp on any monitor
        int helloHeight = Math.max(76, Math.min(136, Math.round(this.height * 0.32f)));
        int helloWidth = Math.round(helloHeight * (HelloStrokeRenderer.LOGICAL_WIDTH / (float) HelloStrokeRenderer.LOGICAL_HEIGHT));
        helloWidth = Math.min(helloWidth, Math.round(this.width * 0.68f));
        int helloCenterX = this.width / 2;
        int helloCenterY = this.height / 2 - 6;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(helloCenterX, helloCenterY + exitShiftY);
        context.getMatrices().scale(exitScale, exitScale);
        context.getMatrices().translate(-helloCenterX, -helloCenterY);

        helloRenderer.render(
            context,
            helloCenterX,
            helloCenterY,
            helloWidth,
            writeProg,
            helloRevealAlpha
        );

        // Subtle "voidless" subtitle fading in softly beneath "hello"
        float subProg = Easing.segment(elapsed, 2.02f, 0.72f);
        if (subProg > 0.001f) {
            float subEase = Easing.easeOutExpo(subProg);
            float subAlpha = Easing.easeOutCubic(subProg) * exitAlpha * 0.72f;
            float subSlide = (1.0f - subEase) * 10.0f;

            String subText = SmoothFontRenderer.tr("voidless.hello.welcome");
            float subY = helloCenterY + helloHeight * 0.46f + subSlide;

            SmoothFontRenderer.drawGuiCentered(
                context, SmoothFontRenderer.Weight.REGULAR, subText,
                this.width * 0.5f, subY, 11.5f,
                Easing.withAlpha(0xEAF2FF, subAlpha)
            );
        }

        context.getMatrices().popMatrix();

        // 3. Minimalist circular Apple "->" continue button
        if (continueButton != null && !exiting) {
            continueButton.render(context, mouseX, mouseY, dt, elapsed);

            // Soft hint beneath the button
            float hintProg = Easing.segment(elapsed, 2.48f, 0.65f);
            if (hintProg > 0.001f) {
                String hint = SmoothFontRenderer.tr("voidless.hello.continue");
                float hy = Math.round(this.height * 0.77f) + 31.0f;
                SmoothFontRenderer.drawGuiCentered(
                    context, SmoothFontRenderer.Weight.REGULAR, hint,
                    this.width * 0.5f, hy, 10.0f,
                    Easing.withAlpha(0xDCE8FF, Easing.easeOutCubic(hintProg) * 0.58f)
                );
            }
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (waitingForSplashOverlay || exiting) {
            return false;
        }
        if (continueButton != null && continueButton.mouseClicked(click.x(), click.y(), click.button())) {
            return true;
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (continueButton != null) {
            continueButton.mouseReleased();
        }
        return super.mouseReleased(click);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (waitingForSplashOverlay || exiting) {
            return false;
        }
        int key = input.key();
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER || key == GLFW.GLFW_KEY_SPACE) {
            float elapsed = (System.nanoTime() - startNanos) / 1_000_000_000.0f;
            if (elapsed >= 1.8f) {
                triggerExitToMenu();
                return true;
            }
        } else if (key == GLFW.GLFW_KEY_R) {
            beginHelloAnimation(System.nanoTime());
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
