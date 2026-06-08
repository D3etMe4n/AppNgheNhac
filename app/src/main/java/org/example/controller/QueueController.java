package org.example.controller;

import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import org.example.api.SubsonicClient;
import org.example.api.model.Song;
import org.example.player.PlayerService;
import org.example.util.ImageCache;
import org.example.util.SessionManager;

import java.util.List;

/**
 * Displays the current play queue (now playing + next up).
 * Rebuilt whenever the queue changes.
 */
public class QueueController {

    @FXML private VBox nowPlayingContainer;
    @FXML private VBox queueListContainer;

    private SubsonicClient client;

    @FXML
    private void initialize() {
        client = SessionManager.getInstance().getClient();
        buildQueue();

        // Rebuild the queue view whenever queue or current song changes
        PlayerService player = PlayerService.getInstance();
        player.getQueue().addListener((javafx.collections.ListChangeListener<Song>) c -> buildQueue());
        player.currentSongProperty().addListener((obs, old, cur) -> buildQueue());
    }

    @FXML
    private void onClearQueue() {
        PlayerService.getInstance().clearQueue();
    }

    private void buildQueue() {
        PlayerService player = PlayerService.getInstance();
        List<Song> queue = player.getQueue();
        int currentIdx   = player.getQueueIndex();

        // ── Now Playing ──────────────────────────────────────────────────────
        nowPlayingContainer.getChildren().clear();
        if (currentIdx >= 0 && currentIdx < queue.size()) {
            nowPlayingContainer.getChildren().add(buildQueueRow(queue.get(currentIdx), true));
        }

        // ── Next Up ──────────────────────────────────────────────────────────
        queueListContainer.getChildren().clear();
        for (int i = currentIdx + 1; i < queue.size(); i++) {
            queueListContainer.getChildren().add(buildQueueRow(queue.get(i), false));
        }
    }

    private HBox buildQueueRow(Song song, boolean isCurrent) {
        HBox row = new HBox(10);
        row.getStyleClass().add("queue-item");
        if (isCurrent) row.getStyleClass().add("current");
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(6, 12, 6, 12));

        // Tiny cover art
        ImageView cover = new ImageView();
        cover.setFitWidth(36);
        cover.setFitHeight(36);
        cover.setPreserveRatio(false);
        if (song.coverArt != null && client != null) {
            cover.setImage(ImageCache.getInstance().get(client.coverArtUrl(song.coverArt, 48), 48));
        }

        VBox textBox = new VBox(2);
        Label title  = new Label(song.getDisplayTitle());
        title.getStyleClass().add("queue-item-title");
        title.setMaxWidth(180);
        Label artist = new Label(song.getDisplayArtist());
        artist.getStyleClass().add("queue-item-artist");
        textBox.getChildren().addAll(title, artist);
        HBox.setHgrow(textBox, Priority.ALWAYS);

        Label dur = new Label(song.getFormattedDuration());
        dur.getStyleClass().add("song-duration-label");

        row.getChildren().addAll(cover, textBox, dur);

        // Click → play this song from queue
        if (!isCurrent) {
            row.setOnMouseClicked(e -> {
                if (e.getClickCount() >= 2 && client != null) {
                    List<Song> queue = PlayerService.getInstance().getQueue();
                    int idx = queue.indexOf(song);
                    if (idx >= 0) PlayerService.getInstance().playAll(queue, idx, client);
                }
            });
        }

        row.setOnContextMenuRequested(e -> {
            if (client != null) {
                org.example.util.ContextMenuHelper.createSongMenu(song, client)
                    .show(row, e.getScreenX(), e.getScreenY());
            }
        });

        return row;
    }
}
