package org.example.controller;

import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.ImageView;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.example.api.SubsonicClient;
import org.example.api.model.Album;
import org.example.util.AsyncTask;
import org.example.util.ImageCache;

import java.util.List;

/**
 * Displays the Home view with recently added albums and random songs.
 */
public class HomeController implements ClientAware {

    @FXML private VBox              loadingPane;
    @FXML private ScrollPane        scrollPane;
    @FXML private FlowPane          recentGrid;
    @FXML private FlowPane          randomGrid;

    private SubsonicClient client;

    @Override
    public void setClient(SubsonicClient client) {
        this.client = client;
        loadContent();
    }

    private void loadContent() {
        loadingPane.setVisible(true);
        scrollPane.setVisible(false);

        // Load recent albums and random albums in parallel
        AsyncTask.run(
            () -> client.getAlbumList("newest", 20, 0).join(),
            this::populateRecentGrid,
            err -> showError("Failed to load: " + err.getMessage())
        );

        AsyncTask.run(
            () -> client.getAlbumList("random", 20, 0).join(),
            this::populateRandomGrid,
            err -> System.err.println("Random albums failed: " + err.getMessage())
        );
    }

    private void populateRecentGrid(List<Album> albums) {
        recentGrid.getChildren().clear();
        for (Album album : albums) {
            recentGrid.getChildren().add(buildAlbumCard(album));
        }
        loadingPane.setVisible(false);
        scrollPane.setVisible(true);
    }

    private void populateRandomGrid(List<Album> albums) {
        randomGrid.getChildren().clear();
        for (Album album : albums) {
            randomGrid.getChildren().add(buildAlbumCard(album));
        }
    }

    private VBox buildAlbumCard(Album album) {
        VBox card = new VBox(10);
        card.getStyleClass().add("media-card");
        card.setPrefWidth(175);

        // Cover art
        ImageView cover = new ImageView();
        cover.setFitWidth(143);
        cover.setFitHeight(143);
        cover.setPreserveRatio(false);
        cover.getStyleClass().add("media-card-image");
        if (album.coverArt != null && client != null) {
            String url = client.coverArtUrl(album.coverArt, 300);
            cover.setImage(ImageCache.getInstance().get(url, 300));
        }

        // Title
        Label title = new Label(album.getDisplayName());
        title.getStyleClass().add("media-card-title");
        title.setWrapText(true);
        title.setMaxWidth(143);

        // Subtitle
        String sub = album.getDisplayArtist();
        if (album.year != null && album.year > 0) sub += " • " + album.year;
        Label subtitle = new Label(sub);
        subtitle.getStyleClass().add("media-card-subtitle");
        subtitle.setWrapText(true);
        subtitle.setMaxWidth(143);

        card.getChildren().addAll(cover, title, subtitle);

        // Click → play all songs in album
        card.setOnMouseClicked(e -> {
            if (client != null) {
                AsyncTask.run(
                    () -> client.getAlbumSongs(album.id).join(),
                    songs -> {
                        if (!songs.isEmpty())
                            org.example.player.PlayerService.getInstance().playAll(songs, 0, client);
                    },
                    err -> System.err.println("Could not load album: " + err.getMessage())
                );
            }
        });

        card.setOnContextMenuRequested(e -> {
            if (client != null) {
                org.example.util.ContextMenuHelper.createAlbumMenu(album, client)
                    .show(card, e.getScreenX(), e.getScreenY());
            }
        });

        return card;
    }

    private void showError(String msg) {
        loadingPane.setVisible(false);
        System.err.println("[HomeController] " + msg);
    }
}
