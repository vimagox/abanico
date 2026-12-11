package co.vimagox.abanico.app;

import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.SnapshotParameters;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.SVGPath;
import javafx.scene.shape.Shape;
import javafx.scene.transform.Rotate;
import javafx.scene.transform.Scale;

import java.util.ArrayList;
import java.util.List;

/**
 * The Abanico mark, wordmark and app icon, drawn from the geometry of the brand's SVG files (in {@code brand/} at the root of the repository),
 * and the Sunset colours. The fan always has four blades in this order: Sun, Orange, Pink, Plum.
 */
public final class Brand {
    public static final Color SUN = Color.web("#FFC93C");
    public static final Color ORANGE = Color.web("#FF8A3D");
    public static final Color PINK = Color.web("#F2465B");
    public static final Color PLUM = Color.web("#9B2C8F");
    public static final Color INK = Color.web("#1E1530");
    public static final Color GROUND = Color.web("#F8F4F4");

    private static final Color[] FAN = {SUN, ORANGE, PINK, PLUM};
    private static final double[] ANGLES = {-42, -14, 14, 42};

    private Brand() {}

    /** The fan alone, [height] pixels tall, with the pin cut out where the blades meet. */
    public static Node mark(double height) {
        Group fan = new Group();
        fan.getChildren().add(viewBox(4, 14, 112, 104));
        for (int i = 0; i < 4; i++) {
            // Shape.subtract ignores transforms: cut the pin in the blade's own frame, then turn the result
            Rotate turn = new Rotate(ANGLES[i], 60, 104);
            javafx.geometry.Point2D pin = turn.inverseTransform(60, 91);
            Rectangle blade = blade(47, 30, 26, 74, 13, 0, 60, 104);
            Shape cut = Shape.subtract(blade, new Circle(pin.getX(), pin.getY(), 5.5));
            cut.getTransforms().add(turn);
            cut.setFill(FAN[i]);
            fan.getChildren().add(cut);
        }
        return scaled(fan, -4, -14, height / 104.0);
    }

    /** The logo: the word abanico with the fan for the dot of the i, [height] pixels tall; Ink letters, or Ground ones when [reversed]. */
    public static Node logo(double height, boolean reversed) {
        SVGPath letters = new SVGPath();
        letters.setContent(LETTERS);
        letters.setFill(reversed ? GROUND : INK);
        // in the app the letters follow the theme (.abanico-logo-letters in abanico.css)
        letters.getStyleClass().add("abanico-logo-letters");
        Group logo = new Group(viewBox(31, -950, 3859, 979), letters);
        for (int i = 0; i < 4; i++) {
            Rectangle blade = blade(2514.6, -844.8, 94.8, 258.6, 47.4, ANGLES[i], 2562.0, -586.2);
            blade.setFill(FAN[i]);
            logo.getChildren().add(blade);
        }
        logo.getStyleClass().add("abanico-logo");
        return scaled(logo, -31, 950, height / 979.0);
    }

    /** The app icon (the fan on Ink, in a rounded square), [size] pixels square. */
    public static Node icon(double size) {
        Rectangle square = new Rectangle(0, 0, 120, 120);
        square.setArcWidth(52);
        square.setArcHeight(52);
        square.setFill(INK);
        Group fan = new Group();
        for (int i = 0; i < 4; i++) {
            Rectangle blade = blade(47, 30, 26, 74, 13, ANGLES[i], 60, 104);
            blade.setFill(FAN[i]);
            fan.getChildren().add(blade);
        }
        fan.getChildren().add(new Circle(60, 91, 5.5, INK));
        fan.getTransforms().addAll(new javafx.scene.transform.Translate(12, 6), new Scale(0.8, 0.8, 0, 0));
        return scaled(new Group(viewBox(0, 0, 120, 120), square, fan), 0, 0, size / 120.0);
    }

