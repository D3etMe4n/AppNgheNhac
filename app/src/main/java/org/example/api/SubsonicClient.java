package org.example.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.api.model.*;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

/**
 * Client for the Subsonic REST API (compatible with Navidrome).
 *
 * <h3>Authentication</h3>
 * Every request includes:
 * <ul>
 *   <li>{@code u} — username</li>
 *   <li>{@code s} — random salt (hex string, 16 chars)</li>
 *   <li>{@code t} — token = MD5(password + salt)</li>
 *   <li>{@code v} — API version (1.16.1)</li>
 *   <li>{@code c} — client name (SonicFX)</li>
 *   <li>{@code f} — response format (json)</li>
 * </ul>
 *
 * <h3>Thread Safety</h3>
 * All methods returning {@link CompletableFuture} execute on a dedicated
 * thread pool — never on the JavaFX Application Thread.
 * Callers must use {@code Platform.runLater()} to update UI from the result.
 */
public class SubsonicClient {

    private static final String API_VERSION = "1.16.1";
    private static final String CLIENT_NAME = "SonicFX";

    private final HttpClient     httpClient;
    private final ObjectMapper   mapper;
    private final String         baseRestUrl;  // e.g. "http://localhost:4533/rest"
    private final String         username;
    private final String         password;
    private final SecureRandom   random  = new SecureRandom();
    private final ExecutorService executor = Executors.newCachedThreadPool(r -> {
        Thread t = new Thread(r, "subsonic-api");
        t.setDaemon(true);
        return t;
    });

    // ─────────────────────────────────────────────────────────────────────────
    // Construction
    // ─────────────────────────────────────────────────────────────────────────

    public SubsonicClient(String baseUrl, String username, String password) {
        this.httpClient  = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(15))
                .build();
        this.mapper      = new ObjectMapper();
        this.username    = username;
        this.password    = password;
        this.baseRestUrl = normalizeBaseUrl(baseUrl);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // API Methods — all async via CompletableFuture
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Pings the server to verify connectivity and credentials.
     * @return CompletableFuture&lt;Boolean&gt; — true if server responds "ok"
     */
    public CompletableFuture<Boolean> ping() {
        return CompletableFuture.supplyAsync(() -> {
            try {
                SubsonicResponse resp = get("ping.view", Collections.emptyMap());
                return resp.response != null && "ok".equals(resp.response.status);
            } catch (Exception e) {
                throw new RuntimeException("Ping failed: " + e.getMessage(), e);
            }
        }, executor);
    }

