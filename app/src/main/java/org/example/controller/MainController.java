package org.example.controller;

import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import org.example.api.SubsonicClient;
import org.example.player.PlayerService;
import org.example.util.SessionManager;

import java.io.IOException;

/**
 * Root controller for the main window (BorderPane).
 *
 * <p>Manages navigation between content views (Home, Albums, Artists,
 * Favorites, Playlists, Settings) by loading FXML files into the center
 * {@link StackPane}.</p>
 *
 * <p>It also holds references to the {@link SidebarController} and
 * {@link ControlBarController} injected via fx:include.</p>
 */
public class MainController {

    @FXML private StackPane            contentPane;
    @FXML private SidebarController    sidebarController;
    @FXML private ControlBarController controlBarController;

    // Injected once after FXML load
    private SubsonicClient client;

    @FXML
    private void initialize() {
        client = SessionManager.getInstance().getClient();
        // Wire sidebar to this controller so it can request navigation
        sidebarController.setMainController(this);
        // Wire control bar to this controller (for queue panel toggle)
        controlBarController.setMainController(this);
        // Initialize control bar player bindings
        controlBarController.initialize();
        // Default view
        navigateTo(ViewName.HOME);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Navigation
    // ─────────────────────────────────────────────────────────────────────────

    public enum ViewName {
        HOME, ALBUMS, ARTISTS, FAVORITES, PLAYLISTS, SETTINGS
    }

    /** Navigates to the specified view, replacing the center content. */
    public void navigateTo(ViewName view) {
        String fxml = switch (view) {
            case HOME      -> "/org/example/fxml/HomeView.fxml";
            case ALBUMS    -> "/org/example/fxml/AlbumView.fxml";
            case ARTISTS   -> "/org/example/fxml/ArtistView.fxml";
            case FAVORITES -> "/org/example/fxml/FavoritesView.fxml";
            case PLAYLISTS -> "/org/example/fxml/PlaylistView.fxml";
            case SETTINGS  -> "/org/example/fxml/SettingsView.fxml";
        };

        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource(fxml));
            Node content = loader.load();

            // Pass client to the content controller if it supports it
            Object controller = loader.getController();
            if (controller instanceof ClientAware ca) {
                ca.setClient(client);
            }

            contentPane.getChildren().setAll(content);
            // Highlight active nav item in sidebar
            sidebarController.setActive(view);
        } catch (IOException e) {
            System.err.println("[MainController] Failed to load view " + fxml + ": " + e.getMessage());
        }
    }

    /** Shows/hides the queue panel on the right side of the main window. */
    public void toggleQueuePanel() {
        BorderPane root = (BorderPane) contentPane.getParent();
        if (root.getRight() != null) {
            root.setRight(null);
        } else {
            try {
                FXMLLoader loader = new FXMLLoader(
                        getClass().getResource("/org/example/fxml/QueueView.fxml"));
                Node queuePanel = loader.load();
                root.setRight(queuePanel);
            } catch (IOException e) {
                System.err.println("[MainController] Failed to load queue panel: " + e.getMessage());
            }
        }
    }

    // Expose for ControlBarController
    public SubsonicClient getClient() { return client; }
}
