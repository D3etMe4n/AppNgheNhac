package org.example.theme;

import javafx.collections.ObservableList;
import javafx.scene.Scene;
import org.example.util.SessionManager;

/**
 * Singleton responsible for all dynamic theme switching in SonicFX.
 *
 * <h3>How it works</h3>
 * <ol>
 *   <li>{@code theme.css} defines looked-up color variables on {@code .root}.</li>
 *   <li>Adding {@code "light-mode"} CSS class to the root node overrides the
 *       dark-mode colors (background/text) with light counterparts.</li>
 *   <li>Adding a {@code "theme-*"} class (e.g. {@code "theme-spotify-green"})
 *       overrides {@code -fx-accent-color} with the preset's hex value.</li>
 *   <li>For custom colors, an inline {@code style} string is injected directly
 *       onto the root node, overriding the CSS class variables.</li>
 * </ol>
 *
 * <h3>Persistence</h3>
 * All choices are persisted via {@link SessionManager}.
 *
 * <h3>Default</h3>
 * Dark mode + Boston Clay {@code #B8422E} — applied on first run.
 */
public class ThemeManager {

    private static ThemeManager instance;

    private Scene      scene;
    private AppTheme   currentTheme  = AppTheme.DARK;
    private AccentColor currentAccent = AccentColor.BOSTON_CLAY;
    private String     customHex;     // only non-null when accent == CUSTOM

    private ThemeManager() {}

    public static ThemeManager getInstance() {
        if (instance == null) instance = new ThemeManager();
        return instance;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Initialization
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Binds the ThemeManager to the application {@link Scene}.
     * Must be called once after the scene is created (in {@code MainApp.start()}).
     * Immediately applies the saved (or default) theme.
     *
     * @param scene the root scene of the application
     */
    public void init(Scene scene) {
        this.scene = scene;
        loadAndApplySaved();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Public API
    // ─────────────────────────────────────────────────────────────────────────

    /** Switches between Dark and Light mode. */
    public void setTheme(AppTheme theme) {
        applyThemeInternal(theme);
        SessionManager.getInstance().saveThemeMode(theme == AppTheme.LIGHT ? "light" : "dark");
    }

    /** Toggles between Dark and Light mode. */
    public void toggleTheme() {
        setTheme(currentTheme == AppTheme.DARK ? AppTheme.LIGHT : AppTheme.DARK);
    }

    /** Applies one of the built-in preset accent colors. */
    public void setAccent(AccentColor accent) {
        if (accent == AccentColor.CUSTOM) return; // use setCustomAccent() instead
        applyAccentInternal(accent);
        SessionManager.getInstance().saveAccentColor(accent.name());
        SessionManager.getInstance().saveCustomAccentHex("");
    }

    /**
     * Applies a fully custom accent color given as an HTML hex string
     * (e.g. {@code "#ff6600"}).
     *
     * <p>The accent color, a slightly lightened hover variant, and a
     * semi-transparent dim variant are all injected via inline style.</p>
     */
    public void setCustomAccent(String hex) {
        if (hex == null || hex.isBlank()) return;
        String normalised = hex.startsWith("#") ? hex : "#" + hex;
        applyCustomAccentInternal(normalised);
        SessionManager.getInstance().saveCustomAccentHex(normalised);
        SessionManager.getInstance().saveAccentColor(AccentColor.CUSTOM.name());
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Getters
    // ─────────────────────────────────────────────────────────────────────────

    public AppTheme    getCurrentTheme()  { return currentTheme; }
    public AccentColor getCurrentAccent() { return currentAccent; }
    public String      getCustomHex()     { return customHex; }
    public boolean     isDarkMode()       { return currentTheme == AppTheme.DARK; }

    // ─────────────────────────────────────────────────────────────────────────
    // Private — apply helpers
    // ─────────────────────────────────────────────────────────────────────────

    private void loadAndApplySaved() {
        SessionManager sm = SessionManager.getInstance();

        // --- Theme mode ---
        String savedMode = sm.getThemeMode(); // "dark" | "light"
        AppTheme theme = "light".equalsIgnoreCase(savedMode) ? AppTheme.LIGHT : AppTheme.DARK;
        applyThemeInternal(theme);

        // --- Accent ---
        String customHexSaved = sm.getCustomAccentHex();
        if (customHexSaved != null && !customHexSaved.isBlank()) {
            applyCustomAccentInternal(customHexSaved);
        } else {
            String accentName = sm.getAccentColor();
            AccentColor accent = AccentColor.fromName(accentName, AccentColor.BOSTON_CLAY);
            applyAccentInternal(accent);
        }
    }

    private void applyThemeInternal(AppTheme theme) {
        this.currentTheme = theme;
        ObservableList<String> cls = scene.getRoot().getStyleClass();
        if (theme == AppTheme.LIGHT) {
            if (!cls.contains("light-mode")) cls.add("light-mode");
        } else {
            cls.remove("light-mode");
        }
    }

    private void applyAccentInternal(AccentColor accent) {
        this.currentAccent = accent;
        this.customHex     = null;
        removeAllAccentClasses();
        // Clear any previously injected inline style
        scene.getRoot().setStyle("");
        if (accent.getCssClass() != null) {
            scene.getRoot().getStyleClass().add(accent.getCssClass());
        }
    }

    private void applyCustomAccentInternal(String hex) {
        this.currentAccent = AccentColor.CUSTOM;
        this.customHex     = hex;
        removeAllAccentClasses();

        // Derive a slightly lighter "hover" color
        String hoverHex = lighten(hex, 0.12);

        // Parse RGB components for rgba() dim value
        int r = Integer.parseInt(hex.substring(1, 3), 16);
        int g = Integer.parseInt(hex.substring(3, 5), 16);
        int b = Integer.parseInt(hex.substring(5, 7), 16);

        scene.getRoot().setStyle(String.format(
                "-fx-accent-color: %s;" +
                "-fx-accent-hover: %s;" +
                "-fx-accent-dim:   rgba(%d, %d, %d, 0.20);",
                hex, hoverHex, r, g, b
        ));
    }

    /** Removes all {@code theme-*} CSS classes from the root node. */
    private void removeAllAccentClasses() {
        ObservableList<String> cls = scene.getRoot().getStyleClass();
        for (AccentColor ac : AccentColor.values()) {
            if (ac.getCssClass() != null) cls.remove(ac.getCssClass());
        }
        // Also clear inline style that may have been set by a previous custom color
        scene.getRoot().setStyle("");
    }

    /**
     * Lightens a hex color by the given factor (0.0–1.0).
     * Each channel is moved {@code factor * (255 - channel)} toward white.
     */
    private String lighten(String hex, double factor) {
        int r = Integer.parseInt(hex.substring(1, 3), 16);
        int g = Integer.parseInt(hex.substring(3, 5), 16);
        int b = Integer.parseInt(hex.substring(5, 7), 16);
        r = Math.min(255, (int) (r + (255 - r) * factor));
        g = Math.min(255, (int) (g + (255 - g) * factor));
        b = Math.min(255, (int) (b + (255 - b) * factor));
        return String.format("#%02x%02x%02x", r, g, b);
    }
}