    /** The app icon as window icons, from 16 to 256 pixels. Call on the JavaFX thread. */
    public static List<Image> windowIcons() {
        List<Image> icons = new ArrayList<>();
        SnapshotParameters p = new SnapshotParameters();
        p.setFill(Color.TRANSPARENT);
        for (int size : new int[] {16, 24, 32, 48, 64, 128, 256}) {
            icons.add(icon(size).snapshot(p, null));
        }
        return icons;
    }

    /** An invisible box the size of the SVG's viewBox, so the drawing measures as the SVG does. */
    private static Rectangle viewBox(double x, double y, double w, double h) {
        Rectangle box = new Rectangle(x, y, w, h);
        box.setFill(Color.TRANSPARENT);
        box.setMouseTransparent(true);
        return box;
    }

    private static Rectangle blade(double x, double y, double w, double h, double r, double angle, double px, double py) {
        Rectangle blade = new Rectangle(x, y, w, h);
        blade.setArcWidth(2 * r);
        blade.setArcHeight(2 * r);
        blade.getTransforms().add(new Rotate(angle, px, py));
        return blade;
    }

    /** [content] moved by (dx, dy) (the viewBox's origin to 0, 0), then scaled by [k], in a group of its own. */
    private static Node scaled(Group content, double dx, double dy, double k) {
        content.getTransforms().add(0, new Scale(k, k, 0, 0));
        content.getTransforms().add(1, new javafx.scene.transform.Translate(dx, dy));
        return new Group(content);
    }

