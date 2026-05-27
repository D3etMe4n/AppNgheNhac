package org.example.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import org.kordamp.ikonli.javafx.FontIcon;
import org.example.api.SubsonicClient;
import org.example.api.model.Song;
import org.example.player.PlayMode;
import org.example.player.PlayerService;
import org.example.util.AsyncTask;
import org.example.util.SessionManager;

/**
 * Controller for the bottom playback control bar.
 *
 * <p>Binds directly to {@link PlayerService} observable properties:
 * <ul>
 *   <li>Seek slider ↔ {@code seekProgressProperty}</li>
 *   <li>Volume slider ↔ {@code volumeProperty}</li>
 *   <li>Time labels ↔ {@code currentTimeLabelProperty} / {@code totalTimeLabelProperty}</li>
 *   <li>Play/Pause icon ↔ {@code playerStatusProperty}</li>
 *   <li>Song info / cover art ↔ {@code currentSongProperty}</li>
 *   <li>Star icon ↔ {@code currentSongStarredProperty}</li>
 * </ul>
 * </p>
 */
public class ControlBarController {

    @FXML private ImageView coverArtView;
    @FXML private Label     songTitleLabel;
    @FXML private Label     artistLabel;
    @FXML private Button    starButton;
    @FXML private FontIcon  starIcon;

    @FXML private Button    shuffleButton;
    @FXML private Button    prevButton;
    @FXML private Button    playPauseButton;
    @FXML private FontIcon  playPauseIcon;
    @FXML private Button    nextButton;
    @FXML private Button    repeatButton;
    @FXML private FontIcon  repeatIcon;

    @FXML private Slider    seekSlider;
    @FXML private Label     currentTimeLabel;
    @FXML private Label     totalTimeLabel;

    @FXML private FontIcon  volumeIcon;
    @FXML private Button    muteButton;
    @FXML private Slider    volumeSlider;
    @FXML private ComboBox<String> speedCombo;
    @FXML private Button    queueButton;

    private final PlayerService player = PlayerService.getInstance();
    private boolean updatingSeekFromCode = false; // guard against seek ↔ slider feedback loop
    private double  savedVolumeBeforeMute = 0.8;

