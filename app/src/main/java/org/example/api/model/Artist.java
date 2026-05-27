package org.example.api.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Represents an artist from the Subsonic API (ID3-based).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class Artist {
    public String id;
    public String name;
    public Integer albumCount;
    public String coverArt;
    public String starred;    // non-null → starred

    /** @return true if this artist is starred */
    public boolean isStarred() {
        return starred != null && !starred.isEmpty();
    }

    /** @return display name, falling back to "Unknown Artist" */
    public String getDisplayName() {
        return (name != null && !name.isBlank()) ? name : "Unknown Artist";
    }

    @Override
    public String toString() {
        return getDisplayName();
    }
}
