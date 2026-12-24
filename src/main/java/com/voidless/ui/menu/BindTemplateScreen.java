package com.voidless.ui.menu;

import com.voidless.VoidlessClient;
import com.voidless.config.VoidlessConfig;
import com.voidless.feature.BindTemplateFeature;
import com.voidless.ui.animation.Easing;
import com.voidless.ui.font.SmoothFontRenderer;
import com.voidless.ui.ios.IosVectorIcons;
import com.voidless.ui.matte.MatteUiRenderer;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.util.InputUtil;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Pure dark matte BindTemplate Manager & Keybind Editor rendered in 1:1 physical pixels.
 * Lets players create named bind groups, switch between them in one click, capture
 * current controls, search keybinds, and rebind any keyboard or mouse button live.
 */
public final class BindTemplateScreen extends Screen {
    private static final float OPEN_DURATION = 0.14f;

    private final Screen parent;

    private String searchQuery = "";
    private boolean searchFocused = false;
    private String newTemplateName = "";
    private boolean nameFocused = false;
    private String listeningKeyId = null;

    private float listScroll = 0.0f;
    private float maxListScroll = 0.0f;
    private long openNanos;

    // Layout geometry (1:1 physical pixels)
    private double guiScale = 1.0;
    private float dp = 1.0f;
    private int fbW, fbH;
    private int winX, winY, winW, winH;
    private int sideW, topBarH;
    private int mainX, mainY, mainW, mainH;
    private int searchX, searchY, searchW, searchH;
    private int closeX, closeY, closeSize;
    private int nameInputX, nameInputY, nameInputW, nameInputH;
    private int createBtnX, createBtnY, createBtnW, createBtnH;
    private int captureX, captureY, captureW, captureH;

    public BindTemplateScreen(Screen parent) {
        super(VoidlessClient.semiboldTranslatable("voidless.module.bind_template.name"));
        this.parent = parent;
        BindTemplateFeature.ensurePopulated();
    }

    @Override
    protected void init() {
        super.init();
        if (openNanos == 0L) {
            openNanos = System.nanoTime();
        }
        computeLayout();
    }

    private void computeLayout() {
        if (this.client != null && this.client.getWindow() != null) {
            guiScale = Math.max(1.0, this.client.getWindow().getScaleFactor());
            fbW = this.client.getWindow().getFramebufferWidth();
            fbH = this.client.getWindow().getFramebufferHeight();
        } else {
            guiScale = 1.0;
            fbW = Math.max(800, this.width);
            fbH = Math.max(500, this.height);
        }

        dp = Math.max(0.85f, Math.min(1.65f, fbH / 1080.0f));
        winW = Math.min(fbW - 64, Math.max(680, Math.round(960 * dp)));
        winH = Math.min(fbH - 64, Math.max(440, Math.round(600 * dp)));
        winX = (fbW - winW) / 2;
        winY = (fbH - winH) / 2;

        sideW = Math.round(256 * dp);
        topBarH = Math.round(64 * dp);
        mainX = winX + sideW;
        mainY = winY + topBarH;
        mainW = winW - sideW;
        mainH = winH - topBarH;

        int pad = Math.round(16 * dp);
        int ctrlH = Math.round(38 * dp);
        int ctrlY = winY + (topBarH - ctrlH) / 2;

        closeSize = ctrlH;
        closeX = winX + winW - pad - closeSize;
        closeY = ctrlY;

        searchX = mainX + pad;
        searchY = ctrlY;
        searchH = ctrlH;
        searchW = Math.max(160, closeX - searchX - Math.round(12 * dp));

        int sidePad = Math.round(14 * dp);
        int sideInnerW = sideW - sidePad * 2;
        captureH = Math.round(38 * dp);
        captureW = sideInnerW;
        captureX = winX + sidePad;
        captureY = winY + winH - Math.round(14 * dp) - captureH;

        createBtnH = Math.round(36 * dp);
        createBtnW = Math.round(38 * dp);
        nameInputH = createBtnH;
        nameInputW = sideInnerW - createBtnW - Math.round(8 * dp);
        nameInputX = winX + sidePad;
        nameInputY = captureY - Math.round(10 * dp) - nameInputH;
        createBtnX = nameInputX + nameInputW + Math.round(8 * dp);
        createBtnY = nameInputY;
    }

