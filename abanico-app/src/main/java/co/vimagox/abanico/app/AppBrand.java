package co.vimagox.abanico.app;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;

/**
 * An app's own name and logo, shown where Abanico's logo is (the sidebar's top left and the home page). The logo is the app's file, shown as it
 * is, never redrawn: a PNG, JPEG, GIF or BMP, what JavaFX's {@link Image} reads (it reads no SVG). A second logo is for the dark app. A logo
 * that cannot be read is shown as the name, in text.
 */
final class AppBrand {
    final String name;
    final String logo;
    final String darkLogo;

    /** [logo] and [darkLogo]: URLs, or {@code null}. */
    AppBrand(String name, String logo, String darkLogo) {
        if (name == null || name.trim().isEmpty()) throw new IllegalArgumentException("A brand needs a name");
        this.name = name;
        this.logo = logo;
        this.darkLogo = darkLogo;
    }

    /** The logo, [height] pixels tall (its width from its own proportions), or the name in text when there is no logo or it cannot be read. */
    Node logo(double height) {
        ImageView light = view(logo, height);
        if (light == null) {
            Label text = new Label(name);
            text.getStyleClass().add("abanico-brand-name");
            text.setStyle("-fx-font-size: " + Math.round(height * 0.8) + "px;");
            Fonts.use(text, Fonts.DISPLAY);
            return text;
        }
        light.getStyleClass().add("abanico-brand-logo");
        StackPane box = new StackPane(light);
        box.getStyleClass().add("abanico-brand");
        // its own width, at the left, as Abanico's logo is: a box stretched to the page would centre it
        box.setMaxWidth(Region.USE_PREF_SIZE);
        box.setAlignment(Pos.CENTER_LEFT);
        ImageView dark = view(darkLogo, height);
        if (dark != null) {
            // which of the two shows is the style sheet's: .abanico.dark swaps them
            light.getStyleClass().add("abanico-brand-light");
            dark.getStyleClass().addAll("abanico-brand-logo", "abanico-brand-dark");
            box.getChildren().add(dark);
        }
        box.setAccessibleText(name);
        return box;
    }

    private static ImageView view(String url, double height) {
        if (url == null) return null;
        Image image = new Image(url, false);
        if (image.isError() || image.getHeight() <= 0) return null;
        ImageView v = new ImageView(image);
        v.setPreserveRatio(true);
        v.setSmooth(true);
        v.setFitHeight(height);
        return v;
    }
}
