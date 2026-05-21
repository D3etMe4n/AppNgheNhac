package org.example;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.media.Media;
import javafx.scene.media.MediaPlayer;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainApp extends Application {
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();
    private final ObjectMapper mapper = new ObjectMapper();

    private final ObservableList<Song> songs = FXCollections.observableArrayList();
    private SubsonicClient subsonicClient;
    private MediaPlayer mediaPlayer;

    @Override
    public void start(Stage stage) {
        TextField baseUrlField = new TextField("http://localhost:4533");
        TextField userField = new TextField("admin");
        PasswordField passField = new PasswordField();
        passField.setPromptText("Password");

        Button connectButton = new Button("Connect");
        Button randomButton = new Button("Random Songs");
        randomButton.setDisable(true);

        TextField searchField = new TextField();
        searchField.setPromptText("Search songs...");
        Button searchButton = new Button("Search");
        searchButton.setDisable(true);

        ListView<Song> listView = new ListView<>(songs);
        listView.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(Song item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                } else {
                    setText(item.displayName());
                }
            }
        });

        ImageView coverView = new ImageView();
        coverView.setFitWidth(220);
        coverView.setFitHeight(220);
        coverView.setPreserveRatio(true);

        Label nowPlaying = new Label("Not playing");
        Label status = new Label("Ready");

        Button playPauseButton = new Button("Play");
        Button stopButton = new Button("Stop");
        Button nextButton = new Button("Next");
        playPauseButton.setDisable(true);
        stopButton.setDisable(true);
        nextButton.setDisable(true);

        HBox topRow = new HBox(8,
                new Label("Base URL:"), baseUrlField,
                new Label("User:"), userField,
                new Label("Password:"), passField,
                connectButton,
                randomButton
        );
        topRow.setAlignment(Pos.CENTER_LEFT);
        topRow.setPadding(new Insets(10));
        HBox.setHgrow(baseUrlField, Priority.ALWAYS);

        HBox searchRow = new HBox(8, searchField, searchButton);
        searchRow.setAlignment(Pos.CENTER_LEFT);
        searchRow.setPadding(new Insets(0, 10, 10, 10));
        HBox.setHgrow(searchField, Priority.ALWAYS);

        VBox leftPane = new VBox(8, topRow, searchRow, listView);
        VBox.setVgrow(listView, Priority.ALWAYS);

        VBox rightPane = new VBox(10, coverView, nowPlaying);
        rightPane.setAlignment(Pos.TOP_CENTER);
        rightPane.setPadding(new Insets(10));

        HBox controls = new HBox(10, playPauseButton, stopButton, nextButton, status);
        controls.setAlignment(Pos.CENTER_LEFT);
        controls.setPadding(new Insets(10));

        BorderPane root = new BorderPane();
        root.setCenter(leftPane);
        root.setRight(rightPane);
        root.setBottom(controls);

        connectButton.setOnAction(evt -> {
            String baseUrl = baseUrlField.getText().trim();
            String user = userField.getText().trim();
            String password = passField.getText();
            if (baseUrl.isEmpty() || user.isEmpty() || password.isEmpty()) {
                status.setText("Missing base URL/user/password");
                return;
            }
            subsonicClient = new SubsonicClient(httpClient, mapper, baseUrl, user, password);
            randomButton.setDisable(false);
            searchButton.setDisable(false);
            status.setText("Connected. Ready to load songs.");
        });

        randomButton.setOnAction(evt -> fetchRandomSongs(status));
        searchButton.setOnAction(evt -> fetchSearchSongs(searchField.getText().trim(), status));

        searchField.setOnKeyPressed(evt -> {
            if (evt.getCode() == KeyCode.ENTER) {
                fetchSearchSongs(searchField.getText().trim(), status);
            }
        });

        listView.setOnMouseClicked(evt -> {
            if (evt.getClickCount() == 2) {
                Song song = listView.getSelectionModel().getSelectedItem();
                if (song != null) {
                    playSong(song, coverView, nowPlaying, status, playPauseButton, stopButton, nextButton, listView);
                }
            }
        });

        listView.setOnKeyPressed(evt -> {
            if (evt.getCode() == KeyCode.ENTER) {
                Song song = listView.getSelectionModel().getSelectedItem();
                if (song != null) {
                    playSong(song, coverView, nowPlaying, status, playPauseButton, stopButton, nextButton, listView);
                }
            }
        });

        playPauseButton.setOnAction(evt -> togglePlayPause(playPauseButton, status));
        stopButton.setOnAction(evt -> stopPlayback(playPauseButton, stopButton, nextButton, nowPlaying));
        nextButton.setOnAction(evt -> playNext(listView, coverView, nowPlaying, status, playPauseButton, stopButton, nextButton));

        Scene scene = new Scene(root, 1100, 700);
        stage.setTitle("Navidrome JavaFX Player");
        stage.setScene(scene);
        stage.show();

        stage.setOnCloseRequest(evt -> {
            if (mediaPlayer != null) {
                mediaPlayer.dispose();
            }
            executor.shutdownNow();
        });
    }

    private void fetchRandomSongs(Label status) {
        if (subsonicClient == null) {
            status.setText("Connect first");
            return;
        }
        status.setText("Loading random songs...");
        executor.submit(() -> {
            try {
                List<Song> result = subsonicClient.getRandomSongs(50);
                Platform.runLater(() -> {
                    songs.setAll(result);
                    status.setText("Loaded " + result.size() + " songs");
                });
            } catch (Exception ex) {
                Platform.runLater(() -> status.setText("Error: " + ex.getMessage()));
            }
        });
    }

    private void fetchSearchSongs(String query, Label status) {
        if (subsonicClient == null) {
            status.setText("Connect first");
            return;
        }
        if (query.isEmpty()) {
            fetchRandomSongs(status);
            return;
        }
        status.setText("Searching...");
        executor.submit(() -> {
            try {
                List<Song> result = subsonicClient.searchSongs(query, 50);
                Platform.runLater(() -> {
                    songs.setAll(result);
                    status.setText("Found " + result.size() + " songs");
                });
            } catch (Exception ex) {
                Platform.runLater(() -> status.setText("Error: " + ex.getMessage()));
            }
        });
    }

    private void playSong(
            Song song,
            ImageView coverView,
            Label nowPlaying,
            Label status,
            Button playPauseButton,
            Button stopButton,
            Button nextButton,
            ListView<Song> listView
    ) {
        if (subsonicClient == null) {
            status.setText("Connect first");
            return;
        }
        String streamUrl = subsonicClient.streamUrl(song.id);
        try {
            if (mediaPlayer != null) {
                mediaPlayer.stop();
                mediaPlayer.dispose();
            }
            Media media = new Media(streamUrl);
            mediaPlayer = new MediaPlayer(media);
            mediaPlayer.setOnReady(() -> {
                nowPlaying.setText("Playing: " + song.displayName());
                status.setText("Playing");
            });
            mediaPlayer.setOnEndOfMedia(() -> playNext(listView, coverView, nowPlaying, status, playPauseButton, stopButton, nextButton));
            mediaPlayer.setOnError(() -> status.setText("Playback error: " + mediaPlayer.getError()));
            mediaPlayer.play();

            playPauseButton.setDisable(false);
            stopButton.setDisable(false);
            nextButton.setDisable(false);
            playPauseButton.setText("Pause");

            if (song.coverArt != null && !song.coverArt.isBlank()) {
                String coverUrl = subsonicClient.coverArtUrl(song.coverArt, 300);
                coverView.setImage(new Image(coverUrl, true));
            } else {
                coverView.setImage(null);
            }
        } catch (Exception ex) {
            status.setText("Playback error: " + ex.getMessage());
        }
    }

    private void togglePlayPause(Button playPauseButton, Label status) {
        if (mediaPlayer == null) {
            status.setText("No song loaded");
            return;
        }
        switch (mediaPlayer.getStatus()) {
            case PLAYING -> {
                mediaPlayer.pause();
                playPauseButton.setText("Play");
                status.setText("Paused");
            }
            case PAUSED, STOPPED, READY -> {
                mediaPlayer.play();
                playPauseButton.setText("Pause");
                status.setText("Playing");
            }
            default -> status.setText("Player state: " + mediaPlayer.getStatus());
        }
    }

    private void stopPlayback(Button playPauseButton, Button stopButton, Button nextButton, Label nowPlaying) {
        if (mediaPlayer != null) {
            mediaPlayer.stop();
        }
        playPauseButton.setText("Play");
        stopButton.setDisable(true);
        nextButton.setDisable(true);
        nowPlaying.setText("Not playing");
    }

    private void playNext(
            ListView<Song> listView,
            ImageView coverView,
            Label nowPlaying,
            Label status,
            Button playPauseButton,
            Button stopButton,
            Button nextButton
    ) {
        int index = listView.getSelectionModel().getSelectedIndex();
        if (index < 0 || index + 1 >= songs.size()) {
            status.setText("End of list");
            return;
        }
        listView.getSelectionModel().select(index + 1);
        Song next = listView.getSelectionModel().getSelectedItem();
        if (next != null) {
            playSong(next, coverView, nowPlaying, status, playPauseButton, stopButton, nextButton, listView);
        }
    }

    public static void main(String[] args) {
        launch();
    }

    static class SubsonicClient {
        private final HttpClient httpClient;
        private final ObjectMapper mapper;
        private final String baseRestUrl;
        private final String user;
        private final String password;
        private final SecureRandom random = new SecureRandom();

        SubsonicClient(HttpClient httpClient, ObjectMapper mapper, String baseUrl, String user, String password) {
            this.httpClient = httpClient;
            this.mapper = mapper;
            this.user = user;
            this.password = password;
            this.baseRestUrl = normalizeBaseUrl(baseUrl);
        }

        List<Song> getRandomSongs(int size) throws IOException, InterruptedException {
            Map<String, String> params = new LinkedHashMap<>();
            params.put("size", String.valueOf(size));
            SubsonicResponse response = get("getRandomSongs.view", params);
            ensureOk(response);
            SongList list = response.response.randomSongs;
            return list == null || list.song == null ? List.of() : list.song;
        }

        List<Song> searchSongs(String query, int count) throws IOException, InterruptedException {
            Map<String, String> params = new LinkedHashMap<>();
            params.put("query", query);
            params.put("songCount", String.valueOf(count));
            params.put("albumCount", "0");
            params.put("artistCount", "0");
            SubsonicResponse response = get("search3.view", params);
            ensureOk(response);
            SearchResult3 result = response.response.searchResult3;
            return result == null || result.song == null ? List.of() : result.song;
        }

        String streamUrl(String id) {
            Map<String, String> params = new LinkedHashMap<>();
            params.put("id", id);
            return buildUrl("stream.view", params);
        }

        String coverArtUrl(String id, int size) {
            Map<String, String> params = new LinkedHashMap<>();
            params.put("id", id);
            params.put("size", String.valueOf(size));
            return buildUrl("getCoverArt.view", params);
        }

        private SubsonicResponse get(String endpoint, Map<String, String> params) throws IOException, InterruptedException {
            URI uri = URI.create(buildUrl(endpoint, params));
            HttpRequest request = HttpRequest.newBuilder(uri).GET().build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            return mapper.readValue(response.body(), SubsonicResponse.class);
        }

        private String buildUrl(String endpoint, Map<String, String> params) {
            Map<String, String> query = new LinkedHashMap<>();
            query.put("u", user);
            String salt = randomSalt();
            query.put("s", salt);
            query.put("t", md5(password + salt));
            query.put("v", "1.16.1");
            query.put("c", "javafx-test");
            query.put("f", "json");
            query.putAll(params);

            StringBuilder sb = new StringBuilder();
            sb.append(baseRestUrl).append("/").append(endpoint).append("?");
            boolean first = true;
            for (Map.Entry<String, String> entry : query.entrySet()) {
                if (!first) {
                    sb.append("&");
                }
                first = false;
                sb.append(encode(entry.getKey())).append("=").append(encode(entry.getValue()));
            }
            return sb.toString();
        }

        private String randomSalt() {
            byte[] bytes = new byte[6];
            random.nextBytes(bytes);
            StringBuilder sb = new StringBuilder();
            for (byte b : bytes) {
                sb.append(Integer.toHexString((b & 0xFF) | 0x100), 1, 3);
            }
            return sb.toString();
        }

        private String md5(String input) {
            try {
                MessageDigest md = MessageDigest.getInstance("MD5");
                byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
                StringBuilder sb = new StringBuilder();
                for (byte b : digest) {
                    sb.append(String.format("%02x", b));
                }
                return sb.toString();
            } catch (Exception ex) {
                throw new IllegalStateException("MD5 unavailable", ex);
            }
        }

        private String encode(String value) {
            return URLEncoder.encode(value, StandardCharsets.UTF_8);
        }

        private void ensureOk(SubsonicResponse response) {
            if (response == null || response.response == null) {
                throw new IllegalStateException("Empty response");
            }
            if (!Objects.equals(response.response.status, "ok")) {
                String message = response.response.error == null ? "Unknown error" : response.response.error.message;
                throw new IllegalStateException(message);
            }
        }

        private String normalizeBaseUrl(String baseUrl) {
            String trimmed = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
            if (trimmed.endsWith("/rest")) {
                return trimmed;
            }
            return trimmed + "/rest";
        }
    }

    static class SubsonicResponse {
        @JsonProperty("subsonic-response")
        public SubsonicBody response;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    static class SubsonicBody {
        public String status;
        public SubsonicError error;
        public SongList randomSongs;
        public SearchResult3 searchResult3;
    }

    static class SubsonicError {
        public int code;
        public String message;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    static class SongList {
        public List<Song> song;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    static class SearchResult3 {
        public List<Song> song;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    static class Song {
        public String id;
        public String title;
        public String artist;
        public String album;
        public String coverArt;
        public Integer duration;

        public String displayName() {
            StringBuilder sb = new StringBuilder();
            sb.append(title == null ? "Unknown" : title);
            if (artist != null && !artist.isBlank()) {
                sb.append(" - ").append(artist);
            }
            if (album != null && !album.isBlank()) {
                sb.append(" (").append(album).append(")");
            }
            if (duration != null && duration > 0) {
                sb.append(" [").append(formatDuration(duration)).append("]");
            }
            return sb.toString();
        }

        private String formatDuration(int seconds) {
            int mins = seconds / 60;
            int secs = seconds % 60;
            return String.format("%d:%02d", mins, secs);
        }
    }
}