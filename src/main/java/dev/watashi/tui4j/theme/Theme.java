package dev.watashi.tui4j.theme;

import dev.watashi.tui4j.style.Color;

/**
 * Semantic color palette used by widgets and applications.
 *
 * @param brand        primary brand color (teal)
 * @param accent       secondary accent color (indigo)
 * @param text         primary text color
 * @param muted        secondary text color
 * @param faint        placeholder and disabled text color
 * @param success      positive status color
 * @param warn         warning status color
 * @param danger       error status color
 * @param border       default border color
 * @param selectionBg  selected-row background
 * @param selectionFg  selected-row foreground
 */
public record Theme(
        Color brand,
        Color accent,
        Color text,
        Color muted,
        Color faint,
        Color success,
        Color warn,
        Color danger,
        Color border,
        Color selectionBg,
        Color selectionFg) {

    private static final Theme DARK = new Theme(
            Color.hex("#5eead4"),
            Color.hex("#818cf8"),
            Color.hex("#e2e8f0"),
            Color.hex("#94a3b8"),
            Color.hex("#64748b"),
            Color.hex("#4ade80"),
            Color.hex("#fbbf24"),
            Color.hex("#f87171"),
            Color.hex("#334155"),
            Color.hex("#1e293b"),
            Color.hex("#f8fafc"));

    private static final Theme LIGHT = new Theme(
            Color.hex("#0d9488"),
            Color.hex("#4f46e5"),
            Color.hex("#0f172a"),
            Color.hex("#475569"),
            Color.hex("#94a3b8"),
            Color.hex("#16a34a"),
            Color.hex("#d97706"),
            Color.hex("#dc2626"),
            Color.hex("#cbd5e1"),
            Color.hex("#ccfbf1"),
            Color.hex("#0f172a"));

    /**
     * Returns the default dark theme with the teal/indigo palette.
     *
     * @return dark theme
     */
    public static Theme dark() {
        return DARK;
    }

    /**
     * Returns the light theme.
     *
     * @return light theme
     */
    public static Theme light() {
        return LIGHT;
    }
}
