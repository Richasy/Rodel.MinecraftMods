package io.github.richasy.rodel.ui.mc.font;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.mc.render.RodelPipelines;
import io.github.richasy.rodel.ui.mc.render.SurfaceSdfRenderState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.util.freetype.FT_Bitmap;
import org.lwjgl.util.freetype.FT_Face;
import org.lwjgl.util.freetype.FT_GlyphSlot;
import org.lwjgl.util.freetype.FT_Vector;
import org.lwjgl.util.freetype.FreeType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * True device-pixel Vulkan font engine powered by Minecraft's bundled LWJGL FreeType 2 library
 * and a dynamically shelf-packed 1024x1024 RenderPearl {@code R8_UNORM} GPU texture atlas.
 *
 * <p>Unlike Minecraft's 9px-scaled bitmap font, every glyph is rasterized at its exact physical
 * framebuffer pixel height with Light Auto-Hinting, real horizontal kerning, multi-weight faces
 * (Regular / SemiBold / Bold), and unified Latin + CJK baseline alignment.
 */
public final class RodelFontEngine {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelUI-Font");
    private static final int ATLAS_SIZE = 1024;
    private static final int GLYPH_PAD = 1;
    private static final int LOAD_FLAGS = FreeType.FT_LOAD_RENDER | FreeType.FT_LOAD_TARGET_LIGHT;

    private static volatile RodelFontEngine instance;

    private record FaceSet(FT_Face latin, ByteBuffer latinMem, FT_Face cjk, ByteBuffer cjkMem) {}
    private record GlyphKey(FontRole role, int pixelSize, int codePoint) {}
    private record GlyphMetrics(
        float u0, float v0, float u1, float v1,
        int bearingX, int bearingY, int width, int height,
        float advancePx, int glyphIndex, boolean fromCjk
    ) {}

    private long ftLibrary;
    private final Map<FontRole, FaceSet> faces = new EnumMap<>(FontRole.class);
    private final Map<GlyphKey, GlyphMetrics> cache = new HashMap<>();
    private final Map<Long, float[]> opticalSpanCache = new HashMap<>();

    private GpuTexture atlasTexture;
    private GpuTextureView atlasView;
    private int cursorX = GLYPH_PAD;
    private int cursorY = GLYPH_PAD;
    private int shelfHeight = 0;
    private boolean initialized;
    private boolean usable;

    private RodelFontEngine() {}

    public static RodelFontEngine get() {
        if (instance == null) {
            synchronized (RodelFontEngine.class) {
                if (instance == null) {
                    instance = new RodelFontEngine();
                }
            }
        }
        return instance;
    }

    public boolean isAvailable() {
        if (!initialized) {
            initialize();
        }
        return usable && RodelPipelines.textAvailable();
    }

    public int cachedGlyphCount() {
        return cache.size();
    }

