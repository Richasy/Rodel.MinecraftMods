package io.github.richasy.rodel.ui.screens.hud;

import java.util.Locale;

/**
 * Localized text templates used by the in-game Survival HUD.
 */
public record HudStrings(
    String weatherClear,
    String weatherRain,
    String weatherStorm,
    String dayFormat,
    String infinityDuration
) {
    public static final HudStrings ENGLISH_DEFAULT = new HudStrings(
        "Clear",
        "Rain",
        "Storm",
        "Day %d",
        "\u221e"
    );

    public HudStrings {
        weatherClear = weatherClear != null ? weatherClear : "Clear";
        weatherRain = weatherRain != null ? weatherRain : "Rain";
        weatherStorm = weatherStorm != null ? weatherStorm : "Storm";
        dayFormat = dayFormat != null ? dayFormat : "Day %d";
        infinityDuration = infinityDuration != null ? infinityDuration : "\u221e";
    }

    /**
     * Resolves the localized weather label for {@code weather}.
     */
    public String formatWeather(HudState.WeatherKind weather) {
        if (weather == null) {
            return weatherClear;
        }
        return switch (weather) {
            case CLEAR -> weatherClear;
            case RAIN -> weatherRain;
            case THUNDER -> weatherStorm;
        };
    }

    /**
     * Formats a world day counter with {@link #dayFormat()}.
     */
    public String formatDay(long dayNumber) {
        long clamped = Math.max(0L, dayNumber);
        if (dayFormat.contains("%d")) {
            return String.format(Locale.ROOT, dayFormat, clamped);
        }
        if (dayFormat.contains("%s")) {
            return dayFormat.replace("%s", Long.toString(clamped));
        }
        return dayFormat + " " + clamped;
    }
}
