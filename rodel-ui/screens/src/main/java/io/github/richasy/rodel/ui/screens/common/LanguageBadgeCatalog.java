package io.github.richasy.rodel.ui.screens.common;

import io.github.richasy.rodel.ui.core.scene.TextureHandle;
import org.jspecify.annotations.Nullable;

import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Pure-Java catalog resolving Minecraft language locales to either:
 * <ul>
 *   <li>One of 17 curated apolitical graphic emblems (novelty, constructed, and classical
 *       languages such as Pirate Speak, LOLCAT, Upside-down, Esperanto, Toki Pona, Quenya,
 *       Klingon, Classical Chinese, Latin, Gothic, and Pre-reform Russian) packed into the
 *       compact 512x256 {@code language_emblems.png} GPU atlas; or</li>
 *   <li>A politically neutral, theme-native 90-degree architectural language plate label
 *       (following W3C &amp; Windows 11 best practices: CJK script tags {@code 简}/{@code 港}/{@code 繁}
 *       for Chinese variants, clear regional disambiguators for multi-region languages, and
 *       crisp ISO-639 uppercase tags for all other standard, regional, and mod-added locales).</li>
 * </ul>
 */
public final class LanguageBadgeCatalog {
    public static final String ATLAS_TEXTURE_ID = "rodel_ui:language_emblems";
    public static final int ATLAS_WIDTH = 512;
    public static final int ATLAS_HEIGHT = 256;
    public static final TextureHandle ATLAS_HANDLE = new TextureHandle(ATLAS_TEXTURE_ID, ATLAS_WIDTH, ATLAS_HEIGHT);

    public static final int GRID_COLS = 8;
    public static final int CELL_WIDTH = 64;
    public static final int CELL_HEIGHT = 48;
    public static final int TILE_WIDTH = 60;
    public static final int TILE_HEIGHT = 40;
    public static final int TILE_INSET_X = 2;
    public static final int TILE_INSET_Y = 4;

    public record EmblemTile(
        String code,
        int index,
        float u0,
        float v0,
        float u1,
        float v1
    ) {}

    private static final String[] SPECIAL_EMBLEM_CODES = {
        "en_pt", "lol_us", "en_ud", "enws", "enp",
        "eo_uy", "io_en", "isv", "jbo_en", "qya_aa",
        "tlh_aa", "tok", "vp_vl", "lzh", "la_la",
        "got_de", "rpr"
    };

    private static final Map<String, EmblemTile> EMBLEMS_BY_CODE;
    private static final Map<String, String> EXPLICIT_PLATE_LABELS = Map.ofEntries(
        // Chinese script variants: instantly recognizable, apolitical cultural characters
        Map.entry("zh_cn", "简"),
        Map.entry("zh_hk", "港"),
        Map.entry("zh_tw", "繁"),
        // Multi-region English
        Map.entry("en_au", "AU"),
        Map.entry("en_ca", "CA"),
        Map.entry("en_gb", "GB"),
        Map.entry("en_nz", "NZ"),
        Map.entry("en_us", "US"),
        // Multi-region Spanish
        Map.entry("es_ar", "AR"),
        Map.entry("es_cl", "CL"),
        Map.entry("es_ec", "EC"),
        Map.entry("es_es", "ES"),
        Map.entry("es_mx", "MX"),
        Map.entry("es_uy", "UY"),
        Map.entry("es_ve", "VE"),
        // Multi-region French
        Map.entry("fr_ca", "CA"),
        Map.entry("fr_ch", "CH"),
        Map.entry("fr_fr", "FR"),
        // Multi-region German
        Map.entry("de_at", "AT"),
        Map.entry("de_ch", "CH"),
        Map.entry("de_de", "DE"),
        // Multi-region Portuguese
        Map.entry("pt_br", "BR"),
        Map.entry("pt_pt", "PT"),
        // Multi-region Dutch
        Map.entry("nl_be", "BE"),
        Map.entry("nl_nl", "NL"),
        // Norwegian written standards
        Map.entry("no_no", "NB"),
        Map.entry("nn_no", "NN"),
        Map.entry("hn_no", "HN"),
        // Irregular historic/script codes
        Map.entry("qid", "ID"),
        Map.entry("zlm_arab", "MS"),
        Map.entry("esan", "AND"),
        Map.entry("cbk_zam", "CBK")
    );

    static {
        Map<String, EmblemTile> map = new HashMap<>();
        for (int i = 0; i < SPECIAL_EMBLEM_CODES.length; i++) {
            String code = SPECIAL_EMBLEM_CODES[i];
            int col = i % GRID_COLS;
            int row = i / GRID_COLS;
            float x0 = col * CELL_WIDTH + TILE_INSET_X;
            float y0 = row * CELL_HEIGHT + TILE_INSET_Y;
            map.put(code, new EmblemTile(
                code,
                i,
                x0 / ATLAS_WIDTH,
                y0 / ATLAS_HEIGHT,
                (x0 + TILE_WIDTH) / ATLAS_WIDTH,
                (y0 + TILE_HEIGHT) / ATLAS_HEIGHT
            ));
        }
        EMBLEMS_BY_CODE = Collections.unmodifiableMap(map);
    }

    private LanguageBadgeCatalog() {}

    /**
     * Resolves one of the 17 apolitical novelty/conlang/classical emblems, or returns {@code null}
     * for standard/regional/mod languages which render theme-native architectural code plates.
     */
    public static @Nullable EmblemTile resolveEmblem(@Nullable String languageCode) {
        if (languageCode == null || languageCode.isBlank()) {
            return null;
        }
        return EMBLEMS_BY_CODE.get(languageCode.trim().toLowerCase(Locale.ROOT));
    }

    /**
     * Resolves a concise, politically neutral 1-3 character architectural plate label for any
     * language code (standard, regional, or third-party resource-pack locale).
     */
    public static String plateLabel(@Nullable String languageCode) {
        if (languageCode == null || languageCode.isBlank()) {
            return "??";
        }
        String norm = languageCode.trim().toLowerCase(Locale.ROOT);
        String explicit = EXPLICIT_PLATE_LABELS.get(norm);
        if (explicit != null) {
            return explicit;
        }
        int sep = norm.indexOf('_');
        String primary = sep > 0 ? norm.substring(0, sep) : norm;
        String clean = primary.replaceAll("[^a-z0-9]", "").toUpperCase(Locale.ROOT);
        if (clean.isEmpty()) {
            return "??";
        }
        return clean.length() > 3 ? clean.substring(0, 3) : clean;
    }

    public static int emblemCount() {
        return EMBLEMS_BY_CODE.size();
    }
}