    private List<KeyBinding> getFilteredBindings() {
        List<KeyBinding> out = new ArrayList<>();
        if (this.client == null || this.client.options == null || this.client.options.allKeys == null) {
            return out;
        }
        String q = searchQuery.trim().toLowerCase(Locale.ROOT);
        for (KeyBinding kb : this.client.options.allKeys) {
            if (q.isEmpty()) {
                out.add(kb);
            } else {
                String label = Text.translatable(kb.getId()).getString().toLowerCase(Locale.ROOT);
                String idLower = kb.getId().toLowerCase(Locale.ROOT);
                if (label.contains(q) || idLower.contains(q)) {
                    out.add(kb);
                }
            }
        }
        return out;
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        // Pure flat dark scrim drawn inside render()
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        computeLayout();

        float elapsed = (System.nanoTime() - openNanos) / 1_000_000_000.0f;
        float openProg = Easing.easeOutCubic(Easing.segment(elapsed, 0.0f, OPEN_DURATION));
        float openScale = Easing.lerp(0.98f, 1.0f, openProg);

        int mx = (int) Math.round(mouseX * guiScale);
        int my = (int) Math.round(mouseY * guiScale);
        float invScale = 1.0f / (float) guiScale;

        context.fill(0, 0, this.width, this.height, Easing.withAlpha(0x090B0F, 0.62f * openProg));

        context.getMatrices().pushMatrix();
        context.getMatrices().scale(invScale, invScale);

        float cx = fbW * 0.5f;
        float cy = fbH * 0.5f;
        context.getMatrices().pushMatrix();
        context.getMatrices().translate(cx, cy);
        context.getMatrices().scale(openScale, openScale);
        context.getMatrices().translate(-cx, -cy);

        MatteUiRenderer.drawPanel(
            context, winX, winY, winW, winH, 12,
            MatteUiRenderer.SURFACE_BASE, MatteUiRenderer.BORDER_SUBTLE, openProg
        );

        renderTemplatesSidebar(context, mx, my, openProg);
        MatteUiRenderer.drawVLine(context, mainX, winY + 1, winY + winH - 1, openProg);

        renderTopBar(context, mx, my, openProg);
        MatteUiRenderer.drawHLine(context, mainX + 1, winX + winW - 1, mainY, openProg);

        renderKeybindsList(context, mx, my, openProg);

        context.getMatrices().popMatrix();
        context.getMatrices().popMatrix();
    }

