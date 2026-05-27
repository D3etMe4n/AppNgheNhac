package org.example.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.image.ImageView;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;
import org.example.api.SubsonicClient;
import org.example.api.model.Artist;
import org.example.player.PlayerService;
import org.example.util.AsyncTask;
import org.example.util.ImageCache;

import java.util.ArrayList;
import java.util.List;

/**
 * Displays a searchable grid of artists using circular cover art cards.
 */
public class ArtistController implements ClientAware {

    @FXML private VBox       loadingPane;
    @FXML private VBox       emptyPane;
    @FXML private ScrollPane scrollPane;
    @FXML private FlowPane   artistGrid;
    @FXML private TextField  searchField;

    private SubsonicClient client;
    private List<Artist> allArtists = new ArrayList<>();

    @Override
    public void setClient(SubsonicClient client) {
        this.client = client;
        loadArtists();
    }

    private void loadArtists() {
        showLoading(true);
        AsyncTask.run(
            () -> client.getArtists().join(),
            artists -> {
                allArtists = artists;
                filterAndDisplay(searchField.getText());
                showLoading(false);
            },
            err -> {
                showLoading(false);
                showEmpty(true);
                System.err.println("[ArtistController] " + err.getMessage());
            }
        );
    }

    @FXML
    private void onSearch() {
        filterAndDisplay(searchField.getText());
    }

    private void filterAndDisplay(String query) {
        List<Artist> filtered = allArtists;
        if (query != null && !query.isBlank()) {
            String q = query.toLowerCase();
            filtered = allArtists.stream()
                    .filter(a -> a.getDisplayName().toLowerCase().contains(q))
                    .toList();
        }

        artistGrid.getChildren().clear();
        if (filtered.isEmpty()) {
            showEmpty(true);
        } else {
            showEmpty(false);
            for (Artist artist : filtered) {
                artistGrid.getChildren().add(buildArtistCard(artist));
            }
        }
        scrollPane.setVisible(!filtered.isEmpty());
    }

    private VBox buildArtistCard(Artist artist) {
        VBox card = new VBox(10);
        card.getStyleClass().addAll("media-card", "artist-card");
        card.setPrefWidth(175);
        card.setAlignment(javafx.geometry.Pos.CENTER);

        // Circular cover art
        ImageView cover = new ImageView();
        cover.setFitWidth(143);
        cover.setFitHeight(143);
        cover.setPreserveRatio(false);
        cover.getStyleClass().add("media-card-image");

        // Clip to circle
        javafx.scene.shape.Circle clip = new javafx.scene.shape.Circle(71.5, 71.5, 71.5);
        cover.setClip(clip);

        if (artist.coverArt != null && client != null) {
            cover.setImage(ImageCache.getInstance().get(client.coverArtUrl(artist.coverArt, 300), 300));
        }

        Label name = new Label(artist.getDisplayName());
        name.getStyleClass().add("media-card-title");
        name.setWrapText(true);
        name.setMaxWidth(143);
        name.setAlignment(javafx.geometry.Pos.CENTER);

        String sub = artist.albumCount != null ? artist.albumCount + " albums" : "Artist";
        Label subtitle = new Label(sub);
        subtitle.getStyleClass().add("media-card-subtitle");
        subtitle.setAlignment(javafx.geometry.Pos.CENTER);

        card.getChildren().addAll(cover, name, subtitle);

        // Click → load artist albums, play first
        card.setOnMouseClicked(e -> {
            if (client == null) return;
            AsyncTask.run(
                () -> client.getArtistAlbums(artist.id).join(),
                albums -> {
                    if (albums.isEmpty()) return;
                    // Play first album
                    AsyncTask.run(
                        () -> client.getAlbumSongs(albums.get(0).id).join(),
                        songs -> { if (!songs.isEmpty()) PlayerService.getInstance().playAll(songs, 0, client); },
                        err -> System.err.println("Load album songs failed: " + err.getMessage())
                    );
                },
                err -> System.err.println("Load artist albums failed: " + err.getMessage())
            );
        });

        return card;
    }

    private void showLoading(boolean v) {
        loadingPane.setVisible(v);
        scrollPane.setVisible(!v);
    }

    private void showEmpty(boolean v) {
        emptyPane.setVisible(v);
        scrollPane.setVisible(!v);
    }
}
