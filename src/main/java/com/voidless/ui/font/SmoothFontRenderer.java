package com.voidless.ui.font;

import com.voidless.VoidlessClient;
import com.voidless.ui.ios.LinearDynamicTexture;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.stb.STBTTFontinfo;
import org.lwjgl.stb.STBTruetype;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * High-DPI Apple/macOS-style smooth TrueType font renderer for Voidless UI.
 *
 * Uses LWJGL STBTruetype rasterization at exact 2x supersampling (4x SSAA) into
 * hardware GL_LINEAR-filtered LinearDynamicTexture atlases, with true TrueType
 * kerning, subpixel horizontal positioning, optical cap-height centering, and
 * subtle CoreText-style gamma lift for dark surfaces.
 *
 * Eliminates Minecraft's GL_NEAREST glyph pixelation and GUI-scale quantization
 * across all Voidless screens and Modern HUD elements.
 */
public final class SmoothFontRenderer {
    public enum Weight {
        REGULAR("/assets/voidless/font/voidless_ui.ttf", "reg"),
        SEMIBOLD("/assets/voidless/font/voidless_semibold.ttf", "semi"),
        MONO("/assets/voidless/font/voidless_mono.ttf", "mono");

        final String resourcePath;
        final String key;

        Weight(String resourcePath, String key) {
            this.resourcePath = resourcePath;
            this.key = key;
        }
    }

    private static final int OVERSAMPLE = 2;
    private static final int ATLAS_SIZE = 512;
    private static final int GUTTER = 2;
    private static final int MIN_PX = 10;
    private static final int MAX_PX = 96;

    // Gentle optical alpha lift (0.86 gamma) so light typography on dark matte surfaces
    // has crisp, rich Apple-like stroke weight without harsh edges or washed-out stems.
    private static final int[] ALPHA_GAMMA_LUT = new int[256];
    static {
        for (int i = 0; i < 256; i++) {
            double norm = i / 255.0;
            ALPHA_GAMMA_LUT[i] = Math.min(255, (int) Math.round(Math.pow(norm, 0.86) * 255.0));
        }
    }

    private record LoadedFace(ByteBuffer fontBytes, STBTTFontinfo info) {}
    private record AtlasKey(Weight weight, int pixelHeight) {}

    private static final EnumMap<Weight, LoadedFace> FACES = new EnumMap<>(Weight.class);
    private static final EnumMap<Weight, Boolean> LOAD_ATTEMPTED = new EnumMap<>(Weight.class);
    private static final Map<AtlasKey, SizedAtlas> ATLASES = new HashMap<>();
    private static int pageCounter = 0;

    private SmoothFontRenderer() {}

    /**
     * Draws smooth TrueType text in 1:1 native physical pixel space, vertically centered at centerY.
     */
    public static void drawNative(
        DrawContext context,
        Weight weight,
        String text,
        float x,
        float centerY,
        float physicalPx,
        int argbColor
    ) {
        if (text == null || text.isEmpty() || ((argbColor >>> 24) & 0xFF) == 0) {
            return;
        }
        SizedAtlas atlas = getOrCreateAtlas(weight, physicalPx);
        if (atlas == null) {
            drawFallbackNative(context, text, x, centerY, physicalPx, argbColor);
            return;
        }
        atlas.drawString(context, text, x, centerY, argbColor);
    }

    /**
     * Draws smooth TrueType text centered horizontally at centerX and vertically at centerY (1:1 physical pixels).
     */
    public static void drawNativeCentered(
        DrawContext context,
        Weight weight,
        String text,
        float centerX,
        float centerY,
        float physicalPx,
        int argbColor
    ) {
        if (text == null || text.isEmpty() || ((argbColor >>> 24) & 0xFF) == 0) {
            return;
        }
        float w = measureWidthNative(weight, text, physicalPx);
        drawNative(context, weight, text, centerX - w * 0.5f, centerY, physicalPx, argbColor);
    }