    private void renderTemplatesSidebar(DrawContext context, int mx, int my, float alpha) {
        int iconSize = Math.round(22 * dp);
        int iconX = winX + Math.round(18 * dp);
        int iconY = winY + (topBarH - iconSize) / 2;
        IosVectorIcons.drawVectorIconNative(
            context, IosVectorIcons.IconType.MOD_BINDS,
            iconX, iconY, iconSize,
            Easing.withAlpha(MatteUiRenderer.accent(), alpha)
        );
        SmoothFontRenderer.drawNative(
            context, SmoothFontRenderer.Weight.SEMIBOLD, SmoothFontRenderer.tr("voidless.module.bind_template.name"),
            iconX + iconSize + Math.round(10 * dp), winY + topBarH * 0.5f,
            22.0f * dp, Easing.withAlpha(MatteUiRenderer.TEXT_PRIMARY, alpha)
        );

        MatteUiRenderer.drawHLine(context, winX + 14, winX + sideW - 14, mainY, alpha);

        // Template groups list
        List<BindTemplateFeature.Template> list = BindTemplateFeature.getTemplates();
        String activeName = BindTemplateFeature.getActiveTemplateName();

        int pad = Math.round(14 * dp);
        int rowH = Math.round(42 * dp);
        int gap = Math.round(6 * dp);
        int ix = winX + pad;
        int iw = sideW - pad * 2;
        int listTop = mainY + Math.round(14 * dp);
        int listBottom = nameInputY - Math.round(12 * dp);

        context.enableScissor(winX + 1, listTop, mainX - 1, listBottom);
        for (int i = 0; i < list.size(); i++) {
            BindTemplateFeature.Template t = list.get(i);
            int iy = listTop + i * (rowH + gap);
            if (iy > listBottom) break;

            boolean selected = t.name.equals(activeName);
            boolean hovered = isInside(mx, my, ix, iy, iw, rowH);

            if (selected) {
                MatteUiRenderer.drawPanel(
                    context, ix, iy, iw, rowH, 8,
                    MatteUiRenderer.SURFACE_ELEVATED, MatteUiRenderer.accent(), alpha
                );
                context.fill(ix + 1, iy + 9, ix + 3, iy + rowH - 9, Easing.withAlpha(MatteUiRenderer.accent(), alpha));
            } else if (hovered) {
                MatteUiRenderer.drawPanel(
                    context, ix, iy, iw, rowH, 8,
                    MatteUiRenderer.SURFACE_HOVER, MatteUiRenderer.BORDER_SUBTLE, alpha
                );
            } else {
                MatteUiRenderer.drawPanel(
                    context, ix, iy, iw, rowH, 8,
                    MatteUiRenderer.SURFACE_ELEVATED, MatteUiRenderer.BORDER_SUBTLE, alpha * 0.72f
                );
            }

            SmoothFontRenderer.drawNative(
                context,
                selected ? SmoothFontRenderer.Weight.SEMIBOLD : SmoothFontRenderer.Weight.REGULAR,
                t.name,
                ix + Math.round(14 * dp), iy + rowH * 0.5f,
                19.0f * dp,
                Easing.withAlpha(selected ? MatteUiRenderer.TEXT_PRIMARY : MatteUiRenderer.TEXT_SECONDARY, alpha)
            );

            // Delete button on hover when more than 1 template exists
            if (list.size() > 1 && (hovered || selected)) {
                int delSize = Math.round(24 * dp);
                int delX = ix + iw - Math.round(8 * dp) - delSize;
                int delY = iy + (rowH - delSize) / 2;
                boolean delHover = isInside(mx, my, delX, delY, delSize, delSize);
                if (delHover) {
                    MatteUiRenderer.drawPanel(context, delX, delY, delSize, delSize, 5, MatteUiRenderer.SURFACE_ACTIVE, 0x00000000, alpha);
                }
                IosVectorIcons.drawVectorIconNative(
                    context, IosVectorIcons.IconType.CLOSE,
                    delX + (delSize - 10) / 2, delY + (delSize - 10) / 2, 10,
                    Easing.withAlpha(delHover ? 0xFFD9434F : MatteUiRenderer.TEXT_MUTED, alpha)
                );
            }
        }
        context.disableScissor();

        // Create New Template input + '+' button
        boolean inputHover = isInside(mx, my, nameInputX, nameInputY, nameInputW, nameInputH);
        int inputBorder = nameFocused ? MatteUiRenderer.accent()
            : (inputHover ? MatteUiRenderer.BORDER_STRONG : MatteUiRenderer.BORDER_SUBTLE);
        MatteUiRenderer.drawPanel(context, nameInputX, nameInputY, nameInputW, nameInputH, 7, MatteUiRenderer.SURFACE_ELEVATED, inputBorder, alpha);

        String displayNew = newTemplateName.isEmpty()
            ? SmoothFontRenderer.tr("voidless.binds.new_placeholder")
            : newTemplateName + (nameFocused && (System.currentTimeMillis() / 500) % 2 == 0 ? "|" : "");
        int nameColor = newTemplateName.isEmpty()
            ? Easing.withAlpha(MatteUiRenderer.TEXT_MUTED, alpha)
            : Easing.withAlpha(MatteUiRenderer.TEXT_PRIMARY, alpha);

        context.enableScissor(nameInputX + 8, nameInputY, nameInputX + nameInputW - 8, nameInputY + nameInputH);
        SmoothFontRenderer.drawNative(
            context, SmoothFontRenderer.Weight.REGULAR, displayNew,
            nameInputX + 10, nameInputY + nameInputH * 0.5f, 17.0f * dp, nameColor
        );
        context.disableScissor();

        boolean createHover = isInside(mx, my, createBtnX, createBtnY, createBtnW, createBtnH);
        MatteUiRenderer.drawPanel(
            context, createBtnX, createBtnY, createBtnW, createBtnH, 7,
            createHover ? MatteUiRenderer.accentHover() : MatteUiRenderer.accent(),
            0x00000000, alpha
        );
        SmoothFontRenderer.drawNativeCentered(
            context, SmoothFontRenderer.Weight.SEMIBOLD, "+",
            createBtnX + createBtnW * 0.5f, createBtnY + createBtnH * 0.5f,
            22.0f * dp, Easing.withAlpha(MatteUiRenderer.accentContrastText(), alpha)
        );

        // Capture current game controls button
        boolean capHover = isInside(mx, my, captureX, captureY, captureW, captureH);
        MatteUiRenderer.drawPanel(
            context, captureX, captureY, captureW, captureH, 7,
            capHover ? MatteUiRenderer.SURFACE_HOVER : MatteUiRenderer.SURFACE_ELEVATED,
            capHover ? MatteUiRenderer.BORDER_STRONG : MatteUiRenderer.BORDER_SUBTLE,
            alpha
        );
        SmoothFontRenderer.drawNativeCentered(
            context, SmoothFontRenderer.Weight.SEMIBOLD, SmoothFontRenderer.tr("voidless.binds.capture"),
            captureX + captureW * 0.5f, captureY + captureH * 0.5f,
            17.0f * dp, Easing.withAlpha(MatteUiRenderer.TEXT_SECONDARY, alpha)
        );
    }

