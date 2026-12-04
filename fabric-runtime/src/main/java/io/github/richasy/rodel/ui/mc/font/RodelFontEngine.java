package io.github.richasy.rodel.ui.mc.font;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.mc.render.GpuResourceRegistry;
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
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * True device-pixel Vulkan font &amp; Microsoft Fluent System Icons engine powered by Minecraft's
 * bundled LWJGL FreeType 2 library and a dynamically shelf-packed 1024x1024 RenderPearl
 * {@code R8_UNORM} GPU texture atlas.
 *
 * <p>Unlike Minecraft's 9px-scaled bitmap font, every text glyph and Fluent icon is rasterized at
 * its exact physical framebuffer pixel height with auto-hinting, real horizontal kerning,
 * multi-weight faces (Regular / SemiBold / Bold), and 0.0px optical ink-box centering.
 */
public final class RodelFontEngine {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelUI-Font");
    private static final int ATLAS_SIZE = 1024;
    private static final int MAX_ATLAS_PAGES = 8;
    private static final int GLYPH_PAD = 1;
    private static final int LOAD_FLAGS = FreeType.FT_LOAD_RENDER | FreeType.FT_LOAD_TARGET_LIGHT;
    private static final int ICON_LOAD_FLAGS = FreeType.FT_LOAD_RENDER | FreeType.FT_LOAD_TARGET_NORMAL;
    private static final String FLUENT_REGULAR_RES = "/assets/rodel_ui/fonts/FluentSystemIcons-Regular.ttf";
    private static final String FLUENT_FILLED_RES = "/assets/rodel_ui/fonts/FluentSystemIcons-Filled.ttf";

    private static volatile RodelFontEngine instance;

    private record FaceSet(FT_Face latin, ByteBuffer latinMem, FT_Face cjk, ByteBuffer cjkMem, List<FT_Face> fallbacks) {}
    private record GlyphKey(int faceTag, int pixelSize, int codePoint) {}
    private record AtlasPage(int index, GpuTexture texture, GpuTextureView view) {}
    private record GlyphMetrics(
        int pageIndex,
        float u0, float v0, float u1, float v1,
        int bearingX, int bearingY, int width, int height,
        float advancePx, int glyphIndex, boolean fromCjk
    ) {}

    private long ftLibrary;
    private final Map<FontRole, FaceSet> faces = new EnumMap<>(FontRole.class);
    private final List<FT_Face> ownedFaces = new ArrayList<>();
    private final List<ByteBuffer> ownedBuffers = new ArrayList<>();
    private FT_Face fluentRegularFace;
    private FT_Face fluentFilledFace;
    private final Map<GlyphKey, GlyphMetrics> cache = new HashMap<>();
    private final Map<Long, float[]> opticalSpanCache = new HashMap<>();

    private final List<AtlasPage> atlasPages = new ArrayList<>();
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

    public boolean fluentIconsAvailable() {
        return isAvailable() && (fluentRegularFace != null || fluentFilledFace != null);
    }

    public int cachedGlyphCount() {
        return cache.size();
    }

