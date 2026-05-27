package org.example.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.ListCell;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import org.example.api.SubsonicClient;
import org.example.api.model.Playlist;
import org.example.util.AsyncTask;
import org.example.util.SessionManager;

import java.util.List;

/**
 * Controller for the left navigation sidebar.
 *
 * <p>Handles navigation item clicks and maintains the playlist list
 * at the bottom of the library section.</p>
 */
public class SidebarController {

    @FXML private Button   homeBtn;
    @FXML private Button   searchBtn;
    @FXML private Button   albumsBtn;
    @FXML private Button   artistsBtn;
    @FXML private Button   favoritesBtn;
    @FXML private Button   settingsNavBtn;
    @FXML private ListView<Playlist> playlistListView;
    @FXML private Label    usernameLabel;
    @FXML private Label    serverLabel;
    @FXML private Label    userAvatarLabel;

    private MainController mainController;
    private final ObservableList<Playlist> playlists = FXCollections.observableArrayList();

    @FXML
    private void initialize() {
        // Playlist list cell factory
        playlistListView.setItems(playlists);
        playlistListView.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(Playlist item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                } else {
                    setText(item.name);
                    getStyleClass().add("playlist-item");
                }
            }
        });

        // Click on playlist → navigate to it
        playlistListView.setOnMouseClicked(e -> {
            if (e.getClickCount() >= 1) {
                Playlist selected = playlistListView.getSelectionModel().getSelectedItem();
                if (selected != null && mainController != null) {
                    mainController.navigateTo(MainController.ViewName.PLAYLISTS);
                }
            }
        });

        // Set user info
        SessionManager sm = SessionManager.getInstance();
        if (sm.getClient() != null) {
            String username = sm.getUsername();
            String server   = sm.getClient().getServerUrl()
                               .replaceFirst("https?://", "")
                               .replaceFirst("/.*", "");
            usernameLabel.setText(username);
            serverLabel.setText(server);
            userAvatarLabel.setText(username.isEmpty() ? "?" :
                    String.valueOf(username.charAt(0)).toUpperCase());
        }

        // Load playlists in background
        loadPlaylists();
    }

    public void setMainController(MainController mc) {
        this.mainController = mc;
    }

    /** Highlights the active nav button based on the current view. */
    public void setActive(MainController.ViewName view) {
        clearActive();
        Button active = switch (view) {
            case HOME      -> homeBtn;
            case ALBUMS    -> albumsBtn;
            case ARTISTS   -> artistsBtn;
            case FAVORITES -> favoritesBtn;
            case PLAYLISTS -> null; // handled via playlist list selection
            case SETTINGS  -> settingsNavBtn;
            default        -> null;
        };
        if (active != null) active.getStyleClass().add("active");
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Navigation handlers
    // ─────────────────────────────────────────────────────────────────────────

    @FXML private void onHome()      { navigate(MainController.ViewName.HOME); }
    @FXML private void onSearch()    { navigate(MainController.ViewName.HOME); } // reuse home with search
    @FXML private void onAlbums()    { navigate(MainController.ViewName.ALBUMS); }
    @FXML private void onArtists()   { navigate(MainController.ViewName.ARTISTS); }
    @FXML private void onFavorites() { navigate(MainController.ViewName.FAVORITES); }
    @FXML private void onSettings()  { navigate(MainController.ViewName.SETTINGS); }

    @FXML
    private void onNewPlaylist() {
        // Simple inline dialog — controller prompts user via a TextInputDialog
        javafx.scene.control.TextInputDialog dialog = new javafx.scene.control.TextInputDialog("My Playlist");
        dialog.setTitle("New Playlist");
        dialog.setHeaderText("Create a new playlist");
        dialog.setContentText("Name:");
        dialog.showAndWait().ifPresent(name -> {
            if (!name.isBlank()) {
                SubsonicClient client = SessionManager.getInstance().getClient();
                if (client != null) {
                    AsyncTask.run(
                        () -> { client.createPlaylist(name).join(); return null; },
                        v -> loadPlaylists(),
                        err -> System.err.println("Create playlist failed: " + err.getMessage())
                    );
                }
            }
        });
    }

    @FXML
    private void onLogout() {
        SessionManager.getInstance().logout();
        org.example.MainApp.getInstance().showLoginView();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Private
    // ─────────────────────────────────────────────────────────────────────────

    private void navigate(MainController.ViewName view) {
        if (mainController != null) mainController.navigateTo(view);
    }

    private void clearActive() {
        for (Button btn : List.of(homeBtn, albumsBtn, artistsBtn, favoritesBtn, settingsNavBtn)) {
            btn.getStyleClass().remove("active");
        }
    }

    private void loadPlaylists() {
        SubsonicClient client = SessionManager.getInstance().getClient();
        if (client == null) return;
        AsyncTask.run(
            () -> client.getPlaylists().join(),
            result -> {
                playlists.setAll(result);
            },
            err -> System.err.println("[Sidebar] Failed to load playlists: " + err.getMessage())
        );
    }
}
