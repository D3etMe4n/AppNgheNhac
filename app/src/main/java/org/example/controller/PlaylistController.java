package org.example.controller;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import org.kordamp.ikonli.javafx.FontIcon;
import org.example.api.SubsonicClient;
import org.example.api.model.Playlist;
import org.example.api.model.Song;
import org.example.player.PlayerService;
import org.example.util.AsyncTask;
import org.example.util.ImageCache;

import java.util.ArrayList;
import java.util.List;

/**
 * Two-panel playlist manager: playlist list on the left, song detail on the right.
 */
public class PlaylistController implements ClientAware {

    // Left panel
    @FXML private VBox           loadingPlaylists;
    @FXML private ListView<Playlist> playlistListView;

    // Right panel
    @FXML private VBox           noSelectionPane;
    @FXML private VBox           playlistDetailPane;
    @FXML private VBox           loadingSongs;
    @FXML private ScrollPane     songsScrollPane;
    @FXML private VBox           songListContainer;
    @FXML private Label          playlistNameLabel;
    @FXML private Label          playlistInfoLabel;
    @FXML private Button         playAllBtn;

    private SubsonicClient client;
    private final ObservableList<Playlist> playlists = FXCollections.observableArrayList();
    private List<Song> currentSongs = new ArrayList<>();
    private Playlist selectedPlaylist;

    @Override
    public void setClient(SubsonicClient client) {
        this.client = client;
        setupListView();
        loadPlaylists();
    }

    private void setupListView() {
        playlistListView.setItems(playlists);
        playlistListView.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(Playlist item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) { setText(null); setGraphic(null); return; }
                VBox box = new VBox(2);
                Label name = new Label(item.toString());
                name.getStyleClass().add("song-title-label");
                Label info = new Label(item.getSongCountLabel() + " • " + item.getFormattedDuration());
                info.getStyleClass().add("song-artist-label");
                box.getChildren().addAll(name, info);
                setGraphic(box);
                setText(null);
            }
        });

        playlistListView.getSelectionModel().selectedItemProperty().addListener((obs, old, selected) -> {
            if (selected != null) onPlaylistSelected(selected);
        });
    }

    private void loadPlaylists() {
        loadingPlaylists.setVisible(true);
        playlistListView.setVisible(false);

        AsyncTask.run(
            () -> client.getPlaylists().join(),
            result -> {
                playlists.setAll(result);
                loadingPlaylists.setVisible(false);
                playlistListView.setVisible(true);
            },
            err -> {
                loadingPlaylists.setVisible(false);
                System.err.println("[PlaylistController] " + err.getMessage());
            }
        );
    }

    private void onPlaylistSelected(Playlist playlist) {
        selectedPlaylist = playlist;
        noSelectionPane.setVisible(false);
        playlistDetailPane.setVisible(true);
        playlistNameLabel.setText(playlist.name);
        playlistInfoLabel.setText(playlist.getSongCountLabel() + " • " + playlist.getFormattedDuration());

        loadingSongs.setVisible(true);
        songsScrollPane.setVisible(false);

        AsyncTask.run(
            () -> client.getPlaylistSongs(playlist.id).join(),
            songs -> {
                currentSongs = songs;
                buildSongList();
                loadingSongs.setVisible(false);
                songsScrollPane.setVisible(true);
            },
            err -> {
                loadingSongs.setVisible(false);
                System.err.println("[PlaylistController] Load songs failed: " + err.getMessage());
            }
        );
    }

    @FXML
    private void onPlayAll() {
        if (!currentSongs.isEmpty() && client != null)
            PlayerService.getInstance().playAll(currentSongs, 0, client);
    }

    @FXML
    private void onNewPlaylist() {
        TextInputDialog dialog = new TextInputDialog("New Playlist");
        dialog.setTitle("New Playlist");
        dialog.setHeaderText("Create a new playlist");
        dialog.setContentText("Name:");
        dialog.showAndWait().ifPresent(name -> {
            if (!name.isBlank()) {
                AsyncTask.run(
                    () -> { client.createPlaylist(name).join(); return null; },
                    v -> loadPlaylists(),
                    err -> System.err.println("Create playlist failed: " + err.getMessage())
                );
            }
        });
    }

    private void buildSongList() {
        songListContainer.getChildren().clear();
        for (int i = 0; i < currentSongs.size(); i++) {
            songListContainer.getChildren().add(buildSongRow(currentSongs.get(i), i));
        }
    }

    private HBox buildSongRow(Song song, int index) {
        HBox row = new HBox(12);
        row.getStyleClass().add("song-row");
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(4, 16, 4, 16));

        Label idx = new Label(String.valueOf(index + 1));
        idx.getStyleClass().add("song-index-label");
        idx.setMinWidth(24);

        VBox textBox = new VBox(2);
        Label title  = new Label(song.getDisplayTitle());
        title.getStyleClass().add("song-title-label");
        Label artist = new Label(song.getDisplayArtist());
        artist.getStyleClass().add("song-artist-label");
        textBox.getChildren().addAll(title, artist);
        HBox.setHgrow(textBox, Priority.ALWAYS);

        // Remove from playlist button
        Button removeBtn = new Button();
        removeBtn.getStyleClass().add("song-star-btn");
        removeBtn.setGraphic(new FontIcon("fas-times"));
        int finalIndex = index;
        removeBtn.setOnAction(e -> {
            if (selectedPlaylist != null) {
                AsyncTask.run(
                    () -> { client.removeFromPlaylist(selectedPlaylist.id, finalIndex).join(); return null; },
                    v -> { onPlaylistSelected(selectedPlaylist); },
                    err -> System.err.println("Remove from playlist failed: " + err.getMessage())
                );
            }
        });

        Label duration = new Label(song.getFormattedDuration());
        duration.getStyleClass().add("song-duration-label");
        duration.setMinWidth(40);

        row.getChildren().addAll(idx, textBox, removeBtn, duration);

        row.setOnMouseClicked(e -> {
            if (e.getClickCount() >= 2 && client != null)
                PlayerService.getInstance().playAll(currentSongs, index, client);
        });

        // Highlight if playing
        PlayerService.getInstance().currentSongProperty().addListener((obs, old, cur) -> {
            boolean playing = cur != null && cur.id.equals(song.id);
            if (playing) { if (!row.getStyleClass().contains("playing")) row.getStyleClass().add("playing"); }
            else row.getStyleClass().remove("playing");
        });

        row.setOnContextMenuRequested(e -> {
            if (client != null) {
                org.example.util.ContextMenuHelper.createSongMenu(song, client)
                    .show(row, e.getScreenX(), e.getScreenY());
            }
        });

        return row;
    }
}
