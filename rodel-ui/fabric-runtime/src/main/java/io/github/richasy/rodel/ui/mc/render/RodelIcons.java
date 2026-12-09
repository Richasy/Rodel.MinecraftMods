package io.github.richasy.rodel.ui.mc.render;

import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.mc.font.RodelFontEngine;
import io.github.richasy.rodel.ui.mc.render.IconSdfRenderState.Stroke;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Microsoft Fluent System Icons renderer backed by our device-pixel FreeType 2 Vulkan font engine
 * ({@code FluentSystemIcons-Regular.ttf} + {@code FluentSystemIcons-Filled.ttf}), with analytic
 * SDF continuous-line vector fallback when FreeType is unavailable.
 */
public final class RodelIcons {
    private static final float STROKE_HALF = 0.85f;
    private static final Map<IconId, List<Stroke>> GEOMETRY = new EnumMap<>(IconId.class);

    static {
        for (IconId id : IconId.values()) {
            GEOMETRY.put(id, buildGeometry(id));
        }
    }

    private RodelIcons() {}

    public static void draw(
        GuiGraphicsExtractor graphics,
        IconId icon,
        float x,
        float y,
        float size,
        int color,
        boolean filled,
        float designScale
    ) {
        if (icon == null || size <= 0f || ((color >>> 24) & 0xFF) == 0) {
            return;
        }
        RodelFontEngine ft = RodelFontEngine.get();
        if (ft.fluentIconsAvailable()) {
            boolean useFilled = filled || icon == IconId.PLAY;
            int cp = useFilled ? fluentFilledCodePoint(icon) : fluentRegularCodePoint(icon);
            if (cp > 0 && ft.emitFluentIcon(graphics, cp, useFilled, x, y, size, color, ft.currentDeviceScale(designScale))) {
                return;
            }
            if (useFilled) {
                int regCp = fluentRegularCodePoint(icon);
                if (regCp > 0 && ft.emitFluentIcon(graphics, regCp, false, x, y, size, color, ft.currentDeviceScale(designScale))) {
                    return;
                }
            }
        }
        if (RodelPipelines.iconAvailable()) {
            List<Stroke> strokes = GEOMETRY.get(icon);
            if (strokes != null && !strokes.isEmpty()) {
                IconSdfRenderState state = IconSdfRenderState.create(
                    graphics.pose(),
                    x,
                    y,
                    size,
                    color,
                    strokes,
                    graphics.scissorStack.peek()
                );
                if (state != null) {
                    graphics.guiRenderState.addGuiElement(state);
                    return;
                }
            }
        }
        drawFallback(graphics, icon, x, y, size, color);
    }

