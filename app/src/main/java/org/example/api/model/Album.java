package org.example.api.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Represents an album from the Subsonic API (ID3-based).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class Album {
    public String id;
    public String name;
    public String artist;
    public String artistId;
    public String coverArt;
    public Integer songCount;
    public Integer year;
    public String starred;    // non-null → starred
    public Integer duration;  // total duration in seconds
    public String genre;

    /** @return true if this album is starred/liked */
    public boolean isStarred() {
        return starred != null && !starred.isEmpty();
    }

    /** @return display name, falling back to "Unknown Album" */
    public String getDisplayName() {
        return (name != null && !name.isBlank()) ? name : "Unknown Album";
    }

    /** @return display artist, falling back to "Unknown Artist" */
    public String getDisplayArtist() {
        return (artist != null && !artist.isBlank()) ? artist : "Unknown Artist";
    }

    /** @return year as string, or empty string if unknown */
    public String getYearString() {
        return year != null && year > 0 ? String.valueOf(year) : "";
    }

    @Override
    public String toString() {
        return getDisplayName();
    }
}