    private void initialize() {
        initialized = true;
        String windir = System.getenv("WINDIR");
        if (windir == null || windir.isBlank()) {
            LOGGER.info("Windows system font directory not present; RodelFontEngine will fall back to Minecraft Font");
            return;
        }
        Path fontsDir = Path.of(windir, "Fonts");
        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer libBuf = stack.mallocPointer(1);
            if (FreeType.FT_Init_FreeType(libBuf) != 0) {
                LOGGER.warn("FT_Init_FreeType failed; falling back to vanilla Font");
                return;
            }
            ftLibrary = libBuf.get(0);

            FaceSet regular = loadFaceSet(fontsDir, "segoeui.ttf", "msyh.ttc");
            FaceSet semibold = loadFaceSet(fontsDir, "seguisb.ttf", "msyhbd.ttc");
            FaceSet bold = loadFaceSet(fontsDir, "segoeuib.ttf", "msyhbd.ttc");
            if (regular == null) {
                LOGGER.warn("Could not load Segoe UI / Microsoft YaHei system fonts; falling back to vanilla Font");
                return;
            }
            faces.put(FontRole.UI_REGULAR, regular);
            faces.put(FontRole.UI_SEMIBOLD, semibold != null ? semibold : regular);
            faces.put(FontRole.UI_BOLD, bold != null ? bold : (semibold != null ? semibold : regular));

            createAtlas();
            usable = atlasTexture != null && atlasView != null;
            if (usable) {
                LOGGER.info("RodelFontEngine initialized with device-pixel FreeType 2 + {}x{} Vulkan R8_UNORM atlas",
                    ATLAS_SIZE, ATLAS_SIZE);
            }
        } catch (Throwable t) {
            LOGGER.warn("Failed to initialize FreeType Vulkan font engine; falling back to vanilla Font", t);
            usable = false;
        }
    }

    private FaceSet loadFaceSet(Path fontsDir, String latinFile, String cjkFile) {
        ByteBuffer latinMem = readFontToDirectBuffer(fontsDir.resolve(latinFile));
        ByteBuffer cjkMem = readFontToDirectBuffer(fontsDir.resolve(cjkFile));
        FT_Face latinFace = latinMem != null ? createFace(latinMem) : null;
        FT_Face cjkFace = cjkMem != null ? createFace(cjkMem) : null;
        if (latinFace == null && cjkFace == null) {
            return null;
        }
        return new FaceSet(
            latinFace != null ? latinFace : cjkFace,
            latinFace != null ? latinMem : cjkMem,
            cjkFace != null ? cjkFace : latinFace,
            cjkFace != null ? cjkMem : latinMem
        );
    }

    private FT_Face createFace(ByteBuffer memory) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer ptr = stack.mallocPointer(1);
            int err = FreeType.FT_New_Memory_Face(ftLibrary, memory, 0L, ptr);
            if (err != 0) {
                return null;
            }
            FT_Face face = FT_Face.create(ptr.get(0));
            FreeType.FT_Select_Charmap(face, FreeType.FT_ENCODING_UNICODE);
            return face;
        }
    }

    private static ByteBuffer readFontToDirectBuffer(Path path) {
        if (!Files.isRegularFile(path)) {
            return null;
        }
        try {
            byte[] bytes = Files.readAllBytes(path);
            ByteBuffer direct = MemoryUtil.memAlloc(bytes.length);
            direct.put(bytes).flip();
            return direct;
        } catch (IOException e) {
            return null;
        }
    }

    private void createAtlas() {
        GpuDevice device = RenderSystem.tryGetDevice();
        if (device == null) {
            return;
        }
        if (atlasView != null && !atlasView.isClosed()) {
            atlasView.close();
        }
        if (atlasTexture != null && !atlasTexture.isClosed()) {
            atlasTexture.close();
        }
        int usage = GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING;
        atlasTexture = device.createTexture("rodel_ui_freetype_atlas", usage, GpuFormat.R8_UNORM, ATLAS_SIZE, ATLAS_SIZE, 1, 1);
        atlasView = device.createTextureView(atlasTexture);
        // Zero-clear atlas cleanly so transparent borders never sample uninitialized VRAM.
        ByteBuffer clear = MemoryUtil.memCalloc(ATLAS_SIZE * ATLAS_SIZE);
        try {
            device.createCommandEncoder().writeToTexture(atlasTexture, clear, 0, 0, 0, 0, ATLAS_SIZE, ATLAS_SIZE);
        } finally {
            MemoryUtil.memFree(clear);
        }
        cursorX = GLYPH_PAD;
        cursorY = GLYPH_PAD;
        shelfHeight = 0;
        cache.clear();
    }

    public float currentDeviceScale(float designScale) {
        var window = Minecraft.getInstance().getWindow();
        if (window == null || window.getGuiScaledWidth() <= 0) {
            return 1f;
        }
        float guiToPhys = (float) window.getScreenWidth() / (float) window.getGuiScaledWidth();
        return Math.max(0.5f, designScale * guiToPhys);
    }

    private int toPixelSize(float logicalSize, float deviceScale) {
        return Math.max(8, Math.min(96, Math.round(logicalSize * deviceScale)));
    }

    public float measureWidth(String text, FontRole role, float logicalSize, float deviceScale) {
        if (text == null || text.isEmpty() || !isAvailable() || role == FontRole.PIXEL) {
            return 0f;
        }
        int pxSize = toPixelSize(logicalSize, deviceScale);
        FaceSet set = faces.getOrDefault(role, faces.get(FontRole.UI_REGULAR));
        float totalPx = 0f;
        int prevGlyph = 0;
        boolean prevCjk = false;
        int i = 0;
        while (i < text.length()) {
            int cp = text.codePointAt(i);
            i += Character.charCount(cp);
            GlyphMetrics g = getOrRasterize(role, set, pxSize, cp);
            if (g == null) continue;
            if (prevGlyph != 0 && prevCjk == g.fromCjk()) {
                totalPx += queryKerning(g.fromCjk() ? set.cjk() : set.latin(), pxSize, prevGlyph, g.glyphIndex());
            }
            totalPx += g.advancePx();
            prevGlyph = g.glyphIndex();
            prevCjk = g.fromCjk();
        }
        return totalPx / deviceScale;
    }

    public float lineHeight(FontRole role, float logicalSize) {
        return logicalSize * 1.2f;
    }

    public void emitText(
        GuiGraphicsExtractor graphics,
        String text,
        float x,
        float y,
        float logicalSize,
        FontRole role,
        int argbColor,
        float deviceScale
    ) {
        if (text == null || text.isEmpty() || !isAvailable() || role == FontRole.PIXEL) {
            return;
        }
        if (atlasTexture == null || atlasTexture.isClosed()) {
            createAtlas();
        }
        int pxSize = toPixelSize(logicalSize, deviceScale);
        FaceSet set = faces.getOrDefault(role, faces.get(FontRole.UI_REGULAR));
        boolean hasCjk = containsCjk(text);
        float[] span = queryOpticalSpan(role, set, pxSize, hasCjk);
        float capTopPx = span[0];
        float descBotPx = span[1];
        float invScale = 1f / deviceScale;

        // Center the real optical ink span [baseline - capTop, baseline + descBot] dead-center inside [y, y + lineH]!
        float lineH = lineHeight(role, logicalSize);
        float boxCenterPx = (y + lineH * 0.5f) * deviceScale;
        float baselinePx = Math.round(boxCenterPx + (capTopPx - descBotPx) * 0.5f);
        float cursorPx = Math.round(x * deviceScale);

        List<TextGlyphRenderState.GlyphQuad> quads = new ArrayList<>(text.length());
        float minX = Float.POSITIVE_INFINITY;
        float minY = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY;
        float maxY = Float.NEGATIVE_INFINITY;

        int prevGlyph = 0;
        boolean prevCjk = false;
        int i = 0;
        while (i < text.length()) {
            int cp = text.codePointAt(i);
            i += Character.charCount(cp);
            GlyphMetrics g = getOrRasterize(role, set, pxSize, cp);
            if (g == null) continue;
            if (prevGlyph != 0 && prevCjk == g.fromCjk()) {
                cursorPx += queryKerning(g.fromCjk() ? set.cjk() : set.latin(), pxSize, prevGlyph, g.glyphIndex());
            }
            if (g.width() > 0 && g.height() > 0) {
                float gx0 = (Math.round(cursorPx) + g.bearingX()) * invScale;
                float gy0 = (baselinePx - g.bearingY()) * invScale;
                float gx1 = gx0 + g.width() * invScale;
                float gy1 = gy0 + g.height() * invScale;
                quads.add(new TextGlyphRenderState.GlyphQuad(gx0, gy0, gx1, gy1, g.u0(), g.v0(), g.u1(), g.v1()));
                minX = Math.min(minX, gx0);
                minY = Math.min(minY, gy0);
                maxX = Math.max(maxX, gx1);
                maxY = Math.max(maxY, gy1);
            }
            cursorPx += g.advancePx();
            prevGlyph = g.glyphIndex();
            prevCjk = g.fromCjk();
        }

        if (quads.isEmpty()) {
            return;
        }

        ScreenRectangle scissor = graphics.scissorStack.peek();
        ScreenRectangle rawBounds = SurfaceSdfRenderState.computeScreenBounds(graphics.pose(), minX, minY, maxX, maxY);
        ScreenRectangle clipped = scissor != null ? rawBounds.intersection(scissor) : rawBounds;
        if (clipped == null) {
            return;
        }

        GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        graphics.guiRenderState.addGuiElement(new TextGlyphRenderState(
            graphics.pose(),
            quads,
            argbColor,
            atlasView,
            sampler,
            scissor,
            clipped
        ));
    }

    private static boolean containsCjk(String text) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= 0x2E80) {
                return true;
            }
        }
        return false;
    }

    /**
     * Measures exact physical pixel cap-top and descender-bottom from representative glyphs
     * ('中' for CJK runs, 'H' for Latin runs) so icons and text align to 0.0px optically.
     */
    private float[] queryOpticalSpan(FontRole role, FaceSet set, int pxSize, boolean cjk) {
        long key = ((long) role.ordinal() << 20) | ((long) pxSize << 1) | (cjk ? 1L : 0L);
        float[] cached = opticalSpanCache.get(key);
        if (cached != null) {
            return cached;
        }
        FT_Face face = cjk ? set.cjk() : set.latin();
        int sampleCp = cjk ? '中' : 'H';
        int idx = FreeType.FT_Get_Char_Index(face, sampleCp);
        float top = pxSize * 0.74f;
        float bot = cjk ? pxSize * 0.12f : 0f;
        if (idx != 0) {
            FreeType.FT_Set_Pixel_Sizes(face, 0, pxSize);
            if (FreeType.FT_Load_Glyph(face, idx, LOAD_FLAGS) == 0) {
                FT_GlyphSlot slot = face.glyph();
                int bTop = slot.bitmap_top();
                int bRows = slot.bitmap().rows();
                if (bRows > 0) {
                    top = bTop;
                    bot = Math.max(0, bRows - bTop);
                }
            }
        }
        float[] span = new float[] {top, bot};
        opticalSpanCache.put(key, span);
        return span;
    }

    private float queryKerning(FT_Face face, int pxSize, int leftGlyph, int rightGlyph) {
        if ((face.face_flags() & FreeType.FT_FACE_FLAG_KERNING) == 0) {
            return 0f;
        }
        FreeType.FT_Set_Pixel_Sizes(face, 0, pxSize);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            FT_Vector vec = FT_Vector.malloc(stack);
            if (FreeType.FT_Get_Kerning(face, leftGlyph, rightGlyph, FreeType.FT_KERNING_DEFAULT, vec) == 0) {
                return vec.x() / 64f;
            }
        }
        return 0f;
    }

    private GlyphMetrics getOrRasterize(FontRole role, FaceSet set, int pxSize, int codePoint) {
        GlyphKey key = new GlyphKey(role, pxSize, codePoint);
        GlyphMetrics existing = cache.get(key);
        if (existing != null) {
            return existing;
        }

        boolean useCjk = false;
        FT_Face face = set.latin();
        int glyphIndex = FreeType.FT_Get_Char_Index(face, codePoint);
        if (glyphIndex == 0 && set.cjk() != face) {
            int cjkIndex = FreeType.FT_Get_Char_Index(set.cjk(), codePoint);
            if (cjkIndex != 0) {
                face = set.cjk();
                glyphIndex = cjkIndex;
                useCjk = true;
            }
        }
        if (glyphIndex == 0 && codePoint != ' ') {
            glyphIndex = FreeType.FT_Get_Char_Index(face, '?');
        }

        FreeType.FT_Set_Pixel_Sizes(face, 0, pxSize);
        if (FreeType.FT_Load_Glyph(face, glyphIndex, LOAD_FLAGS) != 0) {
            return null;
        }

        FT_GlyphSlot slot = face.glyph();
        FT_Bitmap bmp = slot.bitmap();
        int bw = bmp.width();
        int bh = bmp.rows();
        float advancePx = slot.advance().x() / 64f;

        if (bw <= 0 || bh <= 0) {
            GlyphMetrics empty = new GlyphMetrics(0, 0, 0, 0, 0, 0, 0, 0, advancePx, glyphIndex, useCjk);
            cache.put(key, empty);
            return empty;
        }

        // Shelf-pack into the 1024x1024 Vulkan R8_UNORM atlas.
        if (cursorX + bw + GLYPH_PAD >= ATLAS_SIZE) {
            cursorX = GLYPH_PAD;
            cursorY += shelfHeight + GLYPH_PAD;
            shelfHeight = 0;
        }
        if (cursorY + bh + GLYPH_PAD >= ATLAS_SIZE) {
            // Reset atlas cleanly if completely saturated across many sizes.
            createAtlas();
        }

        int destX = cursorX;
        int destY = cursorY;
        cursorX += bw + GLYPH_PAD;
        shelfHeight = Math.max(shelfHeight, bh);

        int pitch = Math.abs(bmp.pitch());
        ByteBuffer src = bmp.buffer(pitch * bh);
        if (src != null) {
            ByteBuffer upload = MemoryUtil.memAlloc(bw * bh);
            try {
                for (int row = 0; row < bh; row++) {
                    int srcOffset = row * pitch;
                    for (int col = 0; col < bw; col++) {
                        upload.put(src.get(srcOffset + col));
                    }
                }
                upload.flip();
                RenderSystem.getDevice().createCommandEncoder()
                    .writeToTexture(atlasTexture, upload, 0, 0, destX, destY, bw, bh);
            } finally {
                MemoryUtil.memFree(upload);
            }
        }

        float invAtlas = 1f / ATLAS_SIZE;
        GlyphMetrics metrics = new GlyphMetrics(
            destX * invAtlas,
            destY * invAtlas,
            (destX + bw) * invAtlas,
            (destY + bh) * invAtlas,
            slot.bitmap_left(),
            slot.bitmap_top(),
            bw,
            bh,
            advancePx,
            glyphIndex,
            useCjk
        );
        cache.put(key, metrics);
        return metrics;
    }

    public void close() {
        if (atlasView != null) {
            try { atlasView.close(); } catch (Exception ignored) {}
            atlasView = null;
        }
        if (atlasTexture != null) {
            try { atlasTexture.close(); } catch (Exception ignored) {}
            atlasTexture = null;
        }
        cache.clear();
        opticalSpanCache.clear();
    }
}
