package org.example.controller;

import org.example.api.SubsonicClient;

/**
 * Marker interface for controllers that need a {@link SubsonicClient} injected
 * after FXML loading.
 *
 * <p>{@link MainController} calls {@code setClient()} on any controller that
 * implements this interface immediately after loading the FXML.</p>
 */
public interface ClientAware {
    void setClient(SubsonicClient client);
}
