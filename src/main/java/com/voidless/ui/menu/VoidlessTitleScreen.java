package com.voidless.ui.menu;

import com.voidless.VoidlessClient;
import com.voidless.ui.hello.VoidlessHelloScreen;
import com.voidless.ui.ios.IosCircleButton;
import com.voidless.ui.ios.IosVectorIcons;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.input.KeyInput;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * Minimalist iOS 18 frosted main menu with iOS 26 unlock-style radial icon fly-in
 * that plays once on initial game launch (right as the Mojang splash overlay finishes).
 */
public final class VoidlessTitleScreen extends Screen {
    private static final long SETTLED_OFFSET_NANOS = 10_000_000_000L;

    /** Ensures the entrance fly-in plays once when launching into the game. */
    private static boolean hasPlayedStartupAnimation = false;

    private final WallpaperRenderer wallpaperRenderer = new WallpaperRenderer();
    private final LockScreenClock lockScreenClock = new LockScreenClock();
    private final List<IosCircleButton> buttons = new ArrayList<>();

    private long startNanos;
    private long lastFrameNanos;
    private boolean initializedTiming;
    private boolean waitingForSplashOverlay;

    public VoidlessTitleScreen() {
        super(VoidlessClient.semiboldTranslatable("voidless.menu.title"));
    }

    @Override
    protected void init() {
        super.init();
        if (!initializedTiming) {
            long now = System.nanoTime();
            this.lastFrameNanos = now;
            this.initializedTiming = true;

            if (!hasPlayedStartupAnimation) {
                // Wait for Mojang's SplashOverlay to finish before launching the fly-in
                if (this.client != null && this.client.getOverlay() != null) {
                    this.waitingForSplashOverlay = true;
                    this.startNanos = now;
                } else {
                    beginEntranceAnimation(now);
                }
            } else {
                // Already launched once: show menu immediately settled
                this.waitingForSplashOverlay = false;
                this.startNanos = now - SETTLED_OFFSET_NANOS;
            }
        }
        rebuildLayout();
    }

    private void beginEntranceAnimation(long now) {
        hasPlayedStartupAnimation = true;
        this.waitingForSplashOverlay = false;
        this.startNanos = now;
        this.lastFrameNanos = now;
        this.wallpaperRenderer.reset();
        for (IosCircleButton button : buttons) {
            button.resetAnimation();
        }
    }

    public void restartEntranceAnimation() {
        beginEntranceAnimation(System.nanoTime());
    }

    private void rebuildLayout() {
        buttons.clear();

        int circleSize = IosCircleButton.standardDiameter(this.height);
        int gap = Math.max(10, Math.round(circleSize * 0.30f));
        int count = 4;
        int totalWidth = count * circleSize + (count - 1) * gap;

        int startX = (this.width - totalWidth) / 2;

        // Centered vertically in the middle of the screen (with safe clearance below clock)
        int clockCenterY = computeClockCenterY();
        int minButtonY = clockCenterY + 48;
        int centerButtonY = (this.height - circleSize) / 2;
        int buttonY = Math.max(minButtonY, centerButtonY);

        // Proportional radial fly-in distances (iOS 26 unlock icon fly-in choreography)
        float outerFlyX = Math.max(68.0f, this.width * 0.14f);
        float innerFlyX = Math.max(24.0f, this.width * 0.048f);
        float outerFlyY = Math.max(58.0f, this.height * 0.18f);
        float innerFlyY = Math.max(76.0f, this.height * 0.23f);

        // 1. Singleplayer (Outer-left)
        buttons.add(new IosCircleButton(
            startX,
            buttonY,
            circleSize,
            IosVectorIcons.IconType.SINGLEPLAYER,
            0.22f,
            0.78f,
            -outerFlyX,
            outerFlyY,
            1.52f,
            () -> {
                if (this.client != null) {
                    this.client.setScreen(new SelectWorldScreen(this));
                }
            }
        ));

        // 2. Multiplayer (Inner-left)
        buttons.add(new IosCircleButton(
            startX + (circleSize + gap),
            buttonY,
            circleSize,
            IosVectorIcons.IconType.MULTIPLAYER,
            0.15f,
            0.74f,
            -innerFlyX,
            innerFlyY,
            1.38f,
            () -> {
                if (this.client != null) {
                    this.client.setScreen(new MultiplayerScreen(this));
                }
            }
        ));

        // 3. Options (Inner-right)
        buttons.add(new IosCircleButton(
            startX + (circleSize + gap) * 2,
            buttonY,
            circleSize,
            IosVectorIcons.IconType.OPTIONS,
            0.18f,
            0.74f,
            innerFlyX,
            innerFlyY,
            1.38f,
            () -> {
                if (this.client != null) {
                    this.client.setScreen(new OptionsScreen(this, this.client.options));
                }
            }
        ));

        // 4. Quit Game (Outer-right)
        buttons.add(new IosCircleButton(
            startX + (circleSize + gap) * 3,
            buttonY,
            circleSize,
            IosVectorIcons.IconType.QUIT,
            0.25f,
            0.78f,
            outerFlyX,
            outerFlyY,
            1.52f,
            () -> {
                if (this.client != null) {
                    this.client.scheduleStop();
                }
            }
        ));
    }

    private int computeClockCenterY() {
        return Math.max(58, Math.min(126, Math.round(this.height * 0.24f)));
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        // Rendered seamlessly by WallpaperRenderer
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        long now = System.nanoTime();
        float dt = (now - lastFrameNanos) / 1_000_000_000.0f;
        lastFrameNanos = now;

        // Trigger the startup fly-in the exact moment Mojang's splash overlay finishes
        if (waitingForSplashOverlay) {
            if (this.client == null || this.client.getOverlay() == null) {
                beginEntranceAnimation(now);
            }
        }

        float elapsed = waitingForSplashOverlay
            ? 0.0f
            : (now - startNanos) / 1_000_000_000.0f;

        // 1. Smoothly blurred custom Apple wallpaper (already visible behind fading Mojang splash,
        //    then settles smoothly from 1.095x -> 1.035x with zero black flash)
        wallpaperRenderer.render(
            context,
            this.width,
            this.height,
            mouseX,
            mouseY,
            dt,
            elapsed
        );

        // 2. Clean iOS 18 Lock Screen Date & Clock
        lockScreenClock.render(
            context,
            this.textRenderer,
            this.width,
            computeClockCenterY(),
            this.height,
            elapsed
        );

        // 3. Four minimalist iOS 18 frosted circular buttons with iOS 26 fly-in entrance
        for (IosCircleButton button : buttons) {
            button.render(context, mouseX, mouseY, dt, elapsed);
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (waitingForSplashOverlay) {
            return false;
        }
        for (IosCircleButton button : buttons) {
            if (button.mouseClicked(click.x(), click.y(), click.button())) {
                return true;
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseReleased(Click click) {
        for (IosCircleButton button : buttons) {
            button.mouseReleased();
        }
        return super.mouseReleased(click);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (input.key() == GLFW.GLFW_KEY_R && !waitingForSplashOverlay) {
            restartEntranceAnimation();
            return true;
        }
        if (input.key() == GLFW.GLFW_KEY_H && (input.modifiers() & GLFW.GLFW_MOD_SHIFT) != 0 && this.client != null) {
            hasPlayedStartupAnimation = false;
            VoidlessHelloScreen.resetSessionFlag();
            this.client.setScreen(new VoidlessHelloScreen());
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
