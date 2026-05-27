package org.example.util;

import javafx.scene.image.Image;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Thread-safe LRU cache for cover art {@link Image} objects.
 *
 * <p>Avoids re-downloading the same cover art multiple times as the user
 * scrolls through album/artist grids.  The cache holds at most
 * {@link #MAX_SIZE} entries; the least-recently-used entry is evicted
 * when the cap is reached.</p>
 *
 * <p>Images are loaded in the background (JavaFX {@code Image} background
 * loading is enabled when constructed with {@code backgroundLoading=true}).
 * This ensures we never block the JavaFX Application Thread.</p>
 */
public class ImageCache {

    private static ImageCache instance;

    /** Maximum number of images to keep in memory. */
    private static final int MAX_SIZE = 200;

    /** Placeholder shown while the real image is loading or on error. */
    private static final String PLACEHOLDER_URL =
            ImageCache.class.getResource("/org/example/img/placeholder.png") != null
                    ? ImageCache.class.getResource("/org/example/img/placeholder.png").toExternalForm()
                    : null;

    // LinkedHashMap in access-order mode → automatic LRU eviction
    private final Map<String, Image> cache = new LinkedHashMap<>(MAX_SIZE, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Image> eldest) {
            return size() > MAX_SIZE;
        }
    };

    private ImageCache() {}

    public static ImageCache getInstance() {
        if (instance == null) instance = new ImageCache();
        return instance;
    }

    /**
     * Returns a cached {@link Image} for the given URL, loading it
     * asynchronously if not already cached.
     *
     * @param url the cover art URL (including auth params)
     * @param size pixel size hint for the request (not used for cache key disambiguation here)
     * @return an {@link Image} (may still be loading)
     */
    public synchronized Image get(String url, int size) {
        if (url == null || url.isBlank()) return getPlaceholder();
        return cache.computeIfAbsent(url, k ->
                new Image(k, size, size, true, true, true));  // backgroundLoading = true
    }

    /**
     * Returns the shared placeholder image, or {@code null} if no
     * placeholder resource was found.
     */
    public Image getPlaceholder() {
        if (PLACEHOLDER_URL == null) return null;
        return cache.computeIfAbsent("__placeholder__",
                k -> new Image(PLACEHOLDER_URL, 300, 300, true, true));
    }

    /** Clears the entire cache (e.g. on logout). */
    public synchronized void clear() {
        cache.clear();
    }

    /** @return current number of cached images */
    public synchronized int size() {
        return cache.size();
    }
}
