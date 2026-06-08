package org.example.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.image.ImageView;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;
import org.example.api.SubsonicClient;
import org.example.api.model.Album;
import org.example.player.PlayerService;
import org.example.util.AsyncTask;
import org.example.util.ImageCache;

import java.util.ArrayList;
import java.util.List;

/**
 * Displays a searchable grid of albums fetched from the Subsonic API.
 */
public class AlbumController implements ClientAware {

    @FXML private VBox       loadingPane;
    @FXML private VBox       emptyPane;
    @FXML private ScrollPane scrollPane;
    @FXML private FlowPane   albumGrid;
    @FXML private TextField  searchField;

    private SubsonicClient client;
    private List<Album> allAlbums = new ArrayList<>();

    @Override
    public void setClient(SubsonicClient client) {
        this.client = client;
        loadAlbums();
    }

    private void loadAlbums() {
        showLoading(true);
        AsyncTask.run(
            () -> client.getAlbumList("alphabeticalByName", 500, 0).join(),
            albums -> {
                allAlbums = albums;
                filterAndDisplay(searchField.getText());
                showLoading(false);
            },
            err -> {
                showLoading(false);
                showEmpty(true);
                System.err.println("[AlbumController] " + err.getMessage());
            }
        );
    }

    @FXML
    private void onSearch() {
        filterAndDisplay(searchField.getText());
    }

    private void filterAndDisplay(String query) {
        List<Album> filtered = allAlbums;
        if (query != null && !query.isBlank()) {
            String q = query.toLowerCase();
            filtered = allAlbums.stream()
                    .filter(a -> a.getDisplayName().toLowerCase().contains(q)
                              || a.getDisplayArtist().toLowerCase().contains(q))
                    .toList();
        }

        albumGrid.getChildren().clear();
        if (filtered.isEmpty()) {
            showEmpty(true);
        } else {
            showEmpty(false);
            for (Album album : filtered) {
                albumGrid.getChildren().add(buildAlbumCard(album));
            }
        }
        scrollPane.setVisible(!filtered.isEmpty());
    }

    private VBox buildAlbumCard(Album album) {
        VBox card = new VBox(10);
        card.getStyleClass().add("media-card");
        card.setPrefWidth(175);

        ImageView cover = new ImageView();
        cover.setFitWidth(143);
        cover.setFitHeight(143);
        cover.setPreserveRatio(false);
        cover.getStyleClass().add("media-card-image");
        if (album.coverArt != null && client != null) {
            cover.setImage(ImageCache.getInstance().get(client.coverArtUrl(album.coverArt, 300), 300));
        }

        Label title    = new Label(album.getDisplayName());
        title.getStyleClass().add("media-card-title");
        title.setWrapText(true);
        title.setMaxWidth(143);

        String subText = album.getDisplayArtist();
        if (album.year != null && album.year > 0) subText += " • " + album.year;
        Label subtitle = new Label(subText);
        subtitle.getStyleClass().add("media-card-subtitle");
        subtitle.setWrapText(true);
        subtitle.setMaxWidth(143);

        card.getChildren().addAll(cover, title, subtitle);

        card.setOnMouseClicked(e -> {
            if (client == null) return;
            AsyncTask.run(
                () -> client.getAlbumSongs(album.id).join(),
                songs -> { if (!songs.isEmpty()) PlayerService.getInstance().playAll(songs, 0, client); },
                err -> System.err.println("Load album songs failed: " + err.getMessage())
            );
        });

        card.setOnContextMenuRequested(e -> {
            if (client != null) {
                org.example.util.ContextMenuHelper.createAlbumMenu(album, client)
                    .show(card, e.getScreenX(), e.getScreenY());
            }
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