    /**
     * Called by {@link MainController#initialize()} (not by FXML loader directly,
     * since this controller is an fx:include sub-controller).
     */
    public void initialize() {
        setupSpeedCombo();
        bindPlayerProperties();
        setupSeekSlider();
        setupVolumeSlider();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Binding — connect UI controls to PlayerService properties
    // ─────────────────────────────────────────────────────────────────────────

    private void bindPlayerProperties() {
        // ── Current song ────────────────────────────────────────────────────
        player.currentSongProperty().addListener((obs, oldSong, song) -> {
            if (song == null) {
                songTitleLabel.setText("");
                artistLabel.setText("");
                coverArtView.setImage(null);
            } else {
                songTitleLabel.setText(song.getDisplayTitle());
                artistLabel.setText(song.getDisplayArtist());
                loadCoverArt(song);
            }
        });

        // ── Player status → play/pause icon ─────────────────────────────────
        player.playerStatusProperty().addListener((obs, oldStatus, status) -> {
            if (status == null) return;
            boolean playing = status == javafx.scene.media.MediaPlayer.Status.PLAYING;
            playPauseIcon.setIconLiteral(playing ? "fas-pause" : "fas-play");
        });

        // ── Time labels ──────────────────────────────────────────────────────
        currentTimeLabel.textProperty().bind(player.currentTimeLabelProperty());
        totalTimeLabel.textProperty().bind(player.totalTimeLabelProperty());

        // ── Seek progress → slider (don't update if user is dragging) ────────
        player.seekProgressProperty().addListener((obs, oldVal, newVal) -> {
            if (!seekSlider.isValueChanging()) {
                updatingSeekFromCode = true;
                seekSlider.setValue(newVal.doubleValue());
                updatingSeekFromCode = false;
            }
        });

        // ── Star status ──────────────────────────────────────────────────────
        player.currentSongStarredProperty().addListener((obs, oldVal, starred) -> {
            if (starred) {
                starIcon.setIconLiteral("fas-heart");
                if (!starButton.getStyleClass().contains("starred"))
                    starButton.getStyleClass().add("starred");
            } else {
                starIcon.setIconLiteral("far-heart");
                starButton.getStyleClass().remove("starred");
            }
        });
    }

    private void setupSeekSlider() {
        // User starts dragging
        seekSlider.valueChangingProperty().addListener((obs, wasChanging, isChanging) -> {
            if (isChanging) {
                player.beginSeek();
            } else {
                // Released — seek to position
                player.endSeek(seekSlider.getValue());
            }
        });

        // Also handle click-to-seek (value changes without valueChanging toggling)
        seekSlider.valueProperty().addListener((obs, oldVal, newVal) -> {
            if (!updatingSeekFromCode && !seekSlider.isValueChanging()) {
                player.seek(newVal.doubleValue());
            }
        });
    }

    private void setupVolumeSlider() {
        // Initial value
        volumeSlider.setValue(player.volumeProperty().get());

        // Slider → player
        volumeSlider.valueProperty().addListener((obs, oldVal, newVal) -> {
            player.setVolume(newVal.doubleValue());
            updateVolumeIcon(newVal.doubleValue());
        });

        // Player → slider (bidirectional)
        player.volumeProperty().addListener((obs, oldVal, newVal) -> {
            if (Math.abs(volumeSlider.getValue() - newVal.doubleValue()) > 0.001) {
                volumeSlider.setValue(newVal.doubleValue());
            }
        });
    }

    private void setupSpeedCombo() {
        speedCombo.getItems().addAll("0.5×", "0.75×", "1.0×", "1.25×", "1.5×", "2.0×");
        speedCombo.getSelectionModel().select("1.0×");
    }

    // ─────────────────────────────────────────────────────────────────────────
    // FXML Action Handlers
    // ─────────────────────────────────────────────────────────────────────────

    @FXML private void onPlayPause() { player.togglePlayPause(); }
    @FXML private void onPrevious()  { player.playPrevious(); }
    @FXML private void onNext()      { player.playNext(); }

    @FXML
    private void onShuffle() {
        PlayMode current = player.playModeProperty().get();
        if (current == PlayMode.SHUFFLE) {
            player.setPlayMode(PlayMode.NORMAL);
            shuffleButton.getStyleClass().remove("active");
        } else {
            player.setPlayMode(PlayMode.SHUFFLE);
            if (!shuffleButton.getStyleClass().contains("active"))
                shuffleButton.getStyleClass().add("active");
            // Remove repeat active if it was on
            repeatButton.getStyleClass().remove("active");
        }
    }

    @FXML
    private void onRepeat() {
        PlayMode current = player.playModeProperty().get();
        switch (current) {
            case NORMAL -> {
                player.setPlayMode(PlayMode.REPEAT_ALL);
                repeatIcon.setIconLiteral("fas-redo-alt");
                if (!repeatButton.getStyleClass().contains("active"))
                    repeatButton.getStyleClass().add("active");
            }
            case REPEAT_ALL -> {
                player.setPlayMode(PlayMode.REPEAT_ONE);
                repeatIcon.setIconLiteral("fas-redo");  // circle (repeat one)
            }
            default -> {
                player.setPlayMode(PlayMode.NORMAL);
                repeatButton.getStyleClass().remove("active");
                shuffleButton.getStyleClass().remove("active");
            }
        }
    }

    @FXML
    private void onToggleMute() {
        double current = player.volumeProperty().get();
        if (current > 0) {
            savedVolumeBeforeMute = current;
            player.setVolume(0);
            volumeSlider.setValue(0);
        } else {
            player.setVolume(savedVolumeBeforeMute);
            volumeSlider.setValue(savedVolumeBeforeMute);
        }
    }

    @FXML
    private void onSpeedChange() {
        String selected = speedCombo.getValue();
        if (selected == null) return;
        double rate = switch (selected) {
            case "0.5×"  -> 0.5;
            case "0.75×" -> 0.75;
            case "1.25×" -> 1.25;
            case "1.5×"  -> 1.5;
            case "2.0×"  -> 2.0;
            default      -> 1.0;
        };
        player.setPlaybackRate(rate);
    }

    @FXML
    private void onToggleQueue() {
        // Delegate to MainController
        // We walk up the scene graph to find MainController
        try {
            // The ControlBarView is included in MainView — its parent's controller is MainController
            Object controller = queueButton.getScene().lookup("#mainRoot") != null
                    ? null : null; // placeholder; see note below
            // Simpler approach: fire an event or use a callback
            // For now use a direct reference via SessionManager/singleton pattern
            // MainController is not a singleton, so we use a workaround:
            if (mainControllerRef != null) mainControllerRef.toggleQueuePanel();
        } catch (Exception e) {
            System.err.println("Could not toggle queue: " + e.getMessage());
        }
    }

    @FXML
    private void onToggleStar() {
        Song song = player.currentSongProperty().get();
        if (song == null) return;
        SubsonicClient client = SessionManager.getInstance().getClient();
        if (client == null) return;

        boolean starred = player.currentSongStarredProperty().get();
        AsyncTask.run(
            () -> {
                if (starred) client.unstar(song.id).join();
                else         client.star(song.id).join();
                return !starred;
            },
            newStarred -> {
                song.starred = newStarred ? "starred" : null;
                player.currentSongStarredProperty().set(newStarred);
            },
            err -> System.err.println("Star toggle failed: " + err.getMessage())
        );
    }

    // ─────────────────────────────────────────────────────────────────────────
    // MainController reference (set externally)
    // ─────────────────────────────────────────────────────────────────────────

    private MainController mainControllerRef;
    public void setMainController(MainController mc) { this.mainControllerRef = mc; }

    // ─────────────────────────────────────────────────────────────────────────
    // Helpers
    // ─────────────────────────────────────────────────────────────────────────

    private void loadCoverArt(Song song) {
        SubsonicClient client = SessionManager.getInstance().getClient();
        if (client == null || song.coverArt == null) {
            coverArtView.setImage(null);
            return;
        }
        String url = client.coverArtUrl(song.coverArt, 56);
        // Load asynchronously — JavaFX Image supports background loading
        Image img = new Image(url, 56, 56, true, true, true);
        coverArtView.setImage(img);
    }

    private void updateVolumeIcon(double volume) {
        String iconCode = volume == 0 ? "fas-volume-mute"
                : volume < 0.4 ? "fas-volume-down"
                : "fas-volume-up";
        volumeIcon.setIconLiteral(iconCode);
    }
}
