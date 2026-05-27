package org.example.util;

import org.example.api.SubsonicClient;
import org.example.theme.AccentColor;
import org.example.theme.AppTheme;

import java.io.*;
import java.nio.file.*;
import java.util.Properties;

/**
 * Persists user session data and preferences to a properties file.
 *
 * <p>Stored data:
 * <ul>
 *   <li>Server URL, username (NOT password — never persisted for security)</li>
 *   <li>Theme mode (dark/light) and accent color preference</li>
 * </ul>
 * </p>
 *
 * <p>The session file is stored at:
 * {@code ~/.sonicfx/session.properties}</p>
 */
public class SessionManager {

    private static SessionManager instance;

    // Preference keys
    private static final String KEY_SERVER_URL    = "server.url";
    private static final String KEY_USERNAME      = "session.username";
    private static final String KEY_THEME_MODE    = "theme.mode";
    private static final String KEY_ACCENT_COLOR  = "theme.accent";
    private static final String KEY_CUSTOM_ACCENT = "theme.accent.custom";

    // Defaults
    private static final String DEFAULT_SERVER_URL = "http://localhost:4533";
    private static final String DEFAULT_THEME      = "dark";
    private static final String DEFAULT_ACCENT     = AccentColor.BOSTON_CLAY.name();

    private final Path propsFile;
    private final Properties props = new Properties();

    // In-memory session state (not persisted)
    private SubsonicClient activeClient;

    // ─────────────────────────────────────────────────────────────────────────

    private SessionManager() {
        propsFile = Paths.get(System.getProperty("user.home"), ".sonicfx", "session.properties");
        load();
    }

    public static SessionManager getInstance() {
        if (instance == null) instance = new SessionManager();
        return instance;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // SubsonicClient (in-memory — set after login)
    // ─────────────────────────────────────────────────────────────────────────

    /** Stores the authenticated Subsonic client for the session. */
    public void setClient(SubsonicClient client) {
        this.activeClient = client;
    }

    /** @return the active SubsonicClient, or null if not logged in */
    public SubsonicClient getClient() {
        return activeClient;
    }

    /** @return true if a user is currently logged in */
    public boolean isLoggedIn() {
        return activeClient != null;
    }

    /** Clears the active session (logout). */
    public void logout() {
        if (activeClient != null) {
            activeClient.shutdown();
            activeClient = null;
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Server / Credentials (persisted)
    // ─────────────────────────────────────────────────────────────────────────

    public String getServerUrl() {
        return props.getProperty(KEY_SERVER_URL, DEFAULT_SERVER_URL);
    }

    public String getUsername() {
        return props.getProperty(KEY_USERNAME, "");
    }

    public void saveServerUrl(String url) {
        props.setProperty(KEY_SERVER_URL, url);
        save();
    }

    public void saveUsername(String username) {
        props.setProperty(KEY_USERNAME, username);
        save();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Theme Preferences (persisted)
    // ─────────────────────────────────────────────────────────────────────────

    public String getThemeMode() {
        return props.getProperty(KEY_THEME_MODE, DEFAULT_THEME);
    }

    public String getAccentColor() {
        return props.getProperty(KEY_ACCENT_COLOR, DEFAULT_ACCENT);
    }

    public String getCustomAccentHex() {
        return props.getProperty(KEY_CUSTOM_ACCENT, "");
    }

    public void saveThemeMode(String mode) {
        props.setProperty(KEY_THEME_MODE, mode);
        save();
    }

    public void saveAccentColor(String accentName) {
        props.setProperty(KEY_ACCENT_COLOR, accentName);
        save();
    }

    public void saveCustomAccentHex(String hex) {
        props.setProperty(KEY_CUSTOM_ACCENT, hex != null ? hex : "");
        save();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Persistence helpers
    // ─────────────────────────────────────────────────────────────────────────

    private void load() {
        if (Files.exists(propsFile)) {
            try (InputStream in = Files.newInputStream(propsFile)) {
                props.load(in);
            } catch (IOException e) {
                System.err.println("[SessionManager] Failed to load prefs: " + e.getMessage());
            }
        }
    }

    private void save() {
        try {
            Files.createDirectories(propsFile.getParent());
            try (OutputStream out = Files.newOutputStream(propsFile)) {
                props.store(out, "SonicFX Session & Preferences");
            }
        } catch (IOException e) {
            System.err.println("[SessionManager] Failed to save prefs: " + e.getMessage());
        }
    }
}