    private void initialize() {
        initialized = true;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer libBuf = stack.mallocPointer(1);
            if (FreeType.FT_Init_FreeType(libBuf) != 0) {
                LOGGER.warn("FT_Init_FreeType failed; falling back to vanilla Font");
                return;
            }
            ftLibrary = libBuf.get(0);

            // Load bundled cross-platform MIT-licensed Microsoft Fluent System Icons TTFs.
            ByteBuffer fluentRegularMem = readResourceToDirectBuffer(FLUENT_REGULAR_RES);
            fluentRegularFace = fluentRegularMem != null ? createTrackedFace(fluentRegularMem) : null;
            ByteBuffer fluentFilledMem = readResourceToDirectBuffer(FLUENT_FILLED_RES);
            fluentFilledFace = fluentFilledMem != null ? createTrackedFace(fluentFilledMem) : null;

            loadPlatformSystemFonts();

            if (faces.isEmpty() && fluentRegularFace == null && fluentFilledFace == null) {
                LOGGER.warn("Neither system fonts nor Fluent icon fonts loaded; falling back to vanilla Font");
                return;
            }

            allocateAtlasPage();
            usable = !atlasPages.isEmpty();
            if (usable) {
                GpuResourceRegistry.registerCloseable(this::close);
                LOGGER.info(
                    "RodelFontEngine initialized (FreeType 2 + paged {}x{} Vulkan R8_UNORM atlas, fluentIcons={})",
                    ATLAS_SIZE, ATLAS_SIZE, fluentRegularFace != null
                );
            }
        } catch (Throwable t) {
            LOGGER.warn("Failed to initialize FreeType Vulkan font engine; falling back to vanilla Font", t);
            usable = false;
        }
    }

    private void loadPlatformSystemFonts() {
        String windir = System.getenv("WINDIR");
        if (windir != null && !windir.isBlank()) {
            Path fontsDir = Path.of(windir, "Fonts");
            Map<Path, ByteBuffer> loadedBuffers = new HashMap<>();
            List<FT_Face> regFallbacks = loadWindowsFallbacks(fontsDir, loadedBuffers, false);
            List<FT_Face> boldFallbacks = loadWindowsFallbacks(fontsDir, loadedBuffers, true);
            FaceSet regular = loadFaceSet(fontsDir, loadedBuffers, "segoeui.ttf", "msyh.ttc", regFallbacks);
            FaceSet semibold = loadFaceSet(fontsDir, loadedBuffers, "seguisb.ttf", "msyhbd.ttc", boldFallbacks);
            FaceSet bold = loadFaceSet(fontsDir, loadedBuffers, "segoeuib.ttf", "msyhbd.ttc", boldFallbacks);
            if (regular != null) {
                faces.put(FontRole.UI_REGULAR, regular);
                faces.put(FontRole.UI_SEMIBOLD, semibold != null ? semibold : regular);
                faces.put(FontRole.UI_BOLD, bold != null ? bold : (semibold != null ? semibold : regular));
                return;
            }
        }
        // Cross-platform macOS & Linux fallbacks.
        Map<Path, ByteBuffer> loadedBuffers = new HashMap<>();
        for (String[] pair : new String[][] {
            {"/System/Library/Fonts", "SFNS.ttf", "PingFang.ttc"},
            {"/System/Library/Fonts", "Helvetica.ttc", "STHeiti Medium.ttc"},
            {"/usr/share/fonts/truetype/dejavu", "DejaVuSans.ttf", "DejaVuSans.ttf"},
            {"/usr/share/fonts/noto", "NotoSans-Regular.ttf", "NotoSansCJK-Regular.ttc"}
        }) {
            Path dir = Path.of(pair[0]);
            if (Files.isDirectory(dir)) {
                FaceSet fallback = loadFaceSet(dir, loadedBuffers, pair[1], pair[2], List.of());
                if (fallback != null) {
                    faces.put(FontRole.UI_REGULAR, fallback);
                    faces.put(FontRole.UI_SEMIBOLD, fallback);
                    faces.put(FontRole.UI_BOLD, fallback);
                    return;
                }
            }
        }
    }

    /**
     * Loads Windows system fallback fonts covering Hangul (Malgun Gothic), Indic scripts
     * (Nirmala UI: Tamil, Hindi, Kannada, etc.), Thai/Lao (Leelawadee UI), Canadian/special
     * Latin glyphs such as upside-down English (Gadugi), Symbols, and Historic scripts
     * (Segoe UI Historic: Gothic SMP), reusing shared memory buffers across weights.
     */
    private List<FT_Face> loadWindowsFallbacks(Path fontsDir, Map<Path, ByteBuffer> bufferCache, boolean bold) {
        List<FT_Face> loaded = new ArrayList<>();
        // Hangul
        addFirstAvailableFace(loaded, fontsDir, bufferCache,
            bold ? new Object[][] {{"malgunbd.ttf", 0L}, {"malgun.ttf", 0L}}
                : new Object[][] {{"malgun.ttf", 0L}});
        // Indic (Tamil ta_in, Hindi hi_in, Kannada kn_in, etc.): Win11 uses Nirmala.ttc [0=Regular, 1=Bold]; Win10 uses Nirmala.ttf / NirmalaB.ttf
        addFirstAvailableFace(loaded, fontsDir, bufferCache,
            bold ? new Object[][] {{"Nirmala.ttc", 1L}, {"NirmalaB.ttf", 0L}, {"Nirmala.ttc", 0L}, {"Nirmala.ttf", 0L}}
                : new Object[][] {{"Nirmala.ttc", 0L}, {"Nirmala.ttf", 0L}});
        // Thai & Lao (th_th, lo_la)
        addFirstAvailableFace(loaded, fontsDir, bufferCache,
            bold ? new Object[][] {{"LeelaUIb.ttf", 0L}, {"LeelawUI.ttf", 0L}, {"LEELAWDB.TTF", 0L}, {"LEELAWAD.TTF", 0L}}
                : new Object[][] {{"LeelawUI.ttf", 0L}, {"LEELAWAD.TTF", 0L}});
        // Gadugi (special flipped glyphs in en_ud such as U+15E1)
        addFirstAvailableFace(loaded, fontsDir, bufferCache,
            bold ? new Object[][] {{"gadugib.ttf", 0L}, {"gadugi.ttf", 0L}}
                : new Object[][] {{"gadugi.ttf", 0L}});
        // Symbols & Historic scripts (Gothic SMP got_de in seguihis.ttf)
        addFirstAvailableFace(loaded, fontsDir, bufferCache, new Object[][] {{"seguisym.ttf", 0L}});
        addFirstAvailableFace(loaded, fontsDir, bufferCache, new Object[][] {{"seguihis.ttf", 0L}});
        return List.copyOf(loaded);
    }

    private void addFirstAvailableFace(
        List<FT_Face> out,
        Path fontsDir,
        Map<Path, ByteBuffer> bufferCache,
        Object[][] candidates
    ) {
        for (Object[] cand : candidates) {
            String fileName = (String) cand[0];
            long faceIndex = (Long) cand[1];
            FT_Face face = loadCachedFace(fontsDir.resolve(fileName), bufferCache, faceIndex);
            if (face != null) {
                out.add(face);
                return;
            }
        }
    }

    private FT_Face loadCachedFace(Path path, Map<Path, ByteBuffer> bufferCache, long faceIndex) {
        ByteBuffer mem = bufferCache.get(path);
        if (mem == null) {
            mem = readFontToDirectBuffer(path);
            if (mem == null) {
                return null;
            }
            ownedBuffers.add(mem);
            bufferCache.put(path, mem);
        }
        return createTrackedFaceFromOwnedBuffer(mem, faceIndex);
    }

    private static ByteBuffer readResourceToDirectBuffer(String resourcePath) {
        try (InputStream in = RodelFontEngine.class.getResourceAsStream(resourcePath)) {
            if (in == null) {
                return null;
            }
            byte[] bytes = in.readAllBytes();
            ByteBuffer direct = MemoryUtil.memAlloc(bytes.length);
            direct.put(bytes).flip();
            return direct;
        } catch (IOException e) {
            return null;
        }
    }

    private FaceSet loadFaceSet(
        Path fontsDir,
        Map<Path, ByteBuffer> bufferCache,
        String latinFile,
        String cjkFile,
        List<FT_Face> fallbacks
    ) {
        Path latinPath = fontsDir.resolve(latinFile);
        Path cjkPath = fontsDir.resolve(cjkFile);
        FT_Face latinFace = loadCachedFace(latinPath, bufferCache, 0L);
        FT_Face cjkFace = loadCachedFace(cjkPath, bufferCache, 0L);
        if (latinFace == null && cjkFace == null) {
            return null;
        }
        ByteBuffer latinMem = bufferCache.get(latinPath);
        ByteBuffer cjkMem = bufferCache.get(cjkPath);
        return new FaceSet(
            latinFace != null ? latinFace : cjkFace,
            latinFace != null ? latinMem : cjkMem,
            cjkFace != null ? cjkFace : latinFace,
            cjkFace != null ? cjkMem : latinMem,
            fallbacks != null ? fallbacks : List.of()
        );
    }

    private FT_Face createTrackedFace(ByteBuffer memory) {
        ownedBuffers.add(memory);
        return createTrackedFaceFromOwnedBuffer(memory, 0L);
    }

    private FT_Face createTrackedFaceFromOwnedBuffer(ByteBuffer memory, long faceIndex) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer ptr = stack.mallocPointer(1);
            int err = FreeType.FT_New_Memory_Face(ftLibrary, memory, faceIndex, ptr);
            if (err != 0) {
                return null;
            }
            FT_Face face = FT_Face.create(ptr.get(0));
            FreeType.FT_Select_Charmap(face, FreeType.FT_ENCODING_UNICODE);
            ownedFaces.add(face);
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

    private AtlasPage allocateAtlasPage() {
        GpuDevice device = RenderSystem.tryGetDevice();
        if (device == null) {
            return null;
        }
        int pageIndex = atlasPages.size();
        int usage = GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING;
        GpuTexture tex = device.createTexture("rodel_ui_freetype_atlas_" + pageIndex, usage, GpuFormat.R8_UNORM, ATLAS_SIZE, ATLAS_SIZE, 1, 1);
        GpuTextureView view = device.createTextureView(tex);
        ByteBuffer clear = MemoryUtil.memCalloc(ATLAS_SIZE * ATLAS_SIZE);
        try {
            device.createCommandEncoder().writeToTexture(tex, clear, 0, 0, 0, 0, ATLAS_SIZE, ATLAS_SIZE);
        } finally {
            MemoryUtil.memFree(clear);
        }
        AtlasPage page = new AtlasPage(pageIndex, tex, view);
        atlasPages.add(page);
        cursorX = GLYPH_PAD;
        cursorY = GLYPH_PAD;
        shelfHeight = 0;
        return page;
    }

    private AtlasPage activeAtlasPage() {
        if (atlasPages.isEmpty() || atlasPages.getLast().texture().isClosed()) {
            atlasPages.clear();
            cache.clear();
            return allocateAtlasPage();
        }
        return atlasPages.getLast();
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
        if (activeAtlasPage() == null) {
            return;
        }
        int pxSize = toPixelSize(logicalSize, deviceScale);
        FaceSet set = faces.getOrDefault(role, faces.get(FontRole.UI_REGULAR));
        if (set == null) {
            return;
        }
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

        Map<Integer, List<TextGlyphRenderState.GlyphQuad>> quadsByPage = new HashMap<>();
        Map<Integer, float[]> boundsByPage = new HashMap<>();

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
            if (g.width() > 0 && g.height() > 0 && g.pageIndex() >= 0 && g.pageIndex() < atlasPages.size()) {
                float gx0 = (Math.round(cursorPx) + g.bearingX()) * invScale;
                float gy0 = (baselinePx - g.bearingY()) * invScale;
                float gx1 = gx0 + g.width() * invScale;
                float gy1 = gy0 + g.height() * invScale;
                quadsByPage.computeIfAbsent(g.pageIndex(), ignored -> new ArrayList<>())
                    .add(new TextGlyphRenderState.GlyphQuad(gx0, gy0, gx1, gy1, g.u0(), g.v0(), g.u1(), g.v1()));
                float[] b = boundsByPage.computeIfAbsent(g.pageIndex(), ignored -> new float[] {
                    Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY
                });
                b[0] = Math.min(b[0], gx0);
                b[1] = Math.min(b[1], gy0);
                b[2] = Math.max(b[2], gx1);
                b[3] = Math.max(b[3], gy1);
            }
            cursorPx += g.advancePx();
            prevGlyph = g.glyphIndex();
            prevCjk = g.fromCjk();
        }

        if (quadsByPage.isEmpty()) {
            return;
        }

        ScreenRectangle scissor = graphics.scissorStack.peek();
        GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        for (var entry : quadsByPage.entrySet()) {
            int pageIdx = entry.getKey();
            AtlasPage page = atlasPages.get(pageIdx);
            if (page.view().isClosed()) {
                continue;
            }
            float[] b = boundsByPage.get(pageIdx);
            ScreenRectangle rawBounds = SurfaceSdfRenderState.computeScreenBounds(graphics.pose(), b[0], b[1], b[2], b[3]);
            ScreenRectangle clipped = scissor != null ? rawBounds.intersection(scissor) : rawBounds;
            if (clipped == null) {
                continue;
            }
            graphics.guiRenderState.addGuiElement(new TextGlyphRenderState(
                graphics.pose(),
                entry.getValue(),
                argbColor,
                page.view(),
                sampler,
                scissor,
                clipped
            ));
        }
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

    /**
     * Renders a genuine Microsoft Fluent System Icon glyph at exact physical device pixels with
     * 0.0px optical ink-box centering inside {@code [x, x + logicalSize] x [y, y + logicalSize]}.
     */
    public boolean emitFluentIcon(
        GuiGraphicsExtractor graphics,
        int codePoint,
        boolean filled,
        float x,
        float y,
        float logicalSize,
        int argbColor,
        float deviceScale
    ) {
        if (!fluentIconsAvailable() || codePoint <= 0 || logicalSize <= 0f) {
            return false;
        }
        FT_Face face = filled
            ? (fluentFilledFace != null ? fluentFilledFace : fluentRegularFace)
            : (fluentRegularFace != null ? fluentRegularFace : fluentFilledFace);
        if (face == null) {
            return false;
        }
        if (activeAtlasPage() == null) {
            return false;
        }
        // Slight 1.06x optical scale compensates for Fluent 24px grid's built-in 2px internal padding.
        int pxSize = Math.max(10, Math.min(96, Math.round(logicalSize * deviceScale * 1.06f)));
        int faceTag = filled ? 101 : 100;
        GlyphMetrics g = getOrRasterizeSingleFace(faceTag, face, pxSize, codePoint, ICON_LOAD_FLAGS);
        if (g == null || g.width() <= 0 || g.height() <= 0 || g.pageIndex() < 0 || g.pageIndex() >= atlasPages.size()) {
            return false;
        }
        AtlasPage page = atlasPages.get(g.pageIndex());
        if (page.view().isClosed()) {
            return false;
        }

        float invScale = 1f / deviceScale;
        float centerX = (x + logicalSize * 0.5f) * deviceScale;
        float centerY = (y + logicalSize * 0.5f) * deviceScale;
        float gx0 = Math.round(centerX - g.width() * 0.5f) * invScale;
        float gy0 = Math.round(centerY - g.height() * 0.5f) * invScale;
        float gx1 = gx0 + g.width() * invScale;
        float gy1 = gy0 + g.height() * invScale;

        ScreenRectangle scissor = graphics.scissorStack.peek();
        ScreenRectangle rawBounds = SurfaceSdfRenderState.computeScreenBounds(graphics.pose(), gx0, gy0, gx1, gy1);
        ScreenRectangle clipped = scissor != null ? rawBounds.intersection(scissor) : rawBounds;
        if (clipped == null) {
            return true;
        }

        GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        List<TextGlyphRenderState.GlyphQuad> quads = List.of(
            new TextGlyphRenderState.GlyphQuad(gx0, gy0, gx1, gy1, g.u0(), g.v0(), g.u1(), g.v1())
        );
        graphics.guiRenderState.addGuiElement(new TextGlyphRenderState(
            graphics.pose(),
            quads,
            argbColor,
            page.view(),
            sampler,
            scissor,
            clipped
        ));
        return true;
    }

    private GlyphMetrics getOrRasterizeSingleFace(int faceTag, FT_Face face, int pxSize, int codePoint, int loadFlags) {
        GlyphKey key = new GlyphKey(faceTag, pxSize, codePoint);
        GlyphMetrics existing = cache.get(key);
        if (existing != null) {
            return existing;
        }
        int glyphIndex = FreeType.FT_Get_Char_Index(face, codePoint);
        if (glyphIndex == 0) {
            return null;
        }
        return rasterizeAndPack(key, face, glyphIndex, pxSize, loadFlags, false);
    }

    private GlyphMetrics getOrRasterize(FontRole role, FaceSet set, int pxSize, int codePoint) {
        if (set == null) {
            return null;
        }
        GlyphKey key = new GlyphKey(role.ordinal(), pxSize, codePoint);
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
        if (glyphIndex == 0) {
            for (FT_Face fb : set.fallbacks()) {
                int fbIndex = FreeType.FT_Get_Char_Index(fb, codePoint);
                if (fbIndex != 0) {
                    face = fb;
                    glyphIndex = fbIndex;
                    useCjk = codePoint >= 0x2E80;
                    break;
                }
            }
        }
        if (glyphIndex == 0 && codePoint != ' ') {
            glyphIndex = FreeType.FT_Get_Char_Index(face, '?');
        }
        return rasterizeAndPack(key, face, glyphIndex, pxSize, LOAD_FLAGS, useCjk);
    }

    private GlyphMetrics rasterizeAndPack(
        GlyphKey key,
        FT_Face face,
        int glyphIndex,
        int pxSize,
        int loadFlags,
        boolean fromCjk
    ) {
        FreeType.FT_Set_Pixel_Sizes(face, 0, pxSize);
        if (FreeType.FT_Load_Glyph(face, glyphIndex, loadFlags) != 0) {
            return null;
        }

        FT_GlyphSlot slot = face.glyph();
        FT_Bitmap bmp = slot.bitmap();
        int bw = bmp.width();
        int bh = bmp.rows();
        float advancePx = slot.advance().x() / 64f;

        if (bw <= 0 || bh <= 0) {
            GlyphMetrics empty = new GlyphMetrics(-1, 0, 0, 0, 0, 0, 0, 0, 0, advancePx, glyphIndex, fromCjk);
            cache.put(key, empty);
            return empty;
        }

        AtlasPage page = activeAtlasPage();
        if (page == null) {
            return null;
        }

        // Shelf-pack into the current 1024x1024 Vulkan R8_UNORM atlas page; append a fresh page if full
        // so already-queued draws referencing earlier pages in the same frame are NEVER invalidated!
        if (cursorX + bw + GLYPH_PAD >= ATLAS_SIZE) {
            cursorX = GLYPH_PAD;
            cursorY += shelfHeight + GLYPH_PAD;
            shelfHeight = 0;
        }
        if (cursorY + bh + GLYPH_PAD >= ATLAS_SIZE) {
            if (atlasPages.size() >= MAX_ATLAS_PAGES) {
                LOGGER.warn("RodelFontEngine reached max {} atlas pages; dropping overflow glyph U+{}", MAX_ATLAS_PAGES, Integer.toHexString(key.codePoint()));
                return null;
            }
            page = allocateAtlasPage();
            if (page == null) {
                return null;
            }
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
                    .writeToTexture(page.texture(), upload, 0, 0, destX, destY, bw, bh);
            } finally {
                MemoryUtil.memFree(upload);
            }
        }

        float invAtlas = 1f / ATLAS_SIZE;
        GlyphMetrics metrics = new GlyphMetrics(
            page.index(),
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
            fromCjk
        );
        cache.put(key, metrics);
        return metrics;
    }

    public void close() {
        for (AtlasPage page : atlasPages) {
            try { page.view().close(); } catch (Exception ignored) {}
            try { page.texture().close(); } catch (Exception ignored) {}
        }
        atlasPages.clear();
        cache.clear();
        opticalSpanCache.clear();

        for (FT_Face face : ownedFaces) {
            try { FreeType.FT_Done_Face(face); } catch (Throwable ignored) {}
        }
        ownedFaces.clear();
        faces.clear();
        fluentRegularFace = null;
        fluentFilledFace = null;

        if (ftLibrary != 0L) {
            try { FreeType.FT_Done_FreeType(ftLibrary); } catch (Throwable ignored) {}
            ftLibrary = 0L;
        }
        for (ByteBuffer buf : ownedBuffers) {
            try { MemoryUtil.memFree(buf); } catch (Throwable ignored) {}
        }
        ownedBuffers.clear();
        initialized = false;
        usable = false;
    }
}