    private static final String LETTERS = "M404 0V-162H377V-338Q377 -380 357.0 -401.0Q337 -422 293 -422Q271 -422 235.0 -421.0Q199 -420 161.0 -418.0Q123 -416 92 -414V-549Q115 -551 146.0 -553.0Q177 -555 210.0 -556.0Q243 -557 272 -557Q356 -557 413.5 -533.0Q471 -509 501.0 -460.5Q531 -412 531 -336V0ZM229 14Q170 14 125.5 -7.0Q81 -28 56.0 -67.5Q31 -107 31 -162Q31 -222 62.0 -260.5Q93 -299 149.0 -317.5Q205 -336 278 -336H395V-247H277Q235 -247 212.5 -226.5Q190 -206 190 -171Q190 -138 212.5 -117.5Q235 -97 277 -97Q304 -97 325.5 -106.5Q347 -116 361.0 -139.0Q375 -162 377 -203L415 -163Q410 -106 387.5 -67.0Q365 -28 325.5 -7.0Q286 14 229 14Z M964.0 18Q897.0 18 846.0 -10.5Q795.0 -39 766.0 -93.0Q737.0 -147 735.0 -225H754.0V0H627.0V-730H787.0V-359L749.0 -311Q752.0 -394 780.5 -450.5Q809.0 -507 859.0 -535.5Q909.0 -564 973.0 -564Q1029.0 -564 1074.5 -543.5Q1120.0 -523 1152.0 -485.5Q1184.0 -448 1201.5 -397.0Q1219.0 -346 1219.0 -286V-264Q1219.0 -204 1201.5 -153.0Q1184.0 -102 1150.5 -63.5Q1117.0 -25 1070.0 -3.5Q1023.0 18 964.0 18ZM922.0 -116Q963.0 -116 993.5 -136.0Q1024.0 -156 1041.0 -192.5Q1058.0 -229 1058.0 -275Q1058.0 -322 1041.0 -357.0Q1024.0 -392 993.5 -411.5Q963.0 -431 922.0 -431Q886.0 -431 854.0 -414.0Q822.0 -397 802.5 -365.5Q783.0 -334 783.0 -289V-252Q783.0 -209 803.5 -178.5Q824.0 -148 856.0 -132.0Q888.0 -116 922.0 -116Z M1621.0 0V-162H1594.0V-338Q1594.0 -380 1574.0 -401.0Q1554.0 -422 1510.0 -422Q1488.0 -422 1452.0 -421.0Q1416.0 -420 1378.0 -418.0Q1340.0 -416 1309.0 -414V-549Q1332.0 -551 1363.0 -553.0Q1394.0 -555 1427.0 -556.0Q1460.0 -557 1489.0 -557Q1573.0 -557 1630.5 -533.0Q1688.0 -509 1718.0 -460.5Q1748.0 -412 1748.0 -336V0ZM1446.0 14Q1387.0 14 1342.5 -7.0Q1298.0 -28 1273.0 -67.5Q1248.0 -107 1248.0 -162Q1248.0 -222 1279.0 -260.5Q1310.0 -299 1366.0 -317.5Q1422.0 -336 1495.0 -336H1612.0V-247H1494.0Q1452.0 -247 1429.5 -226.5Q1407.0 -206 1407.0 -171Q1407.0 -138 1429.5 -117.5Q1452.0 -97 1494.0 -97Q1521.0 -97 1542.5 -106.5Q1564.0 -116 1578.0 -139.0Q1592.0 -162 1594.0 -203L1632.0 -163Q1627.0 -106 1604.5 -67.0Q1582.0 -28 1542.5 -7.0Q1503.0 14 1446.0 14Z M1844.0 0V-548H1971.0V-313H1962.0Q1962.0 -397 1983.5 -453.0Q2005.0 -509 2049.0 -537.0Q2093.0 -565 2156.0 -565H2163.0Q2259.0 -565 2309.5 -502.5Q2360.0 -440 2360.0 -313V0H2200.0V-322Q2200.0 -366 2174.0 -394.0Q2148.0 -422 2104.0 -422Q2059.0 -422 2031.5 -393.5Q2004.0 -365 2004.0 -319V0Z M2482.0 0V-548H2642.0V0Z M2996.0 19Q2925.0 19 2872.5 -4.5Q2820.0 -28 2785.0 -68.0Q2750.0 -108 2733.0 -158.5Q2716.0 -209 2716.0 -263V-282Q2716.0 -338 2734.0 -389.5Q2752.0 -441 2787.0 -481.0Q2822.0 -521 2874.5 -544.0Q2927.0 -567 2995.0 -567Q3069.0 -567 3126.0 -538.5Q3183.0 -510 3217.0 -459.0Q3251.0 -408 3255.0 -342H3098.0Q3094.0 -379 3068.5 -404.5Q3043.0 -430 2995.0 -430Q2955.0 -430 2928.5 -410.0Q2902.0 -390 2889.0 -355.0Q2876.0 -320 2876.0 -272Q2876.0 -228 2888.0 -192.5Q2900.0 -157 2926.5 -137.5Q2953.0 -118 2996.0 -118Q3028.0 -118 3050.5 -129.5Q3073.0 -141 3086.5 -161.5Q3100.0 -182 3103.0 -209H3259.0Q3256.0 -141 3221.0 -89.5Q3186.0 -38 3128.0 -9.5Q3070.0 19 2996.0 19Z M3588.0 19Q3516.0 19 3460.0 -3.5Q3404.0 -26 3365.5 -65.0Q3327.0 -104 3307.0 -154.5Q3287.0 -205 3287.0 -261V-284Q3287.0 -341 3307.5 -392.5Q3328.0 -444 3367.5 -483.0Q3407.0 -522 3463.0 -544.5Q3519.0 -567 3588.0 -567Q3659.0 -567 3714.5 -544.5Q3770.0 -522 3809.0 -483.0Q3848.0 -444 3869.0 -392.5Q3890.0 -341 3890.0 -284V-261Q3890.0 -205 3870.0 -154.5Q3850.0 -104 3811.5 -65.0Q3773.0 -26 3717.0 -3.5Q3661.0 19 3588.0 19ZM3588.0 -116Q3635.0 -116 3666.0 -136.0Q3697.0 -156 3713.5 -192.0Q3730.0 -228 3730.0 -272Q3730.0 -319 3713.0 -354.5Q3696.0 -390 3664.5 -411.0Q3633.0 -432 3588.0 -432Q3544.0 -432 3512.0 -411.0Q3480.0 -390 3463.5 -354.5Q3447.0 -319 3447.0 -272Q3447.0 -228 3463.0 -192.0Q3479.0 -156 3511.0 -136.0Q3543.0 -116 3588.0 -116Z";
}