    private void renderTopBar(DrawContext context, int mx, int my, float alpha) {
        boolean searchHover = isInside(mx, my, searchX, searchY, searchW, searchH);
        int searchBorder = searchFocused ? MatteUiRenderer.accent()
            : (searchHover ? MatteUiRenderer.BORDER_STRONG : MatteUiRenderer.BORDER_SUBTLE);
        MatteUiRenderer.drawPanel(context, searchX, searchY, searchW, searchH, 8, MatteUiRenderer.SURFACE_ELEVATED, searchBorder, alpha);

        int sIcon = Math.round(16 * dp);
        IosVectorIcons.drawVectorIconNative(
            context, IosVectorIcons.IconType.SEARCH,
            searchX + 12, searchY + (searchH - sIcon) / 2, sIcon,
            Easing.withAlpha(searchFocused ? MatteUiRenderer.TEXT_PRIMARY : MatteUiRenderer.TEXT_MUTED, alpha)
        );

        String displayQuery = searchQuery.isEmpty()
            ? SmoothFontRenderer.tr("voidless.binds.search")
            : searchQuery + (searchFocused && (System.currentTimeMillis() / 500) % 2 == 0 ? "|" : "");
        int queryColor = searchQuery.isEmpty()
            ? Easing.withAlpha(MatteUiRenderer.TEXT_MUTED, alpha)
            : Easing.withAlpha(MatteUiRenderer.TEXT_PRIMARY, alpha);

        context.enableScissor(searchX + 34, searchY, searchX + searchW - 14, searchY + searchH);
        SmoothFontRenderer.drawNative(
            context, SmoothFontRenderer.Weight.REGULAR, displayQuery,
            searchX + 36, searchY + searchH * 0.5f, 18.5f * dp, queryColor
        );
        context.disableScissor();

        boolean closeHover = isInside(mx, my, closeX, closeY, closeSize, closeSize);
        MatteUiRenderer.drawPanel(
            context, closeX, closeY, closeSize, closeSize, 8,
            closeHover ? MatteUiRenderer.SURFACE_HOVER : MatteUiRenderer.SURFACE_ELEVATED,
            closeHover ? MatteUiRenderer.BORDER_STRONG : MatteUiRenderer.BORDER_SUBTLE,
            alpha
        );
        IosVectorIcons.drawVectorIconNative(
            context, IosVectorIcons.IconType.CLOSE,
            closeX + (closeSize - 14) / 2, closeY + (closeSize - 14) / 2, 14,
            Easing.withAlpha(closeHover ? MatteUiRenderer.TEXT_PRIMARY : MatteUiRenderer.TEXT_SECONDARY, alpha)
        );
    }