    /**
     * Measures exact horizontal advance width in 1:1 native physical pixels.
     */
    public static float measureWidthNative(Weight weight, String text, float physicalPx) {
        if (text == null || text.isEmpty()) {
            return 0.0f;
        }
        SizedAtlas atlas = getOrCreateAtlas(weight, physicalPx);
        if (atlas == null) {
            TextRenderer tr = MinecraftClient.getInstance().textRenderer;
            return tr.getWidth(text) * (physicalPx / 11.0f);
        }
        return atlas.measureWidth(text);
    }

    /**
     * Draws smooth TrueType text from Minecraft GUI-scaled coordinate space by temporarily
     * rendering at native 1:1 physical monitor resolution (zero GUI-scale pixelation).
     */
    public static void drawGui(
        DrawContext context,
        Weight weight,
        String text,
        float guiX,
        float guiCenterY,
        float guiSize,
        int argbColor
    ) {
        if (text == null || text.isEmpty() || ((argbColor >>> 24) & 0xFF) == 0) {
            return;
        }
        float guiScale = getGuiScale();
        float invScale = 1.0f / guiScale;
        float physicalPx = guiSize * guiScale;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(guiX, guiCenterY);
        context.getMatrices().scale(invScale, invScale);
        drawNative(context, weight, text, 0.0f, 0.0f, physicalPx, argbColor);
        context.getMatrices().popMatrix();
    }

    /**
     * Draws smooth TrueType text horizontally & vertically centered in Minecraft GUI-scaled space
     * at full 1:1 physical monitor resolution.
     */
    public static void drawGuiCentered(
        DrawContext context,
        Weight weight,
        String text,
        float guiCenterX,
        float guiCenterY,
        float guiSize,
        int argbColor
    ) {
        if (text == null || text.isEmpty() || ((argbColor >>> 24) & 0xFF) == 0) {
            return;
        }
        float guiScale = getGuiScale();
        float invScale = 1.0f / guiScale;
        float physicalPx = guiSize * guiScale;
        float nativeW = measureWidthNative(weight, text, physicalPx);

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(guiCenterX, guiCenterY);
        context.getMatrices().scale(invScale, invScale);
        drawNative(context, weight, text, -nativeW * 0.5f, 0.0f, physicalPx, argbColor);
        context.getMatrices().popMatrix();
    }

    /**
     * Measures text width in Minecraft GUI-scaled units matching drawGui().
     */
    public static float measureWidthGui(Weight weight, String text, float guiSize) {
        if (text == null || text.isEmpty()) {
            return 0.0f;
        }
        float guiScale = getGuiScale();
        return measureWidthNative(weight, text, guiSize * guiScale) / guiScale;
    }

    /**
     * Convenience helper to resolve a translation key to its localized string.
     */
    public static String tr(String key) {
        return Text.translatable(key).getString();
    }

