package org.example.api.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * Root wrapper for all Subsonic API JSON responses.
 *
 * <p>The Subsonic API always returns a top-level object with a "subsonic-response" key.
 * Depending on the endpoint called, different fields inside {@link Body} will be populated.</p>
 *
 * <p>Example raw JSON structure:
 * <pre>
 * {
 *   "subsonic-response": {
 *     "status": "ok",
 *     "version": "1.16.1",
 *     "randomSongs": { "song": [...] }
 *   }
 * }
 * </pre>
 * </p>
 */
public class SubsonicResponse {

    @JsonProperty("subsonic-response")
    public Body response;

    // ─────────────────────────────────────────────────────────────────────────
    // Response body — contains status + one of many possible payload fields
    // ─────────────────────────────────────────────────────────────────────────

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Body {
        public String status;
        public String version;
        public SubsonicError error;

        // Payloads (only one is non-null per response)
        public RandomSongs randomSongs;
        public SearchResult3 searchResult3;
        public AlbumList2 albumList2;
        public ArtistsWrapper artists;
        public AlbumDetail album;
        public ArtistDetail artist;
        public Starred2 starred2;
        public PlaylistsWrapper playlists;
        public PlaylistDetail playlist;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Payload inner classes
    // ─────────────────────────────────────────────────────────────────────────

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class SubsonicError {
        public int code;
        public String message;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class RandomSongs {
        public List<Song> song;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class SearchResult3 {
        public List<Song> song;
        public List<Album> album;
        public List<Artist> artist;
    }

    /** Response for getAlbumList2.view */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class AlbumList2 {
        public List<Album> album;
    }

    /** Response for getArtists.view — list of alphabetical index entries */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ArtistsWrapper {
        public List<ArtistIndex> index;
    }

    /** A single alphabetical index (e.g. "A", "B") containing a list of artists */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ArtistIndex {
        public String name;
        public List<Artist> artist;
    }

    /** Response for getAlbum.view — album with its songs */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class AlbumDetail {
        public String id;
        public String name;
        public String artist;
        public String artistId;
        public String coverArt;
        public Integer songCount;
        public Integer duration;
        public List<Song> song;
    }

    /** Response for getArtist.view — artist with their albums */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ArtistDetail {
        public String id;
        public String name;
        public String coverArt;
        public List<Album> album;
    }

    /** Response for getStarred2.view */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Starred2 {
        public List<Song> song;
        public List<Album> album;
        public List<Artist> artist;
    }

    /** Response for getPlaylists.view */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class PlaylistsWrapper {
        public List<Playlist> playlist;
    }

    /** Response for getPlaylist.view — playlist with its song entries */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class PlaylistDetail {
        public String id;
        public String name;
        public String comment;
        public Integer songCount;
        public Integer duration;
        public String coverArt;
        public List<Song> entry;
    }
}