    private static int fluentRegularCodePoint(IconId icon) {
        return switch (icon) {
            case PLAY -> 0xF606;           // ic_fluent_play_24_regular
            case SERVER -> 0xF76C;         // ic_fluent_server_24_regular
            case WORLD -> 0xF3DB;          // ic_fluent_earth_24_regular
            case PEOPLE -> 0xF5A9;         // ic_fluent_people_24_regular
            case SETTINGS -> 0xF6AA;       // ic_fluent_settings_24_regular
            case EXIT -> 0xF6DA;           // ic_fluent_sign_out_24_regular
            case ARROW_RIGHT -> 0xF182;    // ic_fluent_arrow_right_24_regular
            case ARROW_LEFT -> 0xF15C;     // ic_fluent_arrow_left_24_regular
            case THEME_LIGHT -> 0xF8A2;    // ic_fluent_weather_sunny_24_regular
            case THEME_DARK -> 0xF87E;     // ic_fluent_weather_moon_24_regular
            case ACCESSIBILITY -> 0xF104;  // ic_fluent_accessibility_24_regular
            case LANGUAGE -> 0xF834;       // ic_fluent_translate_24_regular
            case LAYOUT -> 0xE8B1;         // ic_fluent_panel_left_24_regular
            case PACK -> 0xF336;           // ic_fluent_cube_24_regular
            case CHECK -> 0xF295;          // ic_fluent_checkmark_24_regular
            case CLOSE -> 0xF36A;          // ic_fluent_dismiss_24_regular
            case INFO -> 0xF4A4;           // ic_fluent_info_24_regular
            case SEARCH -> 0xF690;
            case CHEVRON_DOWN -> 0xF2A4;
            case CHEVRON_UP -> 0xF2B7;
            case CHEVRON_RIGHT -> 0xF2B1;
            case CHEVRON_LEFT -> 0xF2AB;
            case ADD -> 0xF10A;
            case SUBTRACT -> 0xEBD1;
            case DELETE -> 0xF34D;
            case EDIT -> 0xF3DE;
            case COPY -> 0xF32C;
            case REFRESH -> 0xF13E;
            case SYNC -> 0xF191;
            case FOLDER -> 0xF419;
            case FOLDER_OPEN -> 0xF42F;
            case VOLUME -> 0xEB43;
            case VOLUME_MUTE -> 0xEB4B;
            case MUSIC -> 0xE855;
            case KEYBOARD -> 0xF4B9;
            case DISPLAY -> 0xF35A;
            case CHAT -> 0xF287;
            case PERSON -> 0xF5BE;
            case SHIELD -> 0xF6BF;
            case SORT -> 0xF18B;
            case FILTER -> 0xF407;
            case BACKUP -> 0xF13A;
            case SAVE -> 0xF680;
            case WIFI -> 0xF8AD;
            case GLOBE -> 0xF45B;
            case LOCK -> 0xE790;
            case UNLOCK -> 0xE796;
            case WARNING -> 0xF86A;
            case ERROR -> 0xF3F2;
            case SUCCESS -> 0xF299;
            case STAR -> 0xF710;
            case PLUG -> 0xE99A;
            case LINK -> 0xF4E5;
            case MORE -> 0xE825;
            case RESET -> 0xF1A0;
            case UNDO -> 0xF19A;
            case SPARKLE -> 0xEB34;
            case TROPHY -> 0xF837;
            case STATS -> 0xF340;
            case GAMEPAD -> 0xF451;
            case EYE -> 0xE5F3;
            case EYE_OFF -> 0xE5F6;
            case WRENCH -> 0xF8C1;
            case SLIDERS -> 0xF588;
            case FONT -> 0xF7E5;
            case FLASH -> 0xE619;
            case CLOUD -> 0xF2E5;
            case ARROW_UP -> 0xF19C;
            case ARROW_DOWN -> 0xF149;
            case DISMISS_CIRCLE -> 0xF36E;
            case GRID -> 0xF463;
            case LIST -> 0xF4EE;
            case HOME -> 0xF481;
            case OPEN_EXTERNAL -> 0xF583;
            case LOCATE -> 0xF55F;         // ic_fluent_my_location_24_regular
            case CLOCK -> 0xF2DE;          // ic_fluent_clock_24_regular
            case COMPASS -> 0xF311;        // ic_fluent_compass_northwest_24_regular
            case WEATHER_RAIN -> 0xF887;   // ic_fluent_weather_rain_24_regular
            case WEATHER_STORM -> 0xF8A5;  // ic_fluent_weather_thunderstorm_24_regular
            case WEATHER_PARTLY_CLOUDY -> 0xF881; // ic_fluent_weather_partly_cloudy_day_24_regular
            case MOUNTAIN -> 0xF00E9;      // ic_fluent_mountain_trail_24_regular
            case HEART -> 0xF47A;          // ic_fluent_heart_24_regular
            case POTION -> 0xF1D8;         // ic_fluent_beaker_24_regular
            case CALENDAR -> 0xF223;       // ic_fluent_calendar_day_24_regular
            case FLAME -> 0xEF6A;          // ic_fluent_fire_24_regular
            case WATER_DROP -> 0xE591;     // ic_fluent_drop_24_regular
            case CROWN -> 0xF020F;         // ic_fluent_crown_24_regular
            case TARGET -> 0xF782;         // ic_fluent_target_24_regular
            case PIN -> 0xF602;            // ic_fluent_pin_24_regular
            case BOOK_OPEN -> 0xE179;      // ic_fluent_book_open_24_regular
            case BACKPACK -> 0xF8F3;       // ic_fluent_backpack_24_regular
            case TOOLBOX -> 0xF82F;        // ic_fluent_toolbox_24_regular
            case BOX -> 0xE1BC;            // ic_fluent_box_24_regular
            case CURSOR_CLICK -> 0xE446;   // ic_fluent_cursor_click_24_regular
        };
    }

