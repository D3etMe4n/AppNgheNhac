package org.example.theme;

/**
 * Preset accent color choices available in Settings.
 * Each preset maps to a CSS class added to the scene root, which overrides
 * the {@code -fx-accent-color} looked-up color variable defined in theme.css.
 *
 * <p>The {@link #CUSTOM} entry uses an inline style instead of a CSS class,
 * injected by {@link ThemeManager#setCustomAccent(String)}.</p>
 */
public enum AccentColor {

    /** Boston Clay — warm terracotta red. Default accent. */
    BOSTON_CLAY("Boston Clay", "#B8422E", "theme-boston-clay"),

    /** Spotify Green — classic streaming green. */
    SPOTIFY_GREEN("Spotify Green", "#1DB954", "theme-spotify-green"),

    /** Ocean Blue — cool sky blue. */
    OCEAN_BLUE("Ocean Blue", "#0ea5e9", "theme-ocean-blue"),

    /** Violet — rich purple. */
    VIOLET("Violet", "#8b5cf6", "theme-violet"),

    /** Rose — vibrant pink-red. */
    ROSE("Rose", "#f43f5e", "theme-rose"),

    /** Amber — warm golden orange. */
    AMBER("Amber", "#f59e0b", "theme-amber"),

    /** Custom — accent hex injected via inline style by ThemeManager. */
    CUSTOM("Custom", null, null);

    // ─────────────────────────────────────────────────────────────────────────

    private final String displayName;
    private final String defaultHex;
    private final String cssClass;      // CSS class added to scene root

    AccentColor(String displayName, String defaultHex, String cssClass) {
        this.displayName = displayName;
        this.defaultHex  = defaultHex;
        this.cssClass    = cssClass;
    }

    public String getDisplayName() { return displayName; }
    public String getDefaultHex()  { return defaultHex; }
    public String getCssClass()    { return cssClass; }

    /**
     * Finds an AccentColor by its enum name (case-insensitive),
     * returning {@code fallback} if not found.
     */
    public static AccentColor fromName(String name, AccentColor fallback) {
        if (name == null) return fallback;
        for (AccentColor ac : values()) {
            if (ac.name().equalsIgnoreCase(name)) return ac;
        }
        return fallback;
    }
}
