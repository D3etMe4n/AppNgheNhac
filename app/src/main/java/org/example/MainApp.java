package org.example;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;
import org.example.player.PlayerService;
import org.example.theme.ThemeManager;
import org.example.util.SessionManager;

/**
 * SonicFX — Spotify-inspired Navidrome music player built with JavaFX 21.
 *
 * <h3>Startup sequence</h3>
 * <ol>
 *   <li>Show the Login screen</li>
 *   <li>On successful login, transition to the Main view</li>
 *   <li>Apply theme (Dark + Boston Clay) via {@link ThemeManager}</li>
 * </ol>
 *
 * <h3>Architecture</h3>
 * <ul>
 *   <li>MVC: FXML layouts + separate controller classes</li>
 *   <li>Singletons: {@link ThemeManager}, {@link PlayerService}, {@link SessionManager}</li>
 *   <li>All network calls on background threads via {@code CompletableFuture}</li>
 * </ul>
 */
public class MainApp extends Application {

    /** Singleton reference so controllers can call {@code showMainView()} / {@code showLoginView()}. */
    private static MainApp instance;

    private Stage primaryStage;

    // ─────────────────────────────────────────────────────────────────────────
    // Application lifecycle
    // ─────────────────────────────────────────────────────────────────────────

    @Override
    public void start(Stage stage) throws Exception {
        instance = this;
        this.primaryStage = stage;

        stage.setTitle("SonicFX");
        stage.setMinWidth(1100);
        stage.setMinHeight(700);

        // Release resources cleanly when the window closes
        stage.setOnCloseRequest(evt -> {
            PlayerService.getInstance().dispose();
            SessionManager.getInstance().getClient();  // shutdown handled in dispose/logout
        });

        // ── Show login as the first screen ──────────────────────────────────
        showLoginView();
        stage.show();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // View transitions
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Loads and displays the login screen.
     * Can be called to log out and return from the main view.
     */
    public void showLoginView() {
        try {
            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource("/org/example/fxml/LoginView.fxml"));
            Parent root = loader.load();

            Scene scene = new Scene(root, 1100, 700);
            applyGlobalStylesheets(scene);

            // Init ThemeManager on the login scene too (so theme.css variables apply)
            ThemeManager tm = ThemeManager.getInstance();
            tm.init(scene);   // loads saved prefs; defaults to DARK + BOSTON_CLAY

            primaryStage.setScene(scene);
        } catch (Exception e) {
            System.err.println("[MainApp] Failed to load LoginView: " + e.getMessage());
            e.printStackTrace();
        }
    }

    /**
     * Loads and displays the main application window after successful login.
     * Called by {@link org.example.controller.LoginController} on success.
     */
    public void showMainView() {
        try {
            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource("/org/example/fxml/MainView.fxml"));
            Parent root = loader.load();

            Scene scene = new Scene(root, 1200, 760);
            applyGlobalStylesheets(scene);

            // Re-initialise ThemeManager on the new scene
            ThemeManager tm = ThemeManager.getInstance();
            tm.init(scene);   // re-applies saved theme to the new scene

            primaryStage.setScene(scene);
            primaryStage.setTitle("SonicFX — " +
                    SessionManager.getInstance().getUsername() + " @ " +
                    (SessionManager.getInstance().getClient() != null
                            ? SessionManager.getInstance().getClient().getServerUrl()
                            : ""));
        } catch (Exception e) {
            System.err.println("[MainApp] Failed to load MainView: " + e.getMessage());
            e.printStackTrace();
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Singleton accessor
    // ─────────────────────────────────────────────────────────────────────────

    /** @return the running application instance (for controller → MainApp callbacks) */
    public static MainApp getInstance() {
        return instance;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Entry point
    // ─────────────────────────────────────────────────────────────────────────

    public static void main(String[] args) {
        launch(args);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Private helpers
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Applies all global CSS stylesheets to a scene in the correct order:
     * <ol>
     *   <li>{@code theme.css} — design tokens / CSS variables</li>
     *   <li>{@code materialfx-overrides.css} — MFX component overrides</li>
     *   <li>{@code login.css} / {@code sidebar.css} / etc. — component-specific</li>
     * </ol>
     */
    private void applyGlobalStylesheets(Scene scene) {
        String[] sheets = {
            "/org/example/css/theme.css",
            "/org/example/css/materialfx-overrides.css",
            "/org/example/css/login.css",
            "/org/example/css/sidebar.css",
            "/org/example/css/controlbar.css",
            "/org/example/css/content.css"
        };
        for (String sheet : sheets) {
            var url = getClass().getResource(sheet);
            if (url != null) {
                scene.getStylesheets().add(url.toExternalForm());
            } else {
                System.err.println("[MainApp] Stylesheet not found: " + sheet);
            }
        }
    }
}