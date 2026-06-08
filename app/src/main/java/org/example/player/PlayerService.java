package org.example.player;

import javafx.application.Platform;
import javafx.beans.property.*;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.scene.media.Media;
import javafx.scene.media.MediaPlayer;
import javafx.util.Duration;
import org.example.api.SubsonicClient;
import org.example.api.model.Song;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Singleton service managing the audio {@link MediaPlayer}, play queue,
 * and all playback state observable properties.
 *
 * <h3>Thread Safety</h3>
 * <ul>
 *   <li>All MediaPlayer operations run on the JavaFX Application Thread.</li>
 *   <li>UI-bound property updates ({@code currentTime}, {@code seekProgress})
 *       are wrapped in {@code Platform.runLater()} where needed.</li>
 *   <li>Network calls (fetching stream URLs) do NOT run on the FX thread.</li>
 * </ul>
 *
 * <h3>Queue vs. Play</h3>
 * <ul>
 *   <li>{@link #playSong(Song, SubsonicClient)} — replaces queue with this
 *       single song and starts playback immediately.</li>
 *   <li>{@link #playAll(List, int, SubsonicClient)} — replaces queue with
 *       the list and starts at the given index.</li>
 *   <li>{@link #addToQueue(Song)} — appends to the existing queue.</li>
 * </ul>
 */
public class PlayerService {

    private static PlayerService instance;

    // ─────────────────────────────────────────────────────────────────────────
    // Observable Properties (bind these in controllers / FXML)
    // ─────────────────────────────────────────────────────────────────────────

    /** Currently loaded/playing song. Null when idle. */
    private final ObjectProperty<Song> currentSong =
            new SimpleObjectProperty<>(this, "currentSong");

    /** MediaPlayer status (PLAYING, PAUSED, STOPPED, READY, …). */
    private final ObjectProperty<MediaPlayer.Status> playerStatus =
            new SimpleObjectProperty<>(this, "playerStatus", MediaPlayer.Status.UNKNOWN);

    /** Volume [0.0 – 1.0] — bind to volume MFXSlider. */
    private final DoubleProperty volume =
            new SimpleDoubleProperty(this, "volume", 0.8);

    /** Seek progress [0.0 – 1.0] — bind to seek slider. */
    private final DoubleProperty seekProgress =
            new SimpleDoubleProperty(this, "seekProgress", 0.0);

    /** Current playback time formatted as "M:SS". */
    private final StringProperty currentTimeLabel =
            new SimpleStringProperty(this, "currentTimeLabel", "0:00");

    /** Total duration formatted as "M:SS". */
    private final StringProperty totalTimeLabel =
            new SimpleStringProperty(this, "totalTimeLabel", "0:00");

    /** Playback rate — 0.5×, 1.0×, 1.5×, 2.0×. */
    private final DoubleProperty playbackRate =
            new SimpleDoubleProperty(this, "playbackRate", 1.0);

    /** Current play mode (NORMAL / SHUFFLE / REPEAT_ONE / REPEAT_ALL). */
    private final ObjectProperty<PlayMode> playMode =
            new SimpleObjectProperty<>(this, "playMode", PlayMode.NORMAL);

    /** Whether the current song is "starred" (liked). */
    private final BooleanProperty currentSongStarred =
            new SimpleBooleanProperty(this, "currentSongStarred", false);

    // ─────────────────────────────────────────────────────────────────────────
    // Queue State
    // ─────────────────────────────────────────────────────────────────────────

    /** The observable play queue. */
    private final ObservableList<Song> queue =
            FXCollections.observableArrayList();

    /** Index of the currently playing song within {@link #queue}. */
    private int queueIndex = -1;

    // ─────────────────────────────────────────────────────────────────────────
    // Internal State
    // ─────────────────────────────────────────────────────────────────────────

    private MediaPlayer   mediaPlayer;
    private SubsonicClient client;

    /**
     * Guard flag: true while the user is dragging the seek slider.
     * Prevents the time-listener from fighting the drag.
     */
    private volatile boolean userSeeking = false;

    // ─────────────────────────────────────────────────────────────────────────
    // Singleton
    // ─────────────────────────────────────────────────────────────────────────

    private PlayerService() {}

    public static PlayerService getInstance() {
        if (instance == null) instance = new PlayerService();
        return instance;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Playback Control — PUBLIC API
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Plays a single song immediately, replacing the current queue.
     */
    public void playSong(Song song, SubsonicClient client) {
        this.client = client;
        queue.setAll(Collections.singletonList(song));
        queueIndex = 0;
        loadAndPlay(song);
    }

    /**
     * Loads a list of songs into the queue and starts playing from {@code startIndex}.
     */
    public void playAll(List<Song> songs, int startIndex, SubsonicClient client) {
        this.client = client;
        queue.setAll(songs);
        queueIndex = Math.max(0, Math.min(startIndex, songs.size() - 1));
        loadAndPlay(queue.get(queueIndex));
    }

    /**
     * Appends a song to the end of the queue without changing what's currently playing.
     * If nothing is playing, starts playback immediately.
     */
    public void addToQueue(Song song) {
        queue.add(song);
        if (queueIndex < 0 && client != null) {
            queueIndex = queue.size() - 1;
            loadAndPlay(queue.get(queueIndex));
        }
    }

    public void addToQueue(Song song, SubsonicClient client) {
        this.client = client;
        addToQueue(song);
    }

    public void addToQueue(List<Song> songs, SubsonicClient client) {
        this.client = client;
        queue.addAll(songs);
        if (queueIndex < 0) {
            queueIndex = queue.size() - songs.size();
            loadAndPlay(queue.get(queueIndex));
        }
    }

    public void addNext(Song song, SubsonicClient client) {
        this.client = client;
        if (queue.isEmpty() || queueIndex < 0) {
            addToQueue(song);
        } else {
            queue.add(queueIndex + 1, song);
        }
    }

    public void addNext(List<Song> songs, SubsonicClient client) {
        this.client = client;
        if (queue.isEmpty() || queueIndex < 0) {
            addToQueue(songs, client);
        } else {
            queue.addAll(queueIndex + 1, songs);
        }
    }

    /** Clears all queued songs and stops playback. */
    public void clearQueue() {
        stopInternal();
        queue.clear();
        queueIndex = -1;
        currentSong.set(null);
    }

    /** Toggles play / pause on the current song. */
    public void togglePlayPause() {
        if (mediaPlayer == null) return;
        MediaPlayer.Status status = mediaPlayer.getStatus();
        if (status == MediaPlayer.Status.PLAYING) {
            mediaPlayer.pause();
        } else {
            mediaPlayer.play();
        }
    }

    /** Stops playback (does not clear the queue). */
    public void stop() {
        stopInternal();
    }

    /** Advances to the next song in the queue, respecting the current play mode. */
    public void playNext() {
        if (queue.isEmpty()) return;
        switch (playMode.get()) {
            case REPEAT_ONE -> loadAndPlay(queue.get(queueIndex));  // restart same
            case SHUFFLE    -> {
                queueIndex = (int)(Math.random() * queue.size());
                loadAndPlay(queue.get(queueIndex));
            }
            case REPEAT_ALL -> {
                queueIndex = (queueIndex + 1) % queue.size();
                loadAndPlay(queue.get(queueIndex));
            }
            default -> {  // NORMAL
                if (queueIndex + 1 < queue.size()) {
                    queueIndex++;
                    loadAndPlay(queue.get(queueIndex));
                } else {
                    stopInternal();  // end of queue
                }
            }
        }
    }

    /** Goes back to the previous song, or restarts the current if < 3 s in. */
    public void playPrevious() {
        if (queue.isEmpty()) return;
        // If more than 3 s into the song, restart it instead of going back
        if (mediaPlayer != null) {
            double elapsed = mediaPlayer.getCurrentTime().toSeconds();
            if (elapsed > 3.0) {
                mediaPlayer.seek(Duration.ZERO);
                return;
            }
        }
        if (playMode.get() == PlayMode.SHUFFLE) {
            queueIndex = (int)(Math.random() * queue.size());
        } else if (queueIndex > 0) {
            queueIndex--;
        }
        loadAndPlay(queue.get(queueIndex));
    }

    /**
     * Seeks to a position in the current song.
     *
     * @param fraction 0.0 = beginning, 1.0 = end
     */
    public void seek(double fraction) {
        if (mediaPlayer == null) return;
        Duration total = mediaPlayer.getTotalDuration();
        if (total == null || total.isUnknown() || total.isIndefinite()) return;
        mediaPlayer.seek(total.multiply(Math.max(0.0, Math.min(1.0, fraction))));
    }

    /** Call when the user starts dragging the seek slider. */
    public void beginSeek() { userSeeking = true; }

    /** Call when the user releases the seek slider thumb. */
    public void endSeek(double fraction) {
        userSeeking = false;
        seek(fraction);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Playback Settings
    // ─────────────────────────────────────────────────────────────────────────

    public void setVolume(double v) {
        volume.set(Math.max(0.0, Math.min(1.0, v)));
        if (mediaPlayer != null) mediaPlayer.setVolume(volume.get());
    }

    public void setPlaybackRate(double rate) {
        playbackRate.set(rate);
        if (mediaPlayer != null) mediaPlayer.setRate(rate);
    }

    public void setPlayMode(PlayMode mode) {
        playMode.set(mode);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Property Accessors (for FXML binding)
    // ─────────────────────────────────────────────────────────────────────────

    public ObjectProperty<Song>              currentSongProperty()     { return currentSong; }
    public ObjectProperty<MediaPlayer.Status> playerStatusProperty()   { return playerStatus; }
    public DoubleProperty                    volumeProperty()           { return volume; }
    public DoubleProperty                    seekProgressProperty()     { return seekProgress; }
    public StringProperty                    currentTimeLabelProperty() { return currentTimeLabel; }
    public StringProperty                    totalTimeLabelProperty()   { return totalTimeLabel; }
    public DoubleProperty                    playbackRateProperty()     { return playbackRate; }
    public ObjectProperty<PlayMode>          playModeProperty()         { return playMode; }
    public BooleanProperty                   currentSongStarredProperty() { return currentSongStarred; }
    public ObservableList<Song>              getQueue()                 { return queue; }
    public int                               getQueueIndex()            { return queueIndex; }

    // ─────────────────────────────────────────────────────────────────────────
    // Private — Internal helpers
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Disposes the old MediaPlayer (if any), creates a new one for the given
     * song, attaches all listeners, and starts playback.
     * Must be called on the JavaFX Application Thread.
     */
    private void loadAndPlay(Song song) {
        stopInternal();

        currentSong.set(song);
        currentSongStarred.set(song.isStarred());
        seekProgress.set(0.0);
        currentTimeLabel.set("0:00");
        totalTimeLabel.set(song.getFormattedDuration());

        String url = client.streamUrl(song.id);
        Media  media;
        try {
            media = new Media(url);
        } catch (Exception e) {
            System.err.println("[PlayerService] Bad stream URL: " + e.getMessage());
            return;
        }

        mediaPlayer = new MediaPlayer(media);
        mediaPlayer.setVolume(volume.get());
        mediaPlayer.setRate(playbackRate.get());

        // ── Status listener ──────────────────────────────────────────────────
        mediaPlayer.statusProperty().addListener((obs, oldVal, newVal) ->
                Platform.runLater(() -> playerStatus.set(newVal)));

        // ── Duration ready ───────────────────────────────────────────────────
        mediaPlayer.setOnReady(() -> Platform.runLater(() -> {
            Duration d = mediaPlayer.getTotalDuration();
            if (d != null && !d.isUnknown()) {
                totalTimeLabel.set(formatDuration(d));
            }
        }));

        // ── Current time update (fires every ~250 ms by default) ─────────────
        mediaPlayer.currentTimeProperty().addListener((obs, oldT, newT) -> {
            if (userSeeking) return;
            Platform.runLater(() -> {
                Duration total = mediaPlayer.getTotalDuration();
                if (total == null || total.isUnknown() || total.toMillis() == 0) return;
                double fraction = newT.toSeconds() / total.toSeconds();
                seekProgress.set(fraction);
                currentTimeLabel.set(formatDuration(newT));
            });
        });

        // ── End of media ─────────────────────────────────────────────────────
        mediaPlayer.setOnEndOfMedia(() -> Platform.runLater(this::playNext));

        // ── Error handler ────────────────────────────────────────────────────
        mediaPlayer.setOnError(() -> System.err.println(
                "[PlayerService] Playback error: " + mediaPlayer.getError()));

        mediaPlayer.play();
    }

    private void stopInternal() {
        if (mediaPlayer != null) {
            mediaPlayer.stop();
            mediaPlayer.dispose();
            mediaPlayer = null;
        }
        Platform.runLater(() -> {
            playerStatus.set(MediaPlayer.Status.STOPPED);
            seekProgress.set(0.0);
            currentTimeLabel.set("0:00");
        });
    }

    /** Formats a JavaFX {@link Duration} as {@code "M:SS"} or {@code "H:MM:SS"}. */
    private String formatDuration(Duration d) {
        long totalSeconds = (long) d.toSeconds();
        long h = totalSeconds / 3600;
        long m = (totalSeconds % 3600) / 60;
        long s = totalSeconds % 60;
        if (h > 0) return String.format("%d:%02d:%02d", h, m, s);
        return String.format("%d:%02d", m, s);
    }

    /** @return true if a song is currently playing */
    public boolean isPlaying() {
        return mediaPlayer != null && mediaPlayer.getStatus() == MediaPlayer.Status.PLAYING;
    }

    /** Releases all resources — call when the application closes. */
    public void dispose() {
        stopInternal();
        queue.clear();
    }
}