    private static int fluentFilledCodePoint(IconId icon) {
        return switch (icon) {
            case PLAY -> 0xF610;           // ic_fluent_play_24_filled
            case SERVER -> 0xF784;         // ic_fluent_server_24_filled
            case WORLD -> 0xF3DA;          // ic_fluent_earth_24_filled
            case PEOPLE -> 0xF5B3;         // ic_fluent_people_24_filled
            case SETTINGS -> 0xF6B3;       // ic_fluent_settings_24_filled
            case EXIT -> 0xF6E3;           // ic_fluent_sign_out_24_filled
            case ARROW_RIGHT -> 0xF182;    // ic_fluent_arrow_right_24_filled
            case ARROW_LEFT -> 0xF15C;     // ic_fluent_arrow_left_24_filled
            case THEME_LIGHT -> 0xF8BA;    // ic_fluent_weather_sunny_24_filled
            case THEME_DARK -> 0xF896;     // ic_fluent_weather_moon_24_filled
            case ACCESSIBILITY -> 0xF104;  // ic_fluent_accessibility_24_filled
            case LANGUAGE -> 0xF84C;       // ic_fluent_translate_24_filled
            case LAYOUT -> 0xE8BF;         // ic_fluent_panel_left_24_filled
            case PACK -> 0xF336;           // ic_fluent_cube_24_filled
            case CHECK -> 0xF295;          // ic_fluent_checkmark_24_filled
            case CLOSE -> 0xF36A;          // ic_fluent_dismiss_24_filled
            case INFO -> 0xF4AB;           // ic_fluent_info_24_filled
            case SEARCH -> 0xF69A;
            case CHEVRON_DOWN -> 0xF2A4;
            case CHEVRON_UP -> 0xF2B7;
            case CHEVRON_RIGHT -> 0xF2B1;
            case CHEVRON_LEFT -> 0xF2AB;
            case ADD -> 0xF10A;
            case SUBTRACT -> 0xEBCB;
            case DELETE -> 0xF34D;
            case EDIT -> 0xF3DD;
            case COPY -> 0xF32C;
            case REFRESH -> 0xF13E;
            case SYNC -> 0xF191;
            case FOLDER -> 0xF41D;
            case FOLDER_OPEN -> 0xF433;
            case VOLUME -> 0xEB4C;
            case VOLUME_MUTE -> 0xEB54;
            case MUSIC -> 0xE863;
            case KEYBOARD -> 0xF4C3;
            case DISPLAY -> 0xF35A;
            case CHAT -> 0xF287;
            case PERSON -> 0xF5C8;
            case SHIELD -> 0xF6C8;
            case SORT -> 0xF18B;
            case FILTER -> 0xF406;
            case BACKUP -> 0xF13A;
            case SAVE -> 0xF68A;
            case WIFI -> 0xF8C5;
            case GLOBE -> 0xF45F;
            case LOCK -> 0xE79E;
            case UNLOCK -> 0xE7A4;
            case WARNING -> 0xF882;
            case ERROR -> 0xF3F1;
            case SUCCESS -> 0xF299;
            case STAR -> 0xF719;
            case PLUG -> 0xE9AC;
            case LINK -> 0xF4EF;
            case MORE -> 0xE833;
            case RESET -> 0xF1A0;
            case UNDO -> 0xF19A;
            case SPARKLE -> 0xEB3D;
            case TROPHY -> 0xF84F;
            case STATS -> 0xF340;
            case GAMEPAD -> 0xF455;
            case EYE -> 0xE600;
            case EYE_OFF -> 0xE603;
            case WRENCH -> 0xF8D9;
            case SLIDERS -> 0xF592;
            case FONT -> 0xF7FD;
            case FLASH -> 0xE626;
            case CLOUD -> 0xF2E5;
            case ARROW_UP -> 0xF19C;
            case ARROW_DOWN -> 0xF149;
            case DISMISS_CIRCLE -> 0xF36E;
            case GRID -> 0xF467;
            case LIST -> 0xF4F8;
            case HOME -> 0xF488;
            case OPEN_EXTERNAL -> 0xF58D;
            case LOCATE -> 0xF569;         // ic_fluent_my_location_24_filled
            case CLOCK -> 0xF2DE;          // ic_fluent_clock_24_filled
            case COMPASS -> 0xF311;        // ic_fluent_compass_northwest_24_filled
            case WEATHER_RAIN -> 0xF89F;   // ic_fluent_weather_rain_24_filled
            case WEATHER_STORM -> 0xF8BD;  // ic_fluent_weather_thunderstorm_24_filled
            case WEATHER_PARTLY_CLOUDY -> 0xF899; // ic_fluent_weather_partly_cloudy_day_24_filled
            case MOUNTAIN -> 0xF00E8;      // ic_fluent_mountain_trail_24_filled
            case HEART -> 0xF47E;          // ic_fluent_heart_24_filled
            case POTION -> 0xF1D8;         // ic_fluent_beaker_24_filled
            case CALENDAR -> 0xF223;       // ic_fluent_calendar_day_24_filled
            case FLAME -> 0xEF6A;          // ic_fluent_fire_24_filled
            case WATER_DROP -> 0xE59D;     // ic_fluent_drop_24_filled
            case CROWN -> 0xF020F;         // ic_fluent_crown_24_filled
            case TARGET -> 0xF79A;         // ic_fluent_target_24_filled
            case PIN -> 0xF60C;            // ic_fluent_pin_24_filled
            case BOOK_OPEN -> 0xE18D;      // ic_fluent_book_open_24_filled
            case BACKPACK -> 0xE143;       // ic_fluent_backpack_24_filled
            case TOOLBOX -> 0xF848;        // ic_fluent_toolbox_24_filled
            case BOX -> 0xE1D0;            // ic_fluent_box_24_filled
            case CURSOR_CLICK -> 0xE452;   // ic_fluent_cursor_click_24_filled
        };
    }

