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
import net.fabricmc.loader.api.FabricLoader;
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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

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
    private static final String[] MISANS_REGULAR_FILES = {
        "MiSans-Regular.ttf", "MiSans-Regular.otf", "MiSans-Normal.ttf", "MiSans-Normal.otf", "MiSans.ttf"
    };
    private static final String[] MISANS_SEMIBOLD_FILES = {
        "MiSans-Medium.ttf", "MiSans-Medium.otf", "MiSans-Demibold.ttf", "MiSans-Demibold.otf",
        "MiSans-Semibold.ttf", "MiSans-Semibold.otf", "MiSans-Bold.ttf", "MiSans-Bold.otf"
    };
    private static final String[] MISANS_BOLD_FILES = {
        "MiSans-Bold.ttf", "MiSans-Bold.otf", "MiSans-Semibold.ttf", "MiSans-Semibold.otf",
        "MiSans-Demibold.ttf", "MiSans-Demibold.otf", "MiSans-Medium.ttf", "MiSans-Medium.otf"
    };

    private static volatile RodelFontEngine instance;

    private record FaceSet(FT_Face latin, FT_Face cjk, List<FT_Face> fallbacks) {}
    private record GlyphKey(int faceTag, int pixelSize, int codePoint) {}
    private record AtlasPage(int index, GpuTexture texture, GpuTextureView view) {}
    private record GlyphMetrics(
        int pageIndex,
        float u0, float v0, float u1, float v1,
        int bearingX, int bearingY, int width, int height,
        float advancePx, int glyphIndex, FT_Face face
    ) {}

    private long ftLibrary;
    private final Map<FontRole, FaceSet> faces = new EnumMap<>(FontRole.class);
    private final List<FT_Face> ownedFaces = new ArrayList<>();
    private final List<ByteBuffer> ownedBuffers = new ArrayList<>();
    private FT_Face fluentRegularFace;
    private FT_Face fluentFilledFace;
    private String activeFontFamily = "Vanilla";
    private final Map<GlyphKey, GlyphMetrics> cache = new HashMap<>();
    private final Map<Long, float[]> opticalSpanCache = new HashMap<>();

    private final List<AtlasPage> atlasPages = new ArrayList<>();
    private final List<AtlasPage> pendingRetirePages = new ArrayList<>();
    private final List<AtlasPage> retiredPages = new ArrayList<>();
    private int cursorX = GLYPH_PAD;
    private int cursorY = GLYPH_PAD;
    private int shelfHeight = 0;
    private boolean initialized;
    private boolean usable;
    private volatile boolean registeredInGpuRegistry;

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

    public String activeFontFamily() {
        if (!initialized) {
            initialize();
        }
        return activeFontFamily;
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
                releaseAllResources();
                return;
            }

            allocateAtlasPage();
            usable = !atlasPages.isEmpty();
            if (usable) {
                ensureRegisteredInGpuRegistry();
                LOGGER.info(
                    "RodelFontEngine initialized (FreeType 2 + paged {}x{} Vulkan R8_UNORM atlas, primaryFont={}, fluentIcons={})",
                    ATLAS_SIZE, ATLAS_SIZE, activeFontFamily, fluentRegularFace != null
                );
            } else {
                releaseAllResources();
            }
        } catch (Throwable t) {
            LOGGER.warn("Failed to initialize FreeType Vulkan font engine; falling back to vanilla Font", t);
            releaseAllResources();
            usable = false;
        }
    }

    private void ensureRegisteredInGpuRegistry() {
        if (!registeredInGpuRegistry) {
            registeredInGpuRegistry = true;
            GpuResourceRegistry.registerPreGuiPass("rodel_font_atlas_drain", 15, this::advanceRetiredAtlasPages);
            GpuResourceRegistry.registerCloseable(this::close);
        }
    }

    private void loadPlatformSystemFonts() {
        List<Path> customAndUserDirs = collectFontSearchDirs();
        Map<Path, ByteBuffer> loadedBuffers = new HashMap<>();
        FT_Face miRegular = loadFirstFaceInDirs(customAndUserDirs, loadedBuffers, MISANS_REGULAR_FILES);
        FT_Face miSemibold = miRegular != null
            ? loadFirstFaceInDirs(customAndUserDirs, loadedBuffers, MISANS_SEMIBOLD_FILES)
            : null;
        FT_Face miBold = miRegular != null
            ? loadFirstFaceInDirs(customAndUserDirs, loadedBuffers, MISANS_BOLD_FILES)
            : null;

        String windir = System.getenv("WINDIR");
        if (windir != null && !windir.isBlank()) {
            Path fontsDir = Path.of(windir, "Fonts");
            List<FT_Face> regFallbacks = loadWindowsFallbacks(fontsDir, loadedBuffers, false);
            List<FT_Face> boldFallbacks = loadWindowsFallbacks(fontsDir, loadedBuffers, true);
            if (miRegular != null) {
                FT_Face semi = miSemibold != null ? miSemibold : miRegular;
                FT_Face bold = miBold != null ? miBold : semi;
                faces.put(FontRole.UI_REGULAR, buildMiSansFaceSet(
                    miRegular,
                    loadCachedFace(fontsDir.resolve("segoeui.ttf"), loadedBuffers, 0L),
                    loadCachedFace(fontsDir.resolve("msyh.ttc"), loadedBuffers, 0L),
                    regFallbacks
                ));
                faces.put(FontRole.UI_SEMIBOLD, buildMiSansFaceSet(
                    semi,
                    loadCachedFace(fontsDir.resolve("seguisb.ttf"), loadedBuffers, 0L),
                    loadCachedFace(fontsDir.resolve("msyhbd.ttc"), loadedBuffers, 0L),
                    boldFallbacks
                ));
                faces.put(FontRole.UI_BOLD, buildMiSansFaceSet(
                    bold,
                    loadCachedFace(fontsDir.resolve("segoeuib.ttf"), loadedBuffers, 0L),
                    loadCachedFace(fontsDir.resolve("msyhbd.ttc"), loadedBuffers, 0L),
                    boldFallbacks
                ));
                loadWindowsLiterarySerifFaces(fontsDir, loadedBuffers, regFallbacks);
                activeFontFamily = "MiSans";
                return;
            }
            FaceSet regular = loadFaceSet(fontsDir, loadedBuffers, "segoeui.ttf", "msyh.ttc", regFallbacks);
            FaceSet semibold = loadFaceSet(fontsDir, loadedBuffers, "seguisb.ttf", "msyhbd.ttc", boldFallbacks);
            FaceSet bold = loadFaceSet(fontsDir, loadedBuffers, "segoeuib.ttf", "msyhbd.ttc", boldFallbacks);
            if (regular != null) {
                faces.put(FontRole.UI_REGULAR, regular);
                faces.put(FontRole.UI_SEMIBOLD, semibold != null ? semibold : regular);
                faces.put(FontRole.UI_BOLD, bold != null ? bold : (semibold != null ? semibold : regular));
                loadWindowsLiterarySerifFaces(fontsDir, loadedBuffers, regFallbacks);
                activeFontFamily = "Segoe UI + Microsoft YaHei";
                return;
            }
        }
        // Cross-platform macOS & Linux fallbacks.
        if (miRegular != null) {
            FT_Face semi = miSemibold != null ? miSemibold : miRegular;
            FT_Face bold = miBold != null ? miBold : semi;
            List<FT_Face> platformFallbacks = loadUnixPlatformFallbacks(loadedBuffers);
            faces.put(FontRole.UI_REGULAR, new FaceSet(miRegular, miRegular, platformFallbacks));
            faces.put(FontRole.UI_SEMIBOLD, new FaceSet(semi, semi, platformFallbacks));
            faces.put(FontRole.UI_BOLD, new FaceSet(bold, bold, platformFallbacks));
            loadUnixLiterarySerifFaces(loadedBuffers, platformFallbacks);
            activeFontFamily = "MiSans";
            return;
        }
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
                    loadUnixLiterarySerifFaces(loadedBuffers, List.of());
                    activeFontFamily = pair[1] + " + " + pair[2];
                    return;
                }
            }
        }
    }

    private void loadWindowsLiterarySerifFaces(
        Path fontsDir,
        Map<Path, ByteBuffer> loadedBuffers,
        List<FT_Face> regFallbacks
    ) {
        FT_Face latinRegular = loadFirstExistingFace(fontsDir, loadedBuffers, "georgia.ttf", "SitkaVF.ttf", "cambria.ttc");
        FT_Face latinItalic = loadFirstExistingFace(fontsDir, loadedBuffers, "georgiai.ttf", "SitkaVF-Italic.ttf", "cambriai.ttf");
        FT_Face cjkSerif = loadFirstExistingFace(fontsDir, loadedBuffers, "NotoSerifSC-VF.ttf", "STSONG.TTF", "simsun.ttc");
        FaceSet uiReg = faces.get(FontRole.UI_REGULAR);
        if (latinRegular == null && uiReg != null) {
            latinRegular = uiReg.latin();
        }
        if (cjkSerif == null && uiReg != null) {
            cjkSerif = uiReg.cjk();
        }
        if (latinRegular == null) {
            return;
        }
        FT_Face effectiveCjk = cjkSerif != null ? cjkSerif : latinRegular;
        List<FT_Face> merged = new ArrayList<>(regFallbacks.size() + 2);
        if (uiReg != null && uiReg.latin() != latinRegular) {
            merged.add(uiReg.latin());
        }
        if (uiReg != null && uiReg.cjk() != effectiveCjk) {
            merged.add(uiReg.cjk());
        }
        merged.addAll(regFallbacks);
        List<FT_Face> immutableFallbacks = List.copyOf(merged);
        faces.put(FontRole.SERIF_REGULAR, new FaceSet(latinRegular, effectiveCjk, immutableFallbacks));
        faces.put(
            FontRole.SERIF_ITALIC,
            new FaceSet(latinItalic != null ? latinItalic : latinRegular, effectiveCjk, immutableFallbacks)
        );
    }

    private void loadUnixLiterarySerifFaces(
        Map<Path, ByteBuffer> loadedBuffers,
        List<FT_Face> platformFallbacks
    ) {
        FT_Face latinRegular = loadFirstExistingAbsolute(loadedBuffers,
            "/System/Library/Fonts/Supplemental/Georgia.ttf",
            "/System/Library/Fonts/NewYork.ttf",
            "/usr/share/fonts/truetype/noto/NotoSerif-Regular.ttf",
            "/usr/share/fonts/truetype/dejavu/DejaVuSerif.ttf"
        );
        FT_Face latinItalic = loadFirstExistingAbsolute(loadedBuffers,
            "/System/Library/Fonts/Supplemental/Georgia Italic.ttf",
            "/System/Library/Fonts/NewYorkItalic.ttf",
            "/usr/share/fonts/truetype/noto/NotoSerif-Italic.ttf",
            "/usr/share/fonts/truetype/dejavu/DejaVuSerif-Oblique.ttf"
        );
        FT_Face cjkSerif = loadFirstExistingAbsolute(loadedBuffers,
            "/System/Library/Fonts/Supplemental/Songti.ttc",
            "/usr/share/fonts/opentype/noto/NotoSerifCJK-Regular.ttc",
            "/usr/share/fonts/noto-cjk/NotoSerifCJK-Regular.ttc"
        );
        FaceSet uiReg = faces.get(FontRole.UI_REGULAR);
        if (latinRegular == null) {
            if (uiReg != null) {
                faces.put(FontRole.SERIF_REGULAR, uiReg);
                faces.put(FontRole.SERIF_ITALIC, uiReg);
            }
            return;
        }
        FT_Face effectiveCjk = cjkSerif != null ? cjkSerif : (uiReg != null ? uiReg.cjk() : latinRegular);
        List<FT_Face> merged = new ArrayList<>(platformFallbacks.size() + 2);
        if (uiReg != null) {
            merged.add(uiReg.latin());
        }
        merged.addAll(platformFallbacks);
        List<FT_Face> immutableFallbacks = List.copyOf(merged);
        faces.put(FontRole.SERIF_REGULAR, new FaceSet(latinRegular, effectiveCjk, immutableFallbacks));
        faces.put(
            FontRole.SERIF_ITALIC,
            new FaceSet(latinItalic != null ? latinItalic : latinRegular, effectiveCjk, immutableFallbacks)
        );
    }

    private FT_Face loadFirstExistingFace(Path dir, Map<Path, ByteBuffer> loadedBuffers, String... names) {
        for (String name : names) {
            FT_Face face = loadCachedFace(dir.resolve(name), loadedBuffers, 0L);
            if (face != null) {
                return face;
            }
        }
        return null;
    }

    private FT_Face loadFirstExistingAbsolute(Map<Path, ByteBuffer> loadedBuffers, String... paths) {
        for (String p : paths) {
            FT_Face face = loadCachedFace(Path.of(p), loadedBuffers, 0L);
            if (face != null) {
                return face;
            }
        }
        return null;
    }

    private static FaceSet buildMiSansFaceSet(
        FT_Face miSansFace,
        FT_Face latinFallback,
        FT_Face cjkFallback,
        List<FT_Face> scriptFallbacks
    ) {
        List<FT_Face> merged = new ArrayList<>(scriptFallbacks.size() + 2);
        if (latinFallback != null) {
            merged.add(latinFallback);
        }
        if (cjkFallback != null) {
            merged.add(cjkFallback);
        }
        merged.addAll(scriptFallbacks);
        return new FaceSet(miSansFace, miSansFace, List.copyOf(merged));
    }

    private List<FT_Face> loadUnixPlatformFallbacks(Map<Path, ByteBuffer> loadedBuffers) {
        List<FT_Face> list = new ArrayList<>();
        for (String[] cand : new String[][] {
            {"/System/Library/Fonts", "SFNS.ttf"},
            {"/System/Library/Fonts", "PingFang.ttc"},
            {"/usr/share/fonts/noto", "NotoSans-Regular.ttf"},
            {"/usr/share/fonts/noto", "NotoSansCJK-Regular.ttc"},
            {"/usr/share/fonts/truetype/dejavu", "DejaVuSans.ttf"}
        }) {
            Path dir = Path.of(cand[0]);
            if (Files.isDirectory(dir)) {
                FT_Face face = loadCachedFace(dir.resolve(cand[1]), loadedBuffers, 0L);
                if (face != null) {
                    list.add(face);
                }
            }
        }
        return List.copyOf(list);
    }

    private static List<Path> collectFontSearchDirs() {
        Set<Path> dirs = new LinkedHashSet<>();
        try {
            Path configFonts = FabricLoader.getInstance().getConfigDir().resolve("rodel-ui").resolve("fonts");
            if (Files.isDirectory(configFonts)) {
                dirs.add(configFonts);
            }
        } catch (Throwable ignored) {
            // FabricLoader may not be initialized in standalone test contexts.
        }
        String localAppData = System.getenv("LOCALAPPDATA");
        if (localAppData != null && !localAppData.isBlank()) {
            Path userWinFonts = Path.of(localAppData, "Microsoft", "Windows", "Fonts");
            if (Files.isDirectory(userWinFonts)) {
                dirs.add(userWinFonts);
            }
        }
        String windir = System.getenv("WINDIR");
        if (windir != null && !windir.isBlank()) {
            Path sysWinFonts = Path.of(windir, "Fonts");
            if (Files.isDirectory(sysWinFonts)) {
                dirs.add(sysWinFonts);
            }
        }
        String userHome = System.getProperty("user.home");
        if (userHome != null && !userHome.isBlank()) {
            for (Path p : new Path[] {
                Path.of(userHome, "Library", "Fonts"),
                Path.of(userHome, ".local", "share", "fonts"),
                Path.of(userHome, ".fonts")
            }) {
                if (Files.isDirectory(p)) {
                    dirs.add(p);
                }
            }
        }
        for (String p : new String[] {
            "/Library/Fonts",
            "/usr/local/share/fonts",
            "/usr/share/fonts",
            "/usr/share/fonts/misans",
            "/usr/share/fonts/truetype/misans",
            "/usr/share/fonts/opentype/misans"
        }) {
            Path dir = Path.of(p);
            if (Files.isDirectory(dir)) {
                dirs.add(dir);
            }
        }
        return List.copyOf(dirs);
    }

    private FT_Face loadFirstFaceInDirs(
        List<Path> dirs,
        Map<Path, ByteBuffer> bufferCache,
        String[] fileNames
    ) {
        for (Path dir : dirs) {
            for (String fileName : fileNames) {
                FT_Face face = loadCachedFace(dir.resolve(fileName), bufferCache, 0L);
                if (face != null) {
                    return face;
                }
            }
        }
        return null;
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
            if (bytes.length == 0) {
                return null;
            }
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
        return new FaceSet(
            latinFace != null ? latinFace : cjkFace,
            cjkFace != null ? cjkFace : latinFace,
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
            ownedFaces.add(face);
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
            if (bytes.length == 0) {
                return null;
            }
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
        GpuTexture tex = null;
        GpuTextureView view = null;
        ByteBuffer clear = null;
        try {
            tex = device.createTexture("rodel_ui_freetype_atlas_" + pageIndex, usage, GpuFormat.R8_UNORM, ATLAS_SIZE, ATLAS_SIZE, 1, 1);
            view = device.createTextureView(tex);
            clear = MemoryUtil.memCalloc(ATLAS_SIZE * ATLAS_SIZE);
            device.createCommandEncoder().writeToTexture(tex, clear, 0, 0, 0, 0, ATLAS_SIZE, ATLAS_SIZE);
        } catch (Throwable t) {
            closeAtlasPageResources(view, tex);
            throw t;
        } finally {
            if (clear != null) {
                MemoryUtil.memFree(clear);
            }
        }
        AtlasPage page = new AtlasPage(pageIndex, tex, view);
        atlasPages.add(page);
        cursorX = GLYPH_PAD;
        cursorY = GLYPH_PAD;
        shelfHeight = 0;
        return page;
    }

    private AtlasPage activeAtlasPage() {
        if (atlasPages.isEmpty()) {
            cache.clear();
            return allocateAtlasPage();
        }
        AtlasPage last = atlasPages.getLast();
        if (last.texture().isClosed() || last.view().isClosed()) {
            // Retire all active pages cleanly rather than dropping live textures/views without closing.
            pendingRetirePages.addAll(atlasPages);
            atlasPages.clear();
            cache.clear();
            cursorX = GLYPH_PAD;
            cursorY = GLYPH_PAD;
            shelfHeight = 0;
            return allocateAtlasPage();
        }
        return last;
    }

    private void advanceRetiredAtlasPages() {
        closeAndClearPages(retiredPages);
        if (!pendingRetirePages.isEmpty()) {
            retiredPages.addAll(pendingRetirePages);
            pendingRetirePages.clear();
        }
    }

    private static void closeAndClearPages(List<AtlasPage> pages) {
        for (int i = 0, size = pages.size(); i < size; i++) {
            AtlasPage page = pages.get(i);
            closeAtlasPageResources(page.view(), page.texture());
        }
        pages.clear();
    }

    private static void closeAtlasPageResources(GpuTextureView view, GpuTexture texture) {
        if (view != null && !view.isClosed()) {
            try {
                view.close();
            } catch (Exception ignored) {
                // Safe cleanup.
            }
        }
        if (texture != null && !texture.isClosed()) {
            try {
                texture.close();
            } catch (Exception ignored) {
                // Safe cleanup.
            }
        }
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
        FT_Face prevFace = null;
        int i = 0;
        while (i < text.length()) {
            int cp = text.codePointAt(i);
            i += Character.charCount(cp);
            GlyphMetrics g = getOrRasterize(role, set, pxSize, cp);
            if (g == null) continue;
            if (prevGlyph != 0 && prevFace != null && prevFace == g.face()) {
                totalPx += queryKerning(prevFace, pxSize, prevGlyph, g.glyphIndex());
            }
            totalPx += g.advancePx();
            prevGlyph = g.glyphIndex();
            prevFace = g.face();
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

        int singlePageIdx = -1;
        List<TextGlyphRenderState.GlyphQuad> singleQuads = null;
        float sMinX = Float.POSITIVE_INFINITY;
        float sMinY = Float.POSITIVE_INFINITY;
        float sMaxX = Float.NEGATIVE_INFINITY;
        float sMaxY = Float.NEGATIVE_INFINITY;
        Map<Integer, List<TextGlyphRenderState.GlyphQuad>> quadsByPage = null;
        Map<Integer, float[]> boundsByPage = null;
        int estimatedQuads = Math.min(text.length(), 64);

        int prevGlyph = 0;
        FT_Face prevFace = null;
        int i = 0;
        while (i < text.length()) {
            int cp = text.codePointAt(i);
            i += Character.charCount(cp);
            GlyphMetrics g = getOrRasterize(role, set, pxSize, cp);
            if (g == null) continue;
            if (prevGlyph != 0 && prevFace != null && prevFace == g.face()) {
                cursorPx += queryKerning(prevFace, pxSize, prevGlyph, g.glyphIndex());
            }
            if (g.width() > 0 && g.height() > 0 && g.pageIndex() >= 0 && g.pageIndex() < atlasPages.size()) {
                float gx0 = (Math.round(cursorPx) + g.bearingX()) * invScale;
                float gy0 = (baselinePx - g.bearingY()) * invScale;
                float gx1 = gx0 + g.width() * invScale;
                float gy1 = gy0 + g.height() * invScale;
                TextGlyphRenderState.GlyphQuad quad = new TextGlyphRenderState.GlyphQuad(
                    gx0, gy0, gx1, gy1, g.u0(), g.v0(), g.u1(), g.v1()
                );
                int pIdx = g.pageIndex();
                if (quadsByPage == null) {
                    if (singlePageIdx < 0) {
                        singlePageIdx = pIdx;
                        singleQuads = new ArrayList<>(estimatedQuads);
                    }
                    if (singlePageIdx == pIdx) {
                        singleQuads.add(quad);
                        if (gx0 < sMinX) sMinX = gx0;
                        if (gy0 < sMinY) sMinY = gy0;
                        if (gx1 > sMaxX) sMaxX = gx1;
                        if (gy1 > sMaxY) sMaxY = gy1;
                    } else {
                        quadsByPage = new HashMap<>(4);
                        boundsByPage = new HashMap<>(4);
                        quadsByPage.put(singlePageIdx, singleQuads);
                        boundsByPage.put(singlePageIdx, new float[] {sMinX, sMinY, sMaxX, sMaxY});
                        singleQuads = null;
                    }
                }
                if (quadsByPage != null) {
                    List<TextGlyphRenderState.GlyphQuad> list = quadsByPage.get(pIdx);
                    if (list == null) {
                        list = new ArrayList<>(8);
                        quadsByPage.put(pIdx, list);
                        boundsByPage.put(pIdx, new float[] {gx0, gy0, gx1, gy1});
                    } else {
                        float[] b = boundsByPage.get(pIdx);
                        if (gx0 < b[0]) b[0] = gx0;
                        if (gy0 < b[1]) b[1] = gy0;
                        if (gx1 > b[2]) b[2] = gx1;
                        if (gy1 > b[3]) b[3] = gy1;
                    }
                    list.add(quad);
                }
            }
            cursorPx += g.advancePx();
            prevGlyph = g.glyphIndex();
            prevFace = g.face();
        }

        if (quadsByPage == null) {
            if (singleQuads == null || singleQuads.isEmpty()) {
                return;
            }
            AtlasPage page = atlasPages.get(singlePageIdx);
            if (page.view().isClosed()) {
                return;
            }
            ScreenRectangle scissor = graphics.scissorStack.peek();
            ScreenRectangle rawBounds = SurfaceSdfRenderState.computeScreenBounds(graphics.pose(), sMinX, sMinY, sMaxX, sMaxY);
            ScreenRectangle clipped = scissor != null ? rawBounds.intersection(scissor) : rawBounds;
            if (clipped == null) {
                return;
            }
            GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
            graphics.guiRenderState.addGuiElement(new TextGlyphRenderState(
                graphics.pose(),
                singleQuads,
                argbColor,
                page.view(),
                sampler,
                scissor,
                clipped
            ));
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
        return rasterizeAndPack(key, face, glyphIndex, pxSize, loadFlags);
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

        FT_Face face = set.latin();
        int glyphIndex = FreeType.FT_Get_Char_Index(face, codePoint);
        if (glyphIndex == 0 && set.cjk() != face) {
            int cjkIndex = FreeType.FT_Get_Char_Index(set.cjk(), codePoint);
            if (cjkIndex != 0) {
                face = set.cjk();
                glyphIndex = cjkIndex;
            }
        }
        if (glyphIndex == 0) {
            for (FT_Face fb : set.fallbacks()) {
                int fbIndex = FreeType.FT_Get_Char_Index(fb, codePoint);
                if (fbIndex != 0) {
                    face = fb;
                    glyphIndex = fbIndex;
                    break;
                }
            }
        }
        if (glyphIndex == 0 && codePoint != ' ') {
            glyphIndex = FreeType.FT_Get_Char_Index(face, '?');
        }
        return rasterizeAndPack(key, face, glyphIndex, pxSize, LOAD_FLAGS);
    }

    private GlyphMetrics rasterizeAndPack(
        GlyphKey key,
        FT_Face face,
        int glyphIndex,
        int pxSize,
        int loadFlags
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
            GlyphMetrics empty = new GlyphMetrics(-1, 0, 0, 0, 0, 0, 0, 0, 0, advancePx, glyphIndex, face);
            cache.put(key, empty);
            return empty;
        }

        AtlasPage page = activeAtlasPage();
        if (page == null) {
            return null;
        }

        // Shelf-pack into the current 1024x1024 Vulkan R8_UNORM atlas page; append a fresh page if full
        // so already-queued draws referencing earlier pages in the same frame are NEVER invalidated!
        // Pad R8_UNORM upload width to a 4-byte multiple so RenderPearl's shared Vulkan transient
        // staging ring always stays 4-byte aligned for subsequent RGBA8_UNORM uploads.
        int uploadW = (bw + 3) & ~3;
        if (cursorX + uploadW + GLYPH_PAD >= ATLAS_SIZE) {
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
        cursorX += uploadW + GLYPH_PAD;
        shelfHeight = Math.max(shelfHeight, bh);

        int pitch = Math.abs(bmp.pitch());
        ByteBuffer src = bmp.buffer(pitch * bh);
        if (src != null) {
            ByteBuffer upload = MemoryUtil.memCalloc(uploadW * bh);
            try {
                for (int row = 0; row < bh; row++) {
                    int srcOffset = row * pitch;
                    int dstOffset = row * uploadW;
                    for (int col = 0; col < bw; col++) {
                        upload.put(dstOffset + col, src.get(srcOffset + col));
                    }
                }
                RenderSystem.getDevice().createCommandEncoder()
                    .writeToTexture(page.texture(), upload, 0, 0, destX, destY, uploadW, bh);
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
            face
        );
        cache.put(key, metrics);
        return metrics;
    }

    public void close() {
        releaseAllResources();
        initialized = false;
        usable = false;
    }

    private void releaseAllResources() {
        closeAndClearPages(atlasPages);
        closeAndClearPages(pendingRetirePages);
        closeAndClearPages(retiredPages);
        cursorX = GLYPH_PAD;
        cursorY = GLYPH_PAD;
        shelfHeight = 0;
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
    }
}