    private static float getGuiScale() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.getWindow() != null) {
            return (float) Math.max(1.0, client.getWindow().getScaleFactor());
        }
        return 1.0f;
    }

    private static void drawFallbackNative(
        DrawContext context,
        String text,
        float x,
        float centerY,
        float physicalPx,
        int argbColor
    ) {
        TextRenderer tr = MinecraftClient.getInstance().textRenderer;
        float scale = physicalPx / 11.0f;
        context.getMatrices().pushMatrix();
        context.getMatrices().translate(x, centerY);
        context.getMatrices().scale(scale, scale);
        context.drawText(tr, text, 0, -tr.fontHeight / 2 + 1, argbColor, false);
        context.getMatrices().popMatrix();
    }

    private static LoadedFace getFace(Weight weight) {
        if (LOAD_ATTEMPTED.getOrDefault(weight, false)) {
            return FACES.get(weight);
        }
        LOAD_ATTEMPTED.put(weight, true);
        try (InputStream in = VoidlessClient.class.getResourceAsStream(weight.resourcePath)) {
            if (in == null) {
                VoidlessClient.LOGGER.warn("SmoothFontRenderer: missing font resource {}", weight.resourcePath);
                return null;
            }
            byte[] bytes = in.readAllBytes();
            ByteBuffer directBuf = MemoryUtil.memAlloc(bytes.length);
            directBuf.put(bytes).flip();

            STBTTFontinfo info = STBTTFontinfo.create();
            if (!STBTruetype.stbtt_InitFont(info, directBuf)) {
                MemoryUtil.memFree(directBuf);
                VoidlessClient.LOGGER.warn("SmoothFontRenderer: failed to init STBTTFontinfo for {}", weight.resourcePath);
                return null;
            }
            LoadedFace loaded = new LoadedFace(directBuf, info);
            FACES.put(weight, loaded);
            return loaded;
        } catch (Throwable t) {
            VoidlessClient.LOGGER.warn("SmoothFontRenderer: error loading {}", weight.resourcePath, t);
            return null;
        }
    }

    private static SizedAtlas getOrCreateAtlas(Weight weight, float physicalPx) {
        LoadedFace face = getFace(weight);
        if (face == null) {
            return null;
        }
        int px = Math.max(MIN_PX, Math.min(MAX_PX, Math.round(physicalPx)));
        AtlasKey key = new AtlasKey(weight, px);
        SizedAtlas existing = ATLASES.get(key);
        if (existing != null) {
            return existing;
        }
        SizedAtlas created = new SizedAtlas(weight, face, px);
        ATLASES.put(key, created);
        return created;
    }

    private static final class AtlasPage {
        final Identifier textureId;
        final NativeImage image;
        final LinearDynamicTexture texture;
        int shelfX = GUTTER;
        int shelfY = GUTTER;
        int shelfH = 0;
        boolean dirty = false;

        AtlasPage(Weight weight, int pixelHeight) {
            this.image = new NativeImage(ATLAS_SIZE, ATLAS_SIZE, true);
            int idx = ++pageCounter;
            this.textureId = VoidlessClient.id("smooth_font/" + weight.key + "_" + pixelHeight + "_" + idx);
            this.texture = new LinearDynamicTexture(() -> this.textureId.toString(), this.image);
            MinecraftClient.getInstance().getTextureManager().registerTexture(this.textureId, this.texture);
        }

        int[] allocate(int rw, int rh) {
            if (rw + GUTTER * 2 > ATLAS_SIZE || rh + GUTTER * 2 > ATLAS_SIZE) {
                return null;
            }
            if (shelfX + rw + GUTTER > ATLAS_SIZE) {
                shelfX = GUTTER;
                shelfY += shelfH + GUTTER;
                shelfH = 0;
            }
            if (shelfY + rh + GUTTER > ATLAS_SIZE) {
                return null;
            }
            int ax = shelfX;
            int ay = shelfY;
            shelfX += rw + GUTTER;
            if (rh > shelfH) {
                shelfH = rh;
            }
            return new int[]{ax, ay};
        }

        void flushIfDirty() {
            if (dirty) {
                texture.upload();
                dirty = false;
            }
        }
    }

    private static final class BakedGlyph {
        final AtlasPage page;
        final int u;
        final int v;
        final int rw;
        final int rh;
        final int drawW;
        final int drawH;
        final float offsetX;
        final float offsetY;
        final float advance;
        final boolean hasBitmap;

        BakedGlyph(float advance) {
            this.page = null;
            this.u = 0;
            this.v = 0;
            this.rw = 0;
            this.rh = 0;
            this.drawW = 0;
            this.drawH = 0;
            this.offsetX = 0.0f;
            this.offsetY = 0.0f;
            this.advance = advance;
            this.hasBitmap = false;
        }

        BakedGlyph(AtlasPage page, int u, int v, int rw, int rh, float offsetX, float offsetY, float advance) {
            this.page = page;
            this.u = u;
            this.v = v;
            this.rw = rw;
            this.rh = rh;
            this.drawW = rw / OVERSAMPLE;
            this.drawH = rh / OVERSAMPLE;
            this.offsetX = offsetX;
            this.offsetY = offsetY;
            this.advance = advance;
            this.hasBitmap = true;
        }
    }

    private static final class SizedAtlas {
        private final Weight weight;
        private final LoadedFace face;
        private final int pixelHeight;
        private final float rasterScale;
        private final float capHeight;
        private final List<AtlasPage> pages = new ArrayList<>();
        private final Map<Integer, BakedGlyph> glyphs = new HashMap<>();

        SizedAtlas(Weight weight, LoadedFace face, int pixelHeight) {
            this.weight = weight;
            this.face = face;
            this.pixelHeight = pixelHeight;
            this.rasterScale = STBTruetype.stbtt_ScaleForPixelHeight(face.info, pixelHeight * (float) OVERSAMPLE);

            // Measure exact optical cap height from 'H' so labels center dead-on vertically
            float measuredCap = pixelHeight * 0.68f;
            try (MemoryStack stack = MemoryStack.stackPush()) {
                IntBuffer ix0 = stack.mallocInt(1);
                IntBuffer iy0 = stack.mallocInt(1);
                IntBuffer ix1 = stack.mallocInt(1);
                IntBuffer iy1 = stack.mallocInt(1);
                STBTruetype.stbtt_GetCodepointBitmapBox(face.info, 'H', rasterScale, rasterScale, ix0, iy0, ix1, iy1);
                int h = iy1.get(0) - iy0.get(0);
                if (h > 0) {
                    measuredCap = h / (float) OVERSAMPLE;
                }
            }
            this.capHeight = measuredCap;
        }

        float measureWidth(String text) {
            float width = 0.0f;
            int prevCp = 0;
            for (int i = 0; i < text.length(); ) {
                int rawCp = text.codePointAt(i);
                i += Character.charCount(rawCp);
                int cp = resolveCodepoint(rawCp);
                if (prevCp != 0) {
                    width += STBTruetype.stbtt_GetCodepointKernAdvance(face.info, prevCp, cp) * rasterScale / OVERSAMPLE;
                }
                BakedGlyph g = getOrBake(cp);
                width += g.advance;
                prevCp = cp;
            }
            return width;
        }

        void drawString(DrawContext context, String text, float startX, float centerY, int argbColor) {
            // Pass 1: Ensure every glyph in the string is baked & uploaded before issuing draw calls
            for (int i = 0; i < text.length(); ) {
                int rawCp = text.codePointAt(i);
                i += Character.charCount(rawCp);
                getOrBake(resolveCodepoint(rawCp));
            }
            for (AtlasPage page : pages) {
                page.flushIfDirty();
            }

            // Pass 2: Draw glyphs with subpixel kerning & exact 2x->1x GL_LINEAR SSAA
            float penX = startX;
            float baselineY = centerY + capHeight * 0.5f;
            int prevCp = 0;

            for (int i = 0; i < text.length(); ) {
                int rawCp = text.codePointAt(i);
                i += Character.charCount(rawCp);
                int cp = resolveCodepoint(rawCp);

                if (prevCp != 0) {
                    penX += STBTruetype.stbtt_GetCodepointKernAdvance(face.info, prevCp, cp) * rasterScale / OVERSAMPLE;
                }

                BakedGlyph g = glyphs.get(cp);
                if (g != null) {
                    if (g.hasBitmap) {
                        float qx = penX + g.offsetX;
                        float qy = Math.round(baselineY + g.offsetY);

                        context.getMatrices().pushMatrix();
                        context.getMatrices().translate(qx, qy);
                        context.drawTexture(
                            RenderPipelines.GUI_TEXTURED,
                            g.page.textureId,
                            0,
                            0,
                            (float) g.u,
                            (float) g.v,
                            g.drawW,
                            g.drawH,
                            g.rw,
                            g.rh,
                            ATLAS_SIZE,
                            ATLAS_SIZE,
                            argbColor
                        );
                        context.getMatrices().popMatrix();
                    }
                    penX += g.advance;
                }
                prevCp = cp;
            }
        }

        private int resolveCodepoint(int cp) {
            if (cp == ' ' || cp == '\t' || cp == '\u00A0') {
                return ' ';
            }
            if (STBTruetype.stbtt_FindGlyphIndex(face.info, cp) != 0) {
                return cp;
            }
            return '?';
        }

        private BakedGlyph getOrBake(int cp) {
            BakedGlyph existing = glyphs.get(cp);
            if (existing != null) {
                return existing;
            }

            float advance;
            int x0, y0, bw, bh;
            try (MemoryStack stack = MemoryStack.stackPush()) {
                IntBuffer pAdv = stack.mallocInt(1);
                IntBuffer pLsb = stack.mallocInt(1);
                STBTruetype.stbtt_GetCodepointHMetrics(face.info, cp, pAdv, pLsb);
                advance = pAdv.get(0) * rasterScale / OVERSAMPLE;

                IntBuffer ix0 = stack.mallocInt(1);
                IntBuffer iy0 = stack.mallocInt(1);
                IntBuffer ix1 = stack.mallocInt(1);
                IntBuffer iy1 = stack.mallocInt(1);
                STBTruetype.stbtt_GetCodepointBitmapBox(face.info, cp, rasterScale, rasterScale, ix0, iy0, ix1, iy1);

                x0 = ix0.get(0);
                y0 = iy0.get(0);
                bw = ix1.get(0) - x0;
                bh = iy1.get(0) - y0;
            }

            if (bw <= 0 || bh <= 0) {
                BakedGlyph blank = new BakedGlyph(advance);
                glyphs.put(cp, blank);
                return blank;
            }

            // Pad by >= 1 transparent pixel on all sides and round up to EVEN dimensions
            // so drawW = rw / 2 and drawH = rh / 2 map at exact 2.000x texels per screen pixel.
            int rw = (bw + 2 + (OVERSAMPLE - 1)) & ~(OVERSAMPLE - 1);
            int rh = (bh + 2 + (OVERSAMPLE - 1)) & ~(OVERSAMPLE - 1);

            AtlasPage targetPage = null;
            int[] pos = null;
            if (!pages.isEmpty()) {
                targetPage = pages.get(pages.size() - 1);
                pos = targetPage.allocate(rw, rh);
            }
            if (pos == null) {
                targetPage = new AtlasPage(weight, pixelHeight);
                pages.add(targetPage);
                pos = targetPage.allocate(rw, rh);
            }
            if (pos == null) {
                BakedGlyph blank = new BakedGlyph(advance);
                glyphs.put(cp, blank);
                return blank;
            }

            int cellX = pos[0];
            int cellY = pos[1];

            ByteBuffer bmp = MemoryUtil.memAlloc(bw * bh);
            try {
                STBTruetype.stbtt_MakeCodepointBitmap(face.info, bmp, bw, bh, bw, rasterScale, rasterScale, cp);
                for (int gy = 0; gy < bh; gy++) {
                    int rowOffset = gy * bw;
                    for (int gx = 0; gx < bw; gx++) {
                        int rawAlpha = bmp.get(rowOffset + gx) & 0xFF;
                        if (rawAlpha > 0) {
                            int alpha = ALPHA_GAMMA_LUT[rawAlpha];
                            targetPage.image.setColorArgb(cellX + 1 + gx, cellY + 1 + gy, (alpha << 24) | 0xFFFFFF);
                        }
                    }
                }
            } finally {
                MemoryUtil.memFree(bmp);
            }

            targetPage.dirty = true;
            BakedGlyph baked = new BakedGlyph(
                targetPage,
                cellX,
                cellY,
                rw,
                rh,
                (x0 - 1) / (float) OVERSAMPLE,
                (y0 - 1) / (float) OVERSAMPLE,
                advance
            );
            glyphs.put(cp, baked);
            return baked;
        }
    }
}
