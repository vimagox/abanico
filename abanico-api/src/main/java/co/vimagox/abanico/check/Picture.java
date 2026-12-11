package co.vimagox.abanico.check;

import javafx.scene.image.Image;
import javafx.scene.image.PixelReader;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** A picture of a variant: its pixels, read from a JavaFX image or a PNG, written as a PNG, and compared with another. */
public final class Picture {
    private final int width;
    private final int height;
    private final int[] argb;

    public Picture(int width, int height, int[] argb) {
        if (argb.length != width * height) throw new IllegalArgumentException("Need " + width * height + " pixels, not " + argb.length);
        this.width = width;
        this.height = height;
        this.argb = argb;
    }

    public static Picture of(Image image) {
        int w = (int) image.getWidth(), h = (int) image.getHeight();
        int[] px = new int[w * h];
        PixelReader r = image.getPixelReader();
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) px[y * w + x] = r.getArgb(x, y);
        return new Picture(w, h, px);
    }

    public static Picture read(Path file) throws IOException {
        BufferedImage img = ImageIO.read(file.toFile());
        if (img == null) throw new IOException("Not a picture: " + file);
        int w = img.getWidth(), h = img.getHeight();
        return new Picture(w, h, img.getRGB(0, 0, w, h, null, 0, w));
    }

    /** Writes it as a PNG, making the folders it needs. */
    public void write(Path file) throws IOException {
        if (file.getParent() != null) Files.createDirectories(file.getParent());
        BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        img.setRGB(0, 0, width, height, argb, 0, width);
        if (!ImageIO.write(img, "png", file.toFile())) throw new IOException("No PNG writer");
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    public int argb(int x, int y) {
        return argb[y * width + x];
    }

    /** SHA-256 of its size and pixels (not of a file's bytes, which change with the PNG encoder), in hex. */
    public String sha256() {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            ByteBuffer b = ByteBuffer.allocate(8 + argb.length * 4);
            b.putInt(width).putInt(height);
            for (int p : argb) b.putInt(p);
            StringBuilder hex = new StringBuilder();
            for (byte x : md.digest(b.array())) hex.append(String.format("%02x", x));
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Compares it with [approved]: a pixel differs when a channel differs by more than [tolerance] (0 to 255); the two are the same when they are
     * the same size and at most [maxRatio] of the pixels differ.
     */
    public Comparison compare(Picture approved, int tolerance, double maxRatio) {
        if (approved.width != width || approved.height != height) {
            return new Comparison(false, -1, 1, "size " + width + "×" + height + ", approved " + approved.width + "×" + approved.height);
        }
        int differ = 0;
        for (int i = 0; i < argb.length; i++) if (differs(argb[i], approved.argb[i], tolerance)) differ++;
        double ratio = argb.length == 0 ? 0 : (double) differ / argb.length;
        boolean same = ratio <= maxRatio;
        return new Comparison(same, differ, ratio,
                differ == 0 ? "same pixels" : String.format(java.util.Locale.ROOT, "%d pixels differ (%.3f%%)", differ, ratio * 100));
    }

    /** This picture faded, with the pixels that differ from [other] in pink; for pictures of different sizes, the larger size. */
    public Picture diff(Picture other, int tolerance) {
        int w = Math.max(width, other.width), h = Math.max(height, other.height);
        int[] out = new int[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                boolean inA = x < width && y < height, inB = x < other.width && y < other.height;
                int a = inA ? argb(x, y) : 0, b = inB ? other.argb(x, y) : 0;
                if (!inA || !inB || differs(a, b, tolerance)) {
                    out[y * w + x] = 0xFFF2465B;
                } else {
                    int r = (a >> 16) & 0xFF, g = (a >> 8) & 0xFF, bl = a & 0xFF;
                    int grey = (r * 30 + g * 59 + bl * 11) / 100;
                    int faded = 255 - (255 - grey) / 4;
                    out[y * w + x] = 0xFF000000 | faded << 16 | faded << 8 | faded;
                }
            }
        }
        return new Picture(w, h, out);
    }

    private static boolean differs(int a, int b, int tolerance) {
        for (int shift = 0; shift <= 24; shift += 8) {
            if (Math.abs(((a >> shift) & 0xFF) - ((b >> shift) & 0xFF)) > tolerance) return true;
        }
        return false;
    }

    /** How a picture compares with the approved one. */
    public static final class Comparison {
        private final boolean same;
        private final int differing;
        private final double ratio;
        private final String summary;

        Comparison(boolean same, int differing, double ratio, String summary) {
            this.same = same;
            this.differing = differing;
            this.ratio = ratio;
            this.summary = summary;
        }

        public boolean same() {
            return same;
        }

        /** Pixels that differ; -1 when the sizes differ. */
        public int differing() {
            return differing;
        }

        public double ratio() {
            return ratio;
        }

        public String summary() {
            return summary;
        }

        @Override
        public String toString() {
            return summary;
        }
    }
}