    private static List<Stroke> buildGeometry(IconId icon) {
        List<Stroke> out = new ArrayList<>();
        switch (icon) {
            case PLAY -> {
                // Crisp solid-looking play chevron triangle built from nested SDF capsules.
                path(out, 7.5f, 5f, 18.5f, 12f, 7.5f, 19f, 7.5f, 5f);
                seg(out, 9.5f, 8.2f, 14.5f, 12f, 1.35f);
                seg(out, 9.5f, 15.8f, 14.5f, 12f, 1.35f);
                seg(out, 9.5f, 8.2f, 9.5f, 15.8f, 1.35f);
            }
            case SERVER -> {
                box(out, 4, 4, 16, 6);
                box(out, 4, 14, 16, 6);
                disc(out, 7.5f, 7f, 1.1f);
                disc(out, 7.5f, 17f, 1.1f);
                seg(out, 14.5f, 7f, 17.5f, 7f, STROKE_HALF);
                seg(out, 14.5f, 17f, 17.5f, 17f, STROKE_HALF);
            }
            case WORLD, LANGUAGE, GLOBE -> {
                ring(out, 12, 12, 8.2f, 8.2f, STROKE_HALF);
                ring(out, 12, 12, 3.8f, 8.2f, STROKE_HALF * 0.9f);
                seg(out, 4f, 12f, 20f, 12f, STROKE_HALF * 0.9f);
            }
            case PEOPLE, PERSON -> {
                ring(out, 9.2f, 7.8f, 3.1f, 3.1f, STROKE_HALF);
                path(out, 3.2f, 20f, 3.5f, 16.8f, 5.8f, 14.4f, 9.2f, 13.6f, 12.6f, 14.4f, 14.8f, 16.8f, 15.2f, 20f);
                path(out, 15.6f, 5.4f, 17.8f, 6.2f, 18.6f, 8.2f, 17.6f, 10.2f, 15.6f, 10.8f);
                path(out, 17.4f, 14.4f, 19.6f, 15.8f, 20.8f, 18.0f, 20.8f, 20f);
            }
            case SETTINGS, SLIDERS -> {
                for (float row : new float[] {6f, 12f, 18f}) {
                    seg(out, 3.8f, row, 20.2f, row, STROKE_HALF);
                }
                disc(out, 8.5f, 6f, 2.2f);
                disc(out, 15.8f, 12f, 2.2f);
                disc(out, 10.2f, 18f, 2.2f);
            }
            case EXIT -> {
                path(out, 10.5f, 4.2f, 4.5f, 4.2f, 4.5f, 19.8f, 10.5f, 19.8f);
                seg(out, 9.5f, 12f, 20.2f, 12f, STROKE_HALF);
                path(out, 16.2f, 8f, 20.2f, 12f, 16.2f, 16f);
            }
            case ARROW_RIGHT, CHEVRON_RIGHT -> path(out, 9.2f, 5.5f, 15.8f, 12f, 9.2f, 18.5f);
            case ARROW_LEFT, CHEVRON_LEFT -> path(out, 15.8f, 5.5f, 9.2f, 12f, 15.8f, 18.5f);
            case ARROW_UP, CHEVRON_UP -> path(out, 5.5f, 15.2f, 12f, 8.8f, 18.5f, 15.2f);
            case ARROW_DOWN, CHEVRON_DOWN -> path(out, 5.5f, 8.8f, 12f, 15.2f, 18.5f, 8.8f);
            case LAYOUT -> {
                box(out, 3.5f, 4.5f, 17f, 15f);
                seg(out, 9.5f, 4.5f, 9.5f, 19.5f, STROKE_HALF);
            }
            case PACK -> {
                path(out, 12f, 3.2f, 20.5f, 7.8f, 20.5f, 16.4f, 12f, 21f, 3.5f, 16.4f, 3.5f, 7.8f, 12f, 3.2f);
                path(out, 3.5f, 7.8f, 12f, 12.4f, 20.5f, 7.8f);
                seg(out, 12f, 12.4f, 12f, 21f, STROKE_HALF);
            }
            case THEME_LIGHT -> {
                ring(out, 12f, 12f, 4.2f, 4.2f, STROKE_HALF);
                seg(out, 12f, 2.6f, 12f, 5.0f, STROKE_HALF);
                seg(out, 12f, 19.0f, 12f, 21.4f, STROKE_HALF);
                seg(out, 2.6f, 12f, 5.0f, 12f, STROKE_HALF);
                seg(out, 19.0f, 12f, 21.4f, 12f, STROKE_HALF);
                seg(out, 5.3f, 5.3f, 7.1f, 7.1f, STROKE_HALF);
                seg(out, 16.9f, 16.9f, 18.7f, 18.7f, STROKE_HALF);
                seg(out, 18.7f, 5.3f, 16.9f, 7.1f, STROKE_HALF);
                seg(out, 7.1f, 16.9f, 5.3f, 18.7f, STROKE_HALF);
            }
            case THEME_DARK -> {
                // Crisp crescent moon silhouette.
                path(out, 15.5f, 4.2f, 11.2f, 5.2f, 7.8f, 8.2f, 6.8f, 12.2f, 7.8f, 16.2f, 11.2f, 19.2f, 15.5f, 19.8f, 19.2f, 17.5f);
                path(out, 15.5f, 4.2f, 13.6f, 7.5f, 13.2f, 11.5f, 14.4f, 15.0f, 17.2f, 17.0f, 19.2f, 17.5f);
            }
            case ACCESSIBILITY -> {
                disc(out, 12f, 4.8f, 1.8f);
                seg(out, 4.5f, 9.5f, 19.5f, 9.5f, STROKE_HALF);
                seg(out, 12f, 9.5f, 12f, 14.5f, STROKE_HALF);
                seg(out, 12f, 14.5f, 8.0f, 20.5f, STROKE_HALF);
                seg(out, 12f, 14.5f, 16.0f, 20.5f, STROKE_HALF);
            }
            case CHECK, SUCCESS -> path(out, 4.5f, 12.2f, 9.8f, 17.6f, 19.8f, 6.4f);
            case CLOSE, DISMISS_CIRCLE -> {
                seg(out, 5.5f, 5.5f, 18.5f, 18.5f, STROKE_HALF);
                seg(out, 18.5f, 5.5f, 5.5f, 18.5f, STROKE_HALF);
            }
            case SEARCH -> {
                ring(out, 10.5f, 10.5f, 5.8f, 5.8f, STROKE_HALF);
                seg(out, 14.8f, 14.8f, 19.6f, 19.6f, STROKE_HALF);
            }
            case ADD -> {
                seg(out, 12f, 5f, 12f, 19f, STROKE_HALF);
                seg(out, 5f, 12f, 19f, 12f, STROKE_HALF);
            }
            case SUBTRACT -> seg(out, 5f, 12f, 19f, 12f, STROKE_HALF);
            case INFO, WARNING, ERROR -> {
                ring(out, 12f, 12f, 8.5f, 8.5f, STROKE_HALF);
                disc(out, 12f, 7.8f, 1.1f);
                seg(out, 12f, 11.2f, 12f, 16.8f, STROKE_HALF);
            }
            case LOCATE -> {
                ring(out, 12f, 12f, 6.2f, 6.2f, STROKE_HALF);
                disc(out, 12f, 12f, 2.0f);
                seg(out, 12f, 2.8f, 12f, 5.8f, STROKE_HALF);
                seg(out, 12f, 18.2f, 12f, 21.2f, STROKE_HALF);
                seg(out, 2.8f, 12f, 5.8f, 12f, STROKE_HALF);
                seg(out, 18.2f, 12f, 21.2f, 12f, STROKE_HALF);
            }
            case CLOCK -> {
                ring(out, 12f, 12f, 8.2f, 8.2f, STROKE_HALF);
                seg(out, 12f, 12f, 12f, 7.2f, STROKE_HALF);
                seg(out, 12f, 12f, 15.8f, 13.8f, STROKE_HALF);
            }
            case COMPASS, TARGET -> {
                ring(out, 12f, 12f, 8.2f, 8.2f, STROKE_HALF);
                path(out, 15.5f, 8.5f, 13.4f, 13.4f, 8.5f, 15.5f, 10.6f, 10.6f, 15.5f, 8.5f);
            }
            case MOUNTAIN -> {
                path(out, 3.2f, 18.5f, 9.5f, 7.2f, 14.0f, 14.5f, 16.5f, 10.8f, 20.8f, 18.5f, 3.2f, 18.5f);
            }
            case HEART -> {
                path(out, 12f, 19.2f, 4.6f, 12.2f, 4.6f, 8.2f, 8.2f, 5.4f, 12f, 8.6f, 15.8f, 5.4f, 19.4f, 8.2f, 19.4f, 12.2f, 12f, 19.2f);
            }
            case BOOK_OPEN -> {
                box(out, 3.5f, 5.5f, 8.5f, 13f);
                box(out, 12f, 5.5f, 8.5f, 13f);
            }
            case BACKPACK, TOOLBOX, BOX -> {
                box(out, 4.5f, 6.5f, 15f, 13f);
                seg(out, 8.5f, 6.5f, 8.5f, 4.2f, STROKE_HALF);
                seg(out, 8.5f, 4.2f, 15.5f, 4.2f, STROKE_HALF);
                seg(out, 15.5f, 4.2f, 15.5f, 6.5f, STROKE_HALF);
            }
            case CURSOR_CLICK -> {
                path(out, 9f, 9f, 11.2f, 19.2f, 14.2f, 15.4f, 19.2f, 14.2f, 9f, 9f);
                seg(out, 4.2f, 9.2f, 6.4f, 9.2f, STROKE_HALF * 0.85f);
                seg(out, 9.2f, 4.2f, 9.2f, 6.4f, STROKE_HALF * 0.85f);
                seg(out, 5.4f, 5.4f, 7.0f, 7.0f, STROKE_HALF * 0.85f);
            }
            case WEATHER_RAIN, WEATHER_STORM, WEATHER_PARTLY_CLOUDY, POTION, CALENDAR, FLAME,
                WATER_DROP, CROWN, PIN, DELETE, EDIT, COPY, REFRESH, SYNC, FOLDER, FOLDER_OPEN,
                VOLUME, VOLUME_MUTE, MUSIC, KEYBOARD, DISPLAY, CHAT, SHIELD, SORT, FILTER, BACKUP,
                SAVE, WIFI, LOCK, UNLOCK, STAR, PLUG, LINK, MORE, RESET, UNDO, SPARKLE, TROPHY,
                STATS, GAMEPAD, EYE, EYE_OFF, WRENCH, FONT, FLASH, CLOUD, GRID, LIST, HOME,
                OPEN_EXTERNAL -> {
                box(out, 4.5f, 4.5f, 15f, 15f);
                disc(out, 12f, 12f, 1.8f);
            }
        }
        return List.copyOf(out);
    }

    private static void seg(List<Stroke> out, float x0, float y0, float x1, float y1, float halfW) {
        out.add(new Stroke(0f, x0, y0, x1, y1, halfW));
    }

    private static void path(List<Stroke> out, float... pts) {
        for (int i = 2; i < pts.length; i += 2) {
            seg(out, pts[i - 2], pts[i - 1], pts[i], pts[i + 1], STROKE_HALF);
        }
    }

    private static void box(List<Stroke> out, float x, float y, float w, float h) {
        path(out, x, y, x + w, y, x + w, y + h, x, y + h, x, y);
    }

    private static void ring(List<Stroke> out, float cx, float cy, float rx, float ry, float halfW) {
        out.add(new Stroke(1f, cx, cy, rx, ry, halfW));
    }

    private static void disc(List<Stroke> out, float cx, float cy, float r) {
        out.add(new Stroke(2f, cx, cy, r, r, 0f));
    }

    private static void drawFallback(GuiGraphicsExtractor g, IconId icon, float x, float y, float size, int color) {
        int ix = Math.round(x);
        int iy = Math.round(y);
        int is = Math.max(4, Math.round(size));
        g.outline(ix + 2, iy + 2, is - 4, is - 4, color);
    }
}
