package org.example.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.control.Tooltip;
import org.kordamp.ikonli.javafx.FontIcon;
import org.example.theme.AccentColor;
import org.example.theme.AppTheme;
import org.example.theme.ThemeManager;
import org.example.util.SessionManager;

/**
 * Controller for the Settings view.
 *
 * <p>Allows the user to:
 * <ul>
 *   <li>Toggle Dark / Light mode</li>
 *   <li>Select a preset accent color</li>
 *   <li>Enter a custom accent color via {@link ColorPicker}</li>
 * </ul>
 * Changes are applied immediately via {@link ThemeManager}.</p>
 */
public class SettingsController {

    @FXML private Button     darkModeToggleBtn;
    @FXML private FontIcon   darkModeIcon;
    @FXML private FlowPane   swatchPane;
    @FXML private ColorPicker customColorPicker;
    @FXML private Label      serverInfoLabel;
    @FXML private Label      userInfoLabel;

    @FXML
    private void initialize() {
        // Show current session info
        SessionManager sm = SessionManager.getInstance();
        if (sm.getClient() != null) {
            serverInfoLabel.setText("Server: " + sm.getClient().getServerUrl());
            userInfoLabel.setText("User: " + sm.getUsername());
        }

        // Reflect current theme state
        updateDarkModeButton();

        // Build accent color swatches
        buildSwatches();

        // Set color picker to current accent
        ThemeManager tm = ThemeManager.getInstance();
        if (tm.getCustomHex() != null) {
            try {
                customColorPicker.setValue(Color.web(tm.getCustomHex()));
            } catch (Exception ignored) {}
        } else if (tm.getCurrentAccent().getDefaultHex() != null) {
            try {
                customColorPicker.setValue(Color.web(tm.getCurrentAccent().getDefaultHex()));
            } catch (Exception ignored) {}
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // FXML Handlers
    // ─────────────────────────────────────────────────────────────────────────

    @FXML
    private void onToggleDarkMode() {
        ThemeManager.getInstance().toggleTheme();
        updateDarkModeButton();
    }

    @FXML
    private void onCustomColor() {
        // Preview only (don't apply until "Apply" is clicked)
    }

    @FXML
    private void onApplyCustomColor() {
        Color color = customColorPicker.getValue();
        if (color == null) return;
        String hex = String.format("#%02x%02x%02x",
                (int)(color.getRed() * 255),
                (int)(color.getGreen() * 255),
                (int)(color.getBlue() * 255));
        ThemeManager.getInstance().setCustomAccent(hex);
        // Deselect all swatches
        swatchPane.getChildren().forEach(n -> n.getStyleClass().remove("selected"));
    }

    @FXML
    private void onLogout() {
        SessionManager.getInstance().logout();
        org.example.MainApp.getInstance().showLoginView();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Private Helpers
    // ─────────────────────────────────────────────────────────────────────────

    private void updateDarkModeButton() {
        boolean isDark = ThemeManager.getInstance().isDarkMode();
        darkModeIcon.setIconLiteral(isDark ? "fas-sun" : "fas-moon");
        darkModeToggleBtn.setText(isDark ? "Switch to Light" : "Switch to Dark");
    }

    private void buildSwatches() {
        swatchPane.getChildren().clear();
        ThemeManager tm = ThemeManager.getInstance();

        for (AccentColor accent : AccentColor.values()) {
            if (accent == AccentColor.CUSTOM) continue;

            // Colored circle button
            Circle circle = new Circle(16);
            try {
                circle.setFill(Color.web(accent.getDefaultHex()));
            } catch (Exception e) {
                continue;
            }
            circle.setStrokeWidth(2);
            circle.setStroke(Color.TRANSPARENT);

            javafx.scene.layout.StackPane swatch = new javafx.scene.layout.StackPane(circle);
            swatch.getStyleClass().add("accent-swatch");
            Tooltip.install(swatch, new Tooltip(accent.getDisplayName()));

            // Mark currently selected
            if (tm.getCurrentAccent() == accent && tm.getCustomHex() == null) {
                swatch.getStyleClass().add("selected");
                circle.setStroke(Color.WHITE);
            }

            swatch.setOnMouseClicked(e -> {
                ThemeManager.getInstance().setAccent(accent);
                // Update selection visual
                swatchPane.getChildren().forEach(n -> {
                    n.getStyleClass().remove("selected");
                    // Reset stroke on all circles
                    if (n instanceof javafx.scene.layout.StackPane sp) {
                        sp.getChildren().stream()
                                .filter(c -> c instanceof Circle)
                                .forEach(c -> ((Circle)c).setStroke(Color.TRANSPARENT));
                    }
                });
                swatch.getStyleClass().add("selected");
                circle.setStroke(Color.WHITE);
            });

            swatchPane.getChildren().add(swatch);
        }
    }
}
