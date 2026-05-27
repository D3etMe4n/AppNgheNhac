package org.example.api.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

/**
 * Represents a playlist from the Subsonic API.
 * The {@code entry} list is populated only when fetching a specific playlist's details.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class Playlist {
    public String id;
    public String name;
    public String comment;
    public String owner;
    public Boolean pub;         // is public
    public Integer songCount;
    public Integer duration;    // total in seconds
    public String coverArt;
    public List<Song> entry;   // songs — only populated by getPlaylist.view

    /** @return "X hr Y min" or "Y min" formatted duration */
    public String getFormattedDuration() {
        if (duration == null || duration <= 0) return "0 min";
        int hours = duration / 3600;
        int mins  = (duration % 3600) / 60;
        if (hours > 0) return hours + " hr " + mins + " min";
        return mins + " min";
    }

    /** @return "N songs" */
    public String getSongCountLabel() {
        if (songCount == null) return "0 songs";
        return songCount + (songCount == 1 ? " song" : " songs");
    }

    @Override
    public String toString() {
        return name != null ? name : "Unnamed Playlist";
    }
}
