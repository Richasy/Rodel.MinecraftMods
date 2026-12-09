package io.github.richasy.rodel.ui.screens.common;

import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.RecordingCanvas;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.settings.LanguageEntryModel;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class LanguageBadgeCatalogTest {

    private static final List<String> ALL_MC_26_3_LANGUAGES = List.of(
        "af_za", "ar_sa", "ast_es", "az_az", "ba_ru", "bar", "be_by", "be_latn", "bg_bg", "br_fr",
        "brb", "bs_ba", "ca_es", "cbk_zam", "cs_cz", "cv_cu", "cy_gb", "da_dk", "de_at", "de_ch",
        "de_de", "el_gr", "en_au", "en_ca", "en_gb", "en_nz", "en_pt", "en_ud", "en_us", "enp",
        "enws", "eo_uy", "es_ar", "es_cl", "es_ec", "es_es", "es_mx", "es_uy", "es_ve", "esan",
        "et_ee", "eu_es", "fa_ir", "fi_fi", "fil_ph", "fo_fo", "fr_ca", "fr_ch", "fr_fr", "fra_de",
        "fur_it", "fy_nl", "ga_ie", "gd_gb", "gl_es", "go_fr", "got_de", "hal_ua", "haw_us", "he_il",
        "hi_in", "hn_no", "hr_hr", "hu_hu", "hy_am", "id_id", "ig_ng", "io_en", "is_is", "isv",
        "it_it", "ja_jp", "jbo_en", "jv_id", "ka_ge", "kk_kz", "kn_in", "ko_kr", "ksh", "kw_gb",
        "ky_kg", "la_la", "lb_lu", "li_li", "lmo", "lo_la", "lol_us", "lt_lt", "lv_lv", "lzh",
        "mk_mk", "mn_mn", "ms_my", "mt_mt", "nah", "nds_de", "nl_be", "nl_nl", "nn_no", "no_no",
        "oc_fr", "ovd", "pl_pl", "pls", "pt_br", "pt_pt", "qcb_es", "qid", "qya_aa", "ro_ro",
        "rpr", "ru_ru", "ry_ua", "sah_sah", "se_no", "sk_sk", "sl_si", "so_so", "sq_al", "sr_cs",
        "sr_sp", "sv_se", "sxu", "szl", "ta_in", "th_th", "tl_ph", "tlh_aa", "tok", "tr_tr",
        "tt_ru", "tzo_mx", "uk_ua", "uz_uz", "val_es", "vec_it", "vi_vn", "vp_vl", "vro", "yi_de",
        "yo_ng", "zh_cn", "zh_hk", "zh_tw", "zlm_arab"
    );

    private static final List<String> SPECIAL_EMBLEM_LANGUAGES = List.of(
        "en_pt", "lol_us", "en_ud", "enws", "enp",
        "eo_uy", "io_en", "isv", "jbo_en", "qya_aa",
        "tlh_aa", "tok", "vp_vl", "lzh", "la_la",
        "got_de", "rpr"
    );

    @Test
    void all145LanguagesHaveApoliticalArchitecturalPlatesAnd17SpecialEmblems() {
        assertEquals(145, ALL_MC_26_3_LANGUAGES.size());
        assertEquals(17, LanguageBadgeCatalog.emblemCount());

        for (String code : SPECIAL_EMBLEM_LANGUAGES) {
            LanguageBadgeCatalog.EmblemTile tile = LanguageBadgeCatalog.resolveEmblem(code);
            assertNotNull(tile, "Expected curated emblem for special language: " + code);
            assertTrue(tile.u0() >= 0f && tile.u1() <= 1f && tile.u0() < tile.u1(), "Invalid U range for " + code);
            assertTrue(tile.v0() >= 0f && tile.v1() <= 1f && tile.v0() < tile.v1(), "Invalid V range for " + code);
        }

        // Standard and regional languages must NOT map to political/national flag textures.
        for (String code : ALL_MC_26_3_LANGUAGES) {
            if (!SPECIAL_EMBLEM_LANGUAGES.contains(code)) {
                assertNull(LanguageBadgeCatalog.resolveEmblem(code),
                    "Standard/regional language must use apolitical code plate, not a flag texture: " + code);
            }
            String plate = LanguageBadgeCatalog.plateLabel(code);
            assertFalse(plate.isBlank(), "Plate label must not be blank for " + code);
            assertTrue(plate.length() <= 3, "Plate label must stay compact (<=3 chars) for " + code + ": " + plate);
        }

        // Verify key apolitical labels (Chinese script tags + multi-region disambiguators + Indic/Thai ISO tags).
        assertEquals("简", LanguageBadgeCatalog.plateLabel("zh_cn"));
        assertEquals("港", LanguageBadgeCatalog.plateLabel("zh_hk"));
        assertEquals("繁", LanguageBadgeCatalog.plateLabel("zh_tw"));
        assertEquals("US", LanguageBadgeCatalog.plateLabel("en_us"));
        assertEquals("GB", LanguageBadgeCatalog.plateLabel("en_gb"));
        assertEquals("TA", LanguageBadgeCatalog.plateLabel("ta_in"));
        assertEquals("TH", LanguageBadgeCatalog.plateLabel("th_th"));
        assertEquals("JA", LanguageBadgeCatalog.plateLabel("ja_jp"));
        assertEquals("KO", LanguageBadgeCatalog.plateLabel("ko_kr"));
        assertEquals("YI", LanguageBadgeCatalog.plateLabel("yi_de"));
        assertEquals("KRY", LanguageBadgeCatalog.plateLabel("krypton_xx"));
    }

    @Test
    void languageRowRendersArchitecturalPlateForStandardAndAtlasTextureForSpecialEmblem() {
        LanguageRowNode specialRow = new LanguageRowNode(
            new LanguageEntryModel("en_pt", "Pirate Speak", "The Seven Seas", false, "en_pt pirate"),
            () -> "zh_cn",
            ignored -> {},
            "Active",
            true
        );
        LanguageRowNode chineseRow = new LanguageRowNode(
            new LanguageEntryModel("zh_cn", "简体中文", "中国大陆", false, "zh_cn chinese"),
            () -> "zh_cn",
            ignored -> {},
            "Active",
            false
        );

        UiRoot ui = new UiRoot(Ui.column().width(360f).gap(6f).children(specialRow, chineseRow));
        ui.setTheme(RodelThemes.DARK);
        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 400f, 200f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        assertEquals(1L, canvas.commands().stream()
            .filter(cmd -> cmd instanceof DrawCommand.Texture tex
                && LanguageBadgeCatalog.ATLAS_HANDLE.equals(tex.handle()))
            .count(), "Only special/conlang/classical languages should emit emblem atlas textures");

        assertTrue(canvas.commands().stream().anyMatch(
            cmd -> cmd instanceof DrawCommand.Text t && "简".equals(t.text())
        ), "Standard zh_cn row must render crisp architectural script plate '简'");
    }
}
