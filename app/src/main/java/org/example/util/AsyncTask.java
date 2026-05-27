package org.example.util;

import javafx.application.Platform;

import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Convenience helpers for running background tasks and delivering results
 * back to the JavaFX Application Thread.
 *
 * <h3>Usage example</h3>
 * <pre>{@code
 * AsyncTask.run(
 *     () -> subsonicClient.getAlbumList("newest", 50, 0).join(),
 *     albums -> albumController.populate(albums),
 *     err    -> showError(err.getMessage())
 * );
 * }</pre>
 */
public final class AsyncTask {

    private AsyncTask() {}

    /**
     * Runs {@code task} on a background thread.
     * On success, calls {@code onSuccess} on the JavaFX Application Thread.
     * On failure, calls {@code onError} on the JavaFX Application Thread.
     *
     * @param <T>       result type
     * @param task      background computation (must not touch UI)
     * @param onSuccess UI callback with the result
     * @param onError   UI callback with the exception
     */
    public static <T> void run(Supplier<T> task,
                               Consumer<T> onSuccess,
                               Consumer<Throwable> onError) {
        CompletableFuture
                .supplyAsync(task)
                .whenComplete((result, ex) -> Platform.runLater(() -> {
                    if (ex != null) {
                        // Unwrap CompletionException to get the real cause
                        Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                        onError.accept(cause);
                    } else {
                        onSuccess.accept(result);
                    }
                }));
    }

    /**
     * Runs a fire-and-forget {@code task} on a background thread.
     * Any exception is silently logged.
     */
    public static void runSilent(Runnable task) {
        CompletableFuture.runAsync(task)
                .exceptionally(ex -> {
                    System.err.println("[AsyncTask] Background task failed: " + ex.getMessage());
                    return null;
                });
    }

    /**
     * Runs {@code task} on a background thread with no error callback
     * (errors are delivered to {@code onError} using {@link Throwable#getMessage()}).
     */
    public static <T> void run(Supplier<T> task,
                               Consumer<T> onSuccess) {
        run(task, onSuccess, ex ->
                System.err.println("[AsyncTask] Unhandled error: " + ex.getMessage()));
    }
}