    private void renderKeybindsList(DrawContext context, int mx, int my, float alpha) {
        List<KeyBinding> bindings = getFilteredBindings();
        BindTemplateFeature.Template active = BindTemplateFeature.getActiveTemplate();

        int pad = Math.round(16 * dp);
        int rowH = Math.round(42 * dp);
        int gap = Math.round(6 * dp);
        int viewTop = mainY + 1;
        int viewH = mainH - 2;
        int totalH = pad * 2 + bindings.size() * (rowH + gap);
        maxListScroll = Math.max(0.0f, totalH - viewH);
        listScroll = Math.max(0.0f, Math.min(maxListScroll, listScroll));

        context.enableScissor(mainX + 1, viewTop, mainX + mainW - 1, viewTop + viewH);

        if (bindings.isEmpty()) {
            SmoothFontRenderer.drawNativeCentered(
                context, SmoothFontRenderer.Weight.REGULAR, SmoothFontRenderer.tr("voidless.ui.no_results"),
                mainX + mainW * 0.5f, mainY + mainH * 0.5f,
                20.0f * dp, Easing.withAlpha(MatteUiRenderer.TEXT_MUTED, alpha)
            );
            context.disableScissor();
            return;
        }

        int rx = mainX + pad;
        int rw = mainW - pad * 2 - Math.round(6 * dp);
        int keyBtnW = Math.round(142 * dp);
        int keyBtnH = Math.round(30 * dp);

        for (int i = 0; i < bindings.size(); i++) {
            int ry = Math.round(mainY + pad + i * (rowH + gap) - listScroll);
            if (ry + rowH < viewTop || ry > viewTop + viewH) {
                continue;
            }

            KeyBinding kb = bindings.get(i);
            String keyId = kb.getId();
            boolean listening = keyId.equals(listeningKeyId);
            boolean rowHover = isInside(mx, my, rx, ry, rw, rowH);

            MatteUiRenderer.drawPanel(
                context, rx, ry, rw, rowH, 8,
                (rowHover || listening) ? MatteUiRenderer.SURFACE_HOVER : MatteUiRenderer.SURFACE_ELEVATED,
                listening ? MatteUiRenderer.accent() : MatteUiRenderer.BORDER_SUBTLE,
                alpha
            );

            String actionLabel = Text.translatable(keyId).getString();
            SmoothFontRenderer.drawNative(
                context, SmoothFontRenderer.Weight.REGULAR, actionLabel,
                rx + Math.round(14 * dp), ry + rowH * 0.5f,
                18.0f * dp, Easing.withAlpha(MatteUiRenderer.TEXT_PRIMARY, alpha)
            );

            int kx = rx + rw - Math.round(8 * dp) - keyBtnW;
            int ky = ry + (rowH - keyBtnH) / 2;
            boolean keyHover = isInside(mx, my, kx, ky, keyBtnW, keyBtnH);

            String keyText = listening
                ? SmoothFontRenderer.tr("voidless.binds.press_key")
                : BindTemplateFeature.formatKeyLabel(BindTemplateFeature.getBindInTemplate(active, kb));

            int accent = MatteUiRenderer.accent();
            MatteUiRenderer.drawPanel(
                context, kx, ky, keyBtnW, keyBtnH, 6,
                listening ? Easing.withAlpha(accent, 0.16f) : (keyHover ? MatteUiRenderer.SURFACE_ACTIVE : MatteUiRenderer.SURFACE_BASE),
                listening ? accent : (keyHover ? MatteUiRenderer.BORDER_STRONG : MatteUiRenderer.BORDER_SUBTLE),
                alpha
            );
            SmoothFontRenderer.drawNativeCentered(
                context, SmoothFontRenderer.Weight.MONO, keyText,
                kx + keyBtnW * 0.5f, ky + keyBtnH * 0.5f,
                16.0f * dp, Easing.withAlpha(listening ? accent : MatteUiRenderer.TEXT_PRIMARY, alpha)
            );
        }

        // Minimal scrollbar indicator
        if (maxListScroll > 1.0f) {
            int sbW = Math.max(3, Math.round(4 * dp));
            int sbX = mainX + mainW - Math.round(8 * dp) - sbW;
            int trackH = viewH - pad * 2;
            int thumbH = Math.max(Math.round(32 * dp), Math.round(trackH * (viewH / (float) totalH)));
            int thumbY = viewTop + pad + Math.round((trackH - thumbH) * (listScroll / maxListScroll));
            MatteUiRenderer.drawPanel(context, sbX, thumbY, sbW, thumbH, sbW / 2, MatteUiRenderer.BORDER_STRONG, 0x00000000, alpha);
        }

        context.disableScissor();
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        computeLayout();
        double mx = click.x() * guiScale;
        double my = click.y() * guiScale;
        int btn = click.button();

        // If listening for a keybind, capture ANY mouse button!
        if (listeningKeyId != null) {
            InputUtil.Key mouseKey = InputUtil.Type.MOUSE.createFromCode(btn);
            BindTemplateFeature.setBindInTemplate(
                BindTemplateFeature.getActiveTemplateName(),
                listeningKeyId,
                mouseKey.getTranslationKey()
            );
            listeningKeyId = null;
            playClick();
            return true;
        }

        if (btn == 0 && isInside(mx, my, closeX, closeY, closeSize, closeSize)) {
            playClick();
            close();
            return true;
        }

        if (btn == 0 && isInside(mx, my, searchX, searchY, searchW, searchH)) {
            searchFocused = true;
            nameFocused = false;
            return true;
        }
        if (btn == 0 && isInside(mx, my, nameInputX, nameInputY, nameInputW, nameInputH)) {
            nameFocused = true;
            searchFocused = false;
            return true;
        }
        searchFocused = false;
        nameFocused = false;

        if (btn == 0 && isInside(mx, my, createBtnX, createBtnY, createBtnW, createBtnH)) {
            BindTemplateFeature.createTemplate(newTemplateName);
            newTemplateName = "";
            playClick();
            return true;
        }

        if (btn == 0 && isInside(mx, my, captureX, captureY, captureW, captureH)) {
            BindTemplateFeature.captureCurrentIntoTemplate(BindTemplateFeature.getActiveTemplateName());
            playClick();
            return true;
        }

        // Template list selection & deletion
        List<BindTemplateFeature.Template> list = BindTemplateFeature.getTemplates();
        int pad = Math.round(14 * dp);
        int rowH = Math.round(42 * dp);
        int gap = Math.round(6 * dp);
        int ix = winX + pad;
        int iw = sideW - pad * 2;
        int listTop = mainY + Math.round(14 * dp);
        int listBottom = nameInputY - Math.round(12 * dp);

        if (btn == 0 && my >= listTop && my <= listBottom && mx >= ix && mx <= ix + iw) {
            for (int i = 0; i < list.size(); i++) {
                int iy = listTop + i * (rowH + gap);
                if (isInside(mx, my, ix, iy, iw, rowH)) {
                    BindTemplateFeature.Template t = list.get(i);
                    int delSize = Math.round(24 * dp);
                    int delX = ix + iw - Math.round(8 * dp) - delSize;
                    int delY = iy + (rowH - delSize) / 2;
                    if (list.size() > 1 && isInside(mx, my, delX, delY, delSize, delSize)) {
                        BindTemplateFeature.deleteTemplate(t.name);
                        playClick();
                        return true;
                    }
                    BindTemplateFeature.selectAndApplyTemplate(t.name);
                    playClick();
                    return true;
                }
            }
        }

        // Keybinds list click-to-rebind
        if (btn == 0 && isInside(mx, my, mainX + 1, mainY + 1, mainW - 2, mainH - 2)) {
            List<KeyBinding> bindings = getFilteredBindings();
            int bPad = Math.round(16 * dp);
            int bRowH = Math.round(42 * dp);
            int bGap = Math.round(6 * dp);
            int rx = mainX + bPad;
            int rw = mainW - bPad * 2 - Math.round(6 * dp);
            for (int i = 0; i < bindings.size(); i++) {
                int ry = Math.round(mainY + bPad + i * (bRowH + bGap) - listScroll);
                if (isInside(mx, my, rx, ry, rw, bRowH)) {
                    listeningKeyId = bindings.get(i).getId();
                    playClick();
                    return true;
                }
            }
        }

        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (maxListScroll > 0.0f) {
            listScroll = Math.max(0.0f, Math.min(maxListScroll, listScroll - (float) verticalAmount * Math.round(38 * dp)));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key();

        if (listeningKeyId != null) {
            if (key == GLFW.GLFW_KEY_ESCAPE) {
                listeningKeyId = null;
                return true;
            }
            String boundKey = (key == GLFW.GLFW_KEY_DELETE || key == GLFW.GLFW_KEY_BACKSPACE)
                ? InputUtil.UNKNOWN_KEY.getTranslationKey()
                : InputUtil.Type.KEYSYM.createFromCode(key).getTranslationKey();
            BindTemplateFeature.setBindInTemplate(
                BindTemplateFeature.getActiveTemplateName(),
                listeningKeyId,
                boundKey
            );
            listeningKeyId = null;
            playClick();
            return true;
        }

        if (key == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }
        if (nameFocused) {
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                BindTemplateFeature.createTemplate(newTemplateName);
                newTemplateName = "";
                playClick();
                return true;
            }
            if (key == GLFW.GLFW_KEY_BACKSPACE && !newTemplateName.isEmpty()) {
                newTemplateName = newTemplateName.substring(0, newTemplateName.length() - 1);
                return true;
            }
            return true;
        }
        if (key == GLFW.GLFW_KEY_BACKSPACE && !searchQuery.isEmpty()) {
            searchQuery = searchQuery.substring(0, searchQuery.length() - 1);
            listScroll = 0.0f;
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (listeningKeyId != null) {
            return true;
        }
        int cp = input.codepoint();
        if (!Character.isISOControl(cp)) {
            if (nameFocused) {
                if (newTemplateName.length() < 20) {
                    newTemplateName += input.asString();
                }
                return true;
            }
            if (searchQuery.length() < 28) {
                searchFocused = true;
                searchQuery += input.asString();
                listScroll = 0.0f;
                return true;
            }
        }
        return super.charTyped(input);
    }

    @Override
    public void close() {
        VoidlessConfig.save();
        if (this.client != null) {
            this.client.setScreen(parent);
        }
    }

    private void playClick() {
        if (this.client != null) {
            this.client.getSoundManager().play(PositionedSoundInstance.ui(SoundEvents.UI_BUTTON_CLICK, 1.15f));
        }
    }

    private static boolean isInside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
