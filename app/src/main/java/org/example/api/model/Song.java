package org.example.api.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Represents a song/track from the Subsonic API.
 * The {@code starred} field is non-null when the song is starred (liked) by the user.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class Song {
    public String id;
    public String title;
    public String artist;
    public String artistId;
    public String album;
    public String albumId;
    public String coverArt;
    public Integer duration;   // seconds
    public Integer track;      // track number
    public Integer year;
    public String starred;     // ISO-8601 date string if starred, null otherwise
    public Long size;          // file size in bytes
    public String contentType;
    public String suffix;
    public Integer bitRate;
    public String path;
    public Integer discNumber;

    /** @return true if this song is starred/liked by the user */
    public boolean isStarred() {
        return starred != null && !starred.isEmpty();
    }

    /** @return display title, falling back to "Unknown Title" */
    public String getDisplayTitle() {
        return (title != null && !title.isBlank()) ? title : "Unknown Title";
    }

    /** @return display artist, falling back to "Unknown Artist" */
    public String getDisplayArtist() {
        return (artist != null && !artist.isBlank()) ? artist : "Unknown Artist";
    }

    /** @return "MM:SS" formatted duration string */
    public String getFormattedDuration() {
        if (duration == null || duration <= 0) return "0:00";
        int mins = duration / 60;
        int secs = duration % 60;
        return String.format("%d:%02d", mins, secs);
    }

    @Override
    public String toString() {
        return getDisplayTitle() + " — " + getDisplayArtist();
    }
}