    /**
     * Fetches a set of random songs.
     * @param size number of songs to return (max 500)
     */
    public CompletableFuture<List<Song>> getRandomSongs(int size) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                SubsonicResponse resp = get("getRandomSongs.view",
                        Map.of("size", String.valueOf(size)));
                ensureOk(resp);
                SubsonicResponse.RandomSongs rs = resp.response.randomSongs;
                return rs == null || rs.song == null ? List.of() : rs.song;
            } catch (Exception e) {
                throw new RuntimeException("getRandomSongs failed", e);
            }
        }, executor);
    }

    /**
     * Fetches the album list using ID3 tags.
     * @param type   one of: "alphabeticalByName", "newest", "frequent", "recent",
     *               "starred", "random", "alphabeticalByArtist"
     * @param size   number of albums (max 500)
     * @param offset for pagination
     */
    public CompletableFuture<List<Album>> getAlbumList(String type, int size, int offset) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                Map<String, String> params = new LinkedHashMap<>();
                params.put("type",   type);
                params.put("size",   String.valueOf(size));
                params.put("offset", String.valueOf(offset));
                SubsonicResponse resp = get("getAlbumList2.view", params);
                ensureOk(resp);
                SubsonicResponse.AlbumList2 albums = resp.response.albumList2;
                return albums == null || albums.album == null ? List.of() : albums.album;
            } catch (Exception e) {
                throw new RuntimeException("getAlbumList failed", e);
            }
        }, executor);
    }

    /**
     * Fetches all artists (ID3-based), flattening alphabetical index buckets.
     */
    public CompletableFuture<List<Artist>> getArtists() {
        return CompletableFuture.supplyAsync(() -> {
            try {
                SubsonicResponse resp = get("getArtists.view", Collections.emptyMap());
                ensureOk(resp);
                SubsonicResponse.ArtistsWrapper artists = resp.response.artists;
                if (artists == null || artists.index == null) return List.of();
                return artists.index.stream()
                        .filter(idx -> idx.artist != null)
                        .flatMap(idx -> idx.artist.stream())
                        .collect(Collectors.toList());
            } catch (Exception e) {
                throw new RuntimeException("getArtists failed", e);
            }
        }, executor);
    }

    /**
     * Fetches albums for a specific artist.
     */
    public CompletableFuture<List<Album>> getArtistAlbums(String artistId) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                SubsonicResponse resp = get("getArtist.view", Map.of("id", artistId));
                ensureOk(resp);
                SubsonicResponse.ArtistDetail artist = resp.response.artist;
                return artist == null || artist.album == null ? List.of() : artist.album;
            } catch (Exception e) {
                throw new RuntimeException("getArtistAlbums failed", e);
            }
        }, executor);
    }

    /**
     * Fetches all songs belonging to a specific album.
     */
    public CompletableFuture<List<Song>> getAlbumSongs(String albumId) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                SubsonicResponse resp = get("getAlbum.view", Map.of("id", albumId));
                ensureOk(resp);
                SubsonicResponse.AlbumDetail album = resp.response.album;
                return album == null || album.song == null ? List.of() : album.song;
            } catch (Exception e) {
                throw new RuntimeException("getAlbumSongs failed", e);
            }
        }, executor);
    }

    /**
     * Searches for songs matching the query string.
     * Albums and artists are excluded from the search result.
     */
    public CompletableFuture<List<Song>> searchSongs(String query, int count) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                Map<String, String> params = new LinkedHashMap<>();
                params.put("query",       query);
                params.put("songCount",   String.valueOf(count));
                params.put("albumCount",  "0");
                params.put("artistCount", "0");
                SubsonicResponse resp = get("search3.view", params);
                ensureOk(resp);
                SubsonicResponse.SearchResult3 result = resp.response.searchResult3;
                return result == null || result.song == null ? List.of() : result.song;
            } catch (Exception e) {
                throw new RuntimeException("searchSongs failed", e);
            }
        }, executor);
    }

    /**
     * Returns all starred (liked) songs for the current user.
     */
    public CompletableFuture<List<Song>> getStarred() {
        return CompletableFuture.supplyAsync(() -> {
            try {
                SubsonicResponse resp = get("getStarred2.view", Collections.emptyMap());
                ensureOk(resp);
                SubsonicResponse.Starred2 starred = resp.response.starred2;
                return starred == null || starred.song == null ? List.of() : starred.song;
            } catch (Exception e) {
                throw new RuntimeException("getStarred failed", e);
            }
        }, executor);
    }

    /**
     * Stars (likes) a song, album, or artist by ID.
     */
    public CompletableFuture<Void> star(String id) {
        return CompletableFuture.runAsync(() -> {
            try {
                ensureOk(get("star.view", Map.of("id", id)));
            } catch (Exception e) {
                throw new RuntimeException("star failed", e);
            }
        }, executor);
    }

    /**
     * Removes the star (like) from a song, album, or artist.
     */
    public CompletableFuture<Void> star(String paramName, String id) {
        return CompletableFuture.runAsync(() -> {
            try {
                ensureOk(get("star.view", Map.of(paramName, id)));
            } catch (Exception e) {
                throw new RuntimeException("star failed", e);
            }
        }, executor);
    }

    public CompletableFuture<Void> unstar(String paramName, String id) {
        return CompletableFuture.runAsync(() -> {
            try {
                ensureOk(get("unstar.view", Map.of(paramName, id)));
            } catch (Exception e) {
                throw new RuntimeException("unstar failed", e);
            }
        }, executor);
    }

    public CompletableFuture<Void> unstar(String id) {
        return CompletableFuture.runAsync(() -> {
            try {
                ensureOk(get("unstar.view", Map.of("id", id)));
            } catch (Exception e) {
                throw new RuntimeException("unstar failed", e);
            }
        }, executor);
    }

    /**
     * Fetches all playlists visible to the current user.
     */
    public CompletableFuture<List<Playlist>> getPlaylists() {
        return CompletableFuture.supplyAsync(() -> {
            try {
                SubsonicResponse resp = get("getPlaylists.view", Collections.emptyMap());
                ensureOk(resp);
                SubsonicResponse.PlaylistsWrapper pw = resp.response.playlists;
                return pw == null || pw.playlist == null ? List.of() : pw.playlist;
            } catch (Exception e) {
                throw new RuntimeException("getPlaylists failed", e);
            }
        }, executor);
    }

    /**
     * Fetches the songs (entries) inside a specific playlist.
     */
    public CompletableFuture<List<Song>> getPlaylistSongs(String playlistId) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                SubsonicResponse resp = get("getPlaylist.view", Map.of("id", playlistId));
                ensureOk(resp);
                SubsonicResponse.PlaylistDetail pd = resp.response.playlist;
                return pd == null || pd.entry == null ? List.of() : pd.entry;
            } catch (Exception e) {
                throw new RuntimeException("getPlaylistSongs failed", e);
            }
        }, executor);
    }

    /**
     * Creates a new empty playlist with the given name.
     */
    public CompletableFuture<Void> createPlaylist(String name) {
        return CompletableFuture.runAsync(() -> {
            try {
                ensureOk(get("createPlaylist.view", Map.of("name", name)));
            } catch (Exception e) {
                throw new RuntimeException("createPlaylist failed", e);
            }
        }, executor);
    }

    /**
     * Adds a single song to an existing playlist.
     */
    public CompletableFuture<Void> addToPlaylist(String playlistId, String songId) {
        return CompletableFuture.runAsync(() -> {
            try {
                Map<String, String> params = new LinkedHashMap<>();
                params.put("playlistId",  playlistId);
                params.put("songIdToAdd", songId);
                ensureOk(get("updatePlaylist.view", params));
            } catch (Exception e) {
                throw new RuntimeException("addToPlaylist failed", e);
            }
        }, executor);
    }

    /**
     * Removes the song at the given 0-based index from a playlist.
     */
    public CompletableFuture<Void> removeFromPlaylist(String playlistId, int songIndex) {
        return CompletableFuture.runAsync(() -> {
            try {
                Map<String, String> params = new LinkedHashMap<>();
                params.put("playlistId",        playlistId);
                params.put("songIndexToRemove", String.valueOf(songIndex));
                ensureOk(get("updatePlaylist.view", params));
            } catch (Exception e) {
                throw new RuntimeException("removeFromPlaylist failed", e);
            }
        }, executor);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // URL Builders (synchronous — used directly with MediaPlayer / ImageView)
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Builds the streaming URL for a song.
     * This URL is passed directly to {@link javafx.scene.media.Media}.
     * Authentication params are embedded in the URL.
     */
    public String streamUrl(String songId) {
        return buildUrl("stream.view", Map.of("id", songId));
    }

    /**
     * Builds the URL to fetch a cover art image at the requested size.
     * Authentication params are embedded in the URL.
     */
    public String coverArtUrl(String coverArtId, int size) {
        Map<String, String> params = new LinkedHashMap<>();
        params.put("id",   coverArtId);
        params.put("size", String.valueOf(size));
        return buildUrl("getCoverArt.view", params);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Accessors
    // ─────────────────────────────────────────────────────────────────────────

    /** @return the server base URL (without /rest) for display */
    public String getServerUrl() {
        return baseRestUrl.endsWith("/rest")
                ? baseRestUrl.substring(0, baseRestUrl.length() - 5)
                : baseRestUrl;
    }

    public String getUsername() { return username; }

    /** Shuts down the internal thread pool. Call on application exit. */
    public void shutdown() {
        executor.shutdownNow();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Private Helpers
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Sends a GET request to the given Subsonic endpoint with the supplied params
     * (auth params are added automatically) and deserialises the JSON response.
     */
    private SubsonicResponse get(String endpoint, Map<String, String> params) throws Exception {
        URI uri = URI.create(buildUrl(endpoint, params));
        HttpRequest request = HttpRequest.newBuilder(uri)
                .GET()
                .timeout(Duration.ofSeconds(30))
                .build();
        HttpResponse<String> response = httpClient.send(request,
                HttpResponse.BodyHandlers.ofString());
        return mapper.readValue(response.body(), SubsonicResponse.class);
    }

    /**
     * Assembles the full API URL including authentication parameters.
     * A fresh salt is generated for every call.
     */
    private String buildUrl(String endpoint, Map<String, String> extraParams) {
        String salt  = randomSalt();
        String token = md5(password + salt);

        Map<String, String> query = new LinkedHashMap<>();
        query.put("u", username);
        query.put("s", salt);
        query.put("t", token);
        query.put("v", API_VERSION);
        query.put("c", CLIENT_NAME);
        query.put("f", "json");
        query.putAll(extraParams);

        StringBuilder sb = new StringBuilder(baseRestUrl)
                .append('/').append(endpoint).append('?');
        boolean first = true;
        for (Map.Entry<String, String> e : query.entrySet()) {
            if (!first) sb.append('&');
            first = false;
            sb.append(encode(e.getKey())).append('=').append(encode(e.getValue()));
        }
        return sb.toString();
    }

    /** Generates a 16-character random hex salt. */
    private String randomSalt() {
        byte[] bytes = new byte[8];
        random.nextBytes(bytes);
        StringBuilder sb = new StringBuilder(16);
        for (byte b : bytes) sb.append(String.format("%02x", b));
        return sb.toString();
    }

    /** Computes the MD5 hex digest of the input string. */
    private String md5(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(32);
            for (byte b : digest) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException("MD5 unavailable", e);
        }
    }

    private String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    /**
     * Throws if the Subsonic response status is not "ok".
     */
    private void ensureOk(SubsonicResponse response) {
        if (response == null || response.response == null) {
            throw new IllegalStateException("Empty response from server");
        }
        if (!"ok".equals(response.response.status)) {
            String msg = response.response.error != null
                    ? response.response.error.message : "Unknown server error";
            throw new IllegalStateException(msg);
        }
    }

    /**
     * Ensures the base URL ends with "/rest" (strips trailing slash first).
     */
    private String normalizeBaseUrl(String baseUrl) {
        String trimmed = baseUrl.endsWith("/")
                ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        return trimmed.endsWith("/rest") ? trimmed : trimmed + "/rest";
    }
}
