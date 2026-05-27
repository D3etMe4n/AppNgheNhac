package org.example.controller;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TextField;
import org.example.api.SubsonicClient;
import org.example.util.AsyncTask;
import org.example.util.SessionManager;

/**
 * Controller for the Login screen.
 *
 * <p>Validates user input, calls {@link SubsonicClient#ping()} on a background
 * thread to verify credentials, and on success stores the authenticated client
 * in {@link SessionManager} then asks {@link org.example.MainApp} to show the
 * main window.</p>
 */
public class LoginController {

    @FXML private TextField         serverUrlField;
    @FXML private TextField         usernameField;
    @FXML private PasswordField     passwordField;
    @FXML private Button            loginButton;
    @FXML private ProgressIndicator loadingSpinner;
    @FXML private Label             statusLabel;

    @FXML
    private void initialize() {
        // Pre-fill from saved preferences
        SessionManager sm = SessionManager.getInstance();
        serverUrlField.setText(sm.getServerUrl());
        usernameField.setText(sm.getUsername());

        // Allow Enter key in password field to trigger login
        passwordField.setOnAction(e -> onLogin());
    }

    /** Called when the "LOG IN" button is pressed or Enter is hit. */
    @FXML
    private void onLogin() {
        String serverUrl = serverUrlField.getText().trim();
        String username  = usernameField.getText().trim();
        String password  = passwordField.getText();

        // Basic validation
        if (serverUrl.isEmpty() || username.isEmpty() || password.isEmpty()) {
            showError("Please fill in all fields.");
            return;
        }

        setLoading(true);
        showStatus("Connecting to " + serverUrl + "…", "loading");

        SubsonicClient client = new SubsonicClient(serverUrl, username, password);

        // Run ping on background thread — never block the FX thread
        AsyncTask.run(
            () -> client.ping().join(),  // blocks background thread, not FX thread
            success -> {
                if (Boolean.TRUE.equals(success)) {
                    // Save credentials (not password)
                    SessionManager sm = SessionManager.getInstance();
                    sm.setClient(client);
                    sm.saveServerUrl(serverUrl);
                    sm.saveUsername(username);

                    showStatus("Connected! Loading…", "success");
                    // Delegate to MainApp to switch scene
                    org.example.MainApp.getInstance().showMainView();
                } else {
                    setLoading(false);
                    showError("Login failed — invalid credentials.");
                }
            },
            err -> {
                setLoading(false);
                showError("Connection error: " + err.getMessage());
            }
        );
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Private helpers
    // ─────────────────────────────────────────────────────────────────────────

    private void setLoading(boolean loading) {
        loginButton.setDisable(loading);
        loadingSpinner.setVisible(loading);
        serverUrlField.setDisable(loading);
        usernameField.setDisable(loading);
        passwordField.setDisable(loading);
    }

    private void showError(String message) {
        statusLabel.setText(message);
        statusLabel.getStyleClass().removeAll("loading", "success", "error");
        statusLabel.getStyleClass().add("error");
    }

    private void showStatus(String message, String cssClass) {
        statusLabel.setText(message);
        statusLabel.getStyleClass().removeAll("loading", "success", "error");
        statusLabel.getStyleClass().add(cssClass);
    }
}
