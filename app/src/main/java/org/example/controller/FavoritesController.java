package org.example.controller;

import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.javafx.FontIcon;
import org.example.api.SubsonicClient;
import org.example.api.model.Song;
import org.example.player.PlayerService;
import org.example.util.AsyncTask;
import org.example.util.ImageCache;
import org.example.util.SessionManager;

import java.util.ArrayList;
import java.util.List;

/**
 * Displays the user's liked/starred songs.
 */
public class FavoritesController implements ClientAware {

    @FXML private VBox       loadingPane;
    @FXML private VBox       emptyPane;
    @FXML private ScrollPane scrollPane;
    @FXML private VBox       songListContainer;
    @FXML private Label      countLabel;

    private SubsonicClient client;
    private List<Song> songs = new ArrayList<>();

    @Override
    public void setClient(SubsonicClient client) {
        this.client = client;
        loadFavorites();
    }

    private void loadFavorites() {
        showLoading(true);
        AsyncTask.run(
            () -> client.getStarred().join(),
            result -> {
                songs = result;
                buildSongList();
                countLabel.setText(result.size() + " songs");
                showLoading(false);
                if (result.isEmpty()) {
                    showEmpty(true);
                } else {
                    scrollPane.setVisible(true);
                }
            },
            err -> {
                showLoading(false);
                showEmpty(true);
                System.err.println("[FavoritesController] " + err.getMessage());
            }
        );
    }

    @FXML private void onRefresh() { loadFavorites(); }

    @FXML
    private void onPlayAll() {
        if (!songs.isEmpty() && client != null)
            PlayerService.getInstance().playAll(songs, 0, client);
    }

    private void buildSongList() {
        songListContainer.getChildren().clear();
        for (int i = 0; i < songs.size(); i++) {
            songListContainer.getChildren().add(buildSongRow(songs.get(i), i));
        }
    }

    private HBox buildSongRow(Song song, int index) {
        HBox row = new HBox(12);
        row.getStyleClass().add("song-row");
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(4, 16, 4, 16));

        // Index number
        Label idx = new Label(String.valueOf(index + 1));
        idx.getStyleClass().add("song-index-label");
        idx.setMinWidth(24);

        // Cover art
        ImageView cover = new ImageView();
        cover.setFitWidth(40);
        cover.setFitHeight(40);
        cover.setPreserveRatio(false);
        cover.getStyleClass().add("song-cover-small");
        if (song.coverArt != null && client != null) {
            cover.setImage(ImageCache.getInstance().get(client.coverArtUrl(song.coverArt, 80), 80));
        }

        // Title + artist stacked
        VBox textBox = new VBox(2);
        Label title  = new Label(song.getDisplayTitle());
        title.getStyleClass().add("song-title-label");
        Label artist = new Label(song.getDisplayArtist());
        artist.getStyleClass().add("song-artist-label");
        textBox.getChildren().addAll(title, artist);
        HBox.setHgrow(textBox, Priority.ALWAYS);

        // Star (unstar) button
        Button starBtn = new Button();
        starBtn.getStyleClass().addAll("song-star-btn", "starred");
        FontIcon starIcon = new FontIcon("fas-heart");
        starBtn.setGraphic(starIcon);
        starBtn.setOnAction(e -> toggleStar(song, starBtn, starIcon));

        // Duration
        Label duration = new Label(song.getFormattedDuration());
        duration.getStyleClass().add("song-duration-label");
        duration.setMinWidth(40);

        row.getChildren().addAll(idx, cover, textBox, starBtn, duration);

        // Double-click → play
        row.setOnMouseClicked(e -> {
            if (e.getClickCount() >= 2 && client != null) {
                PlayerService.getInstance().playAll(songs, index, client);
            }
        });

        row.setOnContextMenuRequested(e -> {
            if (client != null) {
                org.example.util.ContextMenuHelper.createSongMenu(song, client, () -> {
                    // Update UI since it was favorited/unfavorited
                    boolean currentlyStarred = song.isStarred();
                    starIcon.setIconLiteral(currentlyStarred ? "fas-heart" : "far-heart");
                    if (!currentlyStarred) {
                        starBtn.getStyleClass().remove("starred");
                        songs.remove(song);
                        buildSongList();
                        countLabel.setText(songs.size() + " songs");
                        if (songs.isEmpty()) { scrollPane.setVisible(false); showEmpty(true); }
                    } else {
                        if (!starBtn.getStyleClass().contains("starred")) starBtn.getStyleClass().add("starred");
                    }
                }).show(row, e.getScreenX(), e.getScreenY());
            }
        });

        // Highlight currently playing song
        PlayerService.getInstance().currentSongProperty().addListener((obs, old, current) -> {
            if (current != null && current.id.equals(song.id)) {
                if (!row.getStyleClass().contains("playing")) row.getStyleClass().add("playing");
            } else {
                row.getStyleClass().remove("playing");
            }
        });

        return row;
    }

    private void toggleStar(Song song, Button btn, FontIcon icon) {
        if (client == null) return;
        boolean currentlyStarred = song.isStarred();
        AsyncTask.run(
            () -> {
                if (currentlyStarred) client.unstar(song.id).join();
                else                   client.star(song.id).join();
                return !currentlyStarred;
            },
            newStarred -> {
                song.starred = newStarred ? "starred" : null;
                icon.setIconLiteral(newStarred ? "fas-heart" : "far-heart");
                if (!newStarred) {
                    btn.getStyleClass().remove("starred");
                    // Remove from list since it's now unstarred
                    songs.remove(song);
                    buildSongList();
                    countLabel.setText(songs.size() + " songs");
                    if (songs.isEmpty()) { scrollPane.setVisible(false); showEmpty(true); }
                }
            },
            err -> System.err.println("Star toggle failed: " + err.getMessage())
        );
    }

    private void showLoading(boolean v) { loadingPane.setVisible(v); }
    private void showEmpty(boolean v)   { emptyPane.setVisible(v); }
}
