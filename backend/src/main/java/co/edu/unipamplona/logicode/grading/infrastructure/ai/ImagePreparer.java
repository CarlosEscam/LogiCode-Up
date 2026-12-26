package co.edu.unipamplona.logicode.grading.infrastructure.ai;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;

import co.edu.unipamplona.logicode.grading.application.GradingProvider;

/**
 * Prepara una foto para el modelo: la endereza según la orientación EXIF del celular, la reduce para que el lado
 * mayor no pase de {@code maxSide} píxeles (en CPU cada píxel cuesta tiempo y memoria) y la envía como JPEG. También
 * endereza el escrito que quedó de lado dentro de la foto, sin EXIF que lo diga (fotos reales R719, R720 y R729 del 1
 * de diciembre: el estudiante escribió con la hoja acostada).
 */
class ImagePreparer {

    private static final float JPEG_QUALITY = 0.9f;
    /**
     * P-08 (pentest 2026-11-11): una foto de 1 MB puede decir 20.000 × 20.000 píxeles y abrirla ocupa más de 1 GB.
     * 50 megapíxeles sobran para cualquier celular (uno de 200 MP envía fotos de 12 a 50 MP).
     */
    static final long MAX_PIXELS = 50_000_000L;
    /**
     * De lado si las líneas de tinta se marcan en columnas mucho más que en filas. Con 0,8, en las fotos reales y
     * sintéticas de las pruebas giradas a los cuatro lados, detectó 68 de 82 hojas de lado y ninguna de las 82 derechas.
     */
    static final double SIDEWAYS_RATIO = 0.8;
    private static final int DETECT_SIDE = 1000;

    private final int maxSide;

    ImagePreparer(int maxSide) {
        this.maxSide = maxSide;
    }

    /**
     * La foto como la verá el modelo: enderezada según EXIF, reducida y, si el escrito venía de lado, girada
     * ({@code turned}). El sentido de ese giro sale de los renglones y puede quedar al revés, sobre todo en diagramas
     * de flujo, que van centrados.
     */
    record Photo(BufferedImage image, boolean turned) {
    }

    Photo load(byte[] original) {
        if (pixels(original) > MAX_PIXELS) {
            throw new GradingProvider.GradingFailure("Una imagen de la entrega es demasiado grande (más de "
                    + MAX_PIXELS / 1_000_000 + " megapíxeles).");
        }
        BufferedImage image;
        try {
            image = ImageIO.read(new ByteArrayInputStream(original));
        } catch (IOException e) {
            image = null;
        }
        if (image == null) {
            throw new GradingProvider.GradingFailure("Una imagen de la entrega no se pudo abrir.");
        }
        int turns = clockwiseTurns(exifOrientation(original));
        BufferedImage small = shrink(image, DETECT_SIDE);
        int fix = uprightTurns(transform(small, longestSide(small), turns));
        return new Photo(transform(image, maxSide, (turns + fix) % 4), fix != 0);
    }

    /** Cuartos de vuelta a la derecha que enderezan el escrito: 0 si no está de lado, 1 o 3 si lo está. */
    static int uprightTurns(BufferedImage small) {
        if (!sideways(small)) {
            return 0;
        }
        return upsideDown(transform(small, longestSide(small), 1)) ? 3 : 1;
    }

    static int longestSide(BufferedImage image) {
        return Math.max(image.getWidth(), image.getHeight());
    }

    /** Ancho × alto leídos de la cabecera, sin abrir la imagen; 0 si no se reconoce (ImageIO.read lo rechazará). */
    private static long pixels(byte[] original) {
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(original))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) {
                return 0;
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(in, true, true);
                return (long) reader.getWidth(0) * reader.getHeight(0);
            } finally {
                reader.dispose();
            }
        } catch (IOException e) {
            return 0;
        }
    }

    /** Reduce la imagen a un lado mayor de {@code side} como mucho y la gira {@code turns} cuartos de vuelta a la derecha. */
    static BufferedImage transform(BufferedImage image, int side, int turns) {
        double scale = Math.min(1.0, (double) side / Math.max(image.getWidth(), image.getHeight()));
        int width = Math.max(1, (int) Math.round(image.getWidth() * scale));
        int height = Math.max(1, (int) Math.round(image.getHeight() * scale));
        boolean quarterTurn = turns % 2 == 1;
        BufferedImage result = new BufferedImage(quarterTurn ? height : width, quarterTurn ? width : height,
                BufferedImage.TYPE_INT_RGB);
        AffineTransform transform = switch (turns) {
            case 1 -> new AffineTransform(0, 1, -1, 0, height, 0);
            case 2 -> new AffineTransform(-1, 0, 0, -1, width, height);
            case 3 -> new AffineTransform(0, -1, 1, 0, 0, width);
            default -> new AffineTransform();
        };
        transform.scale(scale, scale);
        Graphics2D g = result.createGraphics();
        try {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, result.getWidth(), result.getHeight());
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.drawImage(image, transform, null);
        } finally {
            g.dispose();
        }
        return result;
    }

    /** Solo los giros de EXIF (3, 6 y 8), que son los que producen las cámaras de los celulares. */
    private static int clockwiseTurns(int orientation) {
        return switch (orientation) {
            case 6 -> 1;
            case 3 -> 2;
            case 8 -> 3;
            default -> 0;
        };
    }

    /**
     * ¿El escrito corre de arriba abajo? Compara cuánto sube y baja la tinta de una fila a la siguiente con lo mismo
     * por columnas: los renglones escritos marcan las filas. Sin hoja o sin tinta suficiente responde que no. Espera
     * una imagen de unos {@value #DETECT_SIDE} píxeles hecha con {@link #shrink}.
     */
    static boolean sideways(BufferedImage image) {
        Ink ink = ink(image);
        if (ink == null || ink.count() < 200) {
            return false;
        }
        int[] rows = new int[ink.h()];
        int[] cols = new int[ink.w()];
        for (int y = 0; y < ink.h(); y++) {
            for (int x = 0; x < ink.w(); x++) {
                if (ink.at(x, y)) {
                    rows[y]++;
                    cols[x]++;
                }
            }
        }
        return modulation(rows) < SIDEWAYS_RATIO * modulation(cols);
    }

    /**
     * ¿El escrito está de cabeza? Derecho, los renglones empiezan casi en la misma columna y terminan donde caen; de
     * cabeza es al revés. Es una pista, no una certeza: con las 21 fotos reales de cuadernos acertó en 17 (falla en
     * diagramas de flujo, que van centrados). Con menos de tres renglones responde que no.
     */
    static boolean upsideDown(BufferedImage image) {
        Ink ink = ink(image);
        if (ink == null) {
            return false;
        }
        int[] rows = new int[ink.h()];
        for (int y = 0; y < ink.h(); y++) {
            for (int x = 0; x < ink.w(); x++) {
                rows[y] += ink.at(x, y) ? 1 : 0;
            }
        }
        double[] profile = smooth(rows);
        double peak = Arrays.stream(profile).max().orElse(0);
        double threshold = Math.max(peak * 0.08, 2);
        List<Integer> starts = new ArrayList<>();
        List<Integer> ends = new ArrayList<>();
        int top = -1;
        for (int y = 0; y <= ink.h(); y++) {
            boolean line = y < ink.h() && profile[y] > threshold;
            if (line && top < 0) {
                top = y;
            } else if (!line && top >= 0) {
                if (y - top >= 4) {
                    lineEnds(ink, top, y, starts, ends);
                }
                top = -1;
            }
        }
        return starts.size() >= 3 && variance(starts) > variance(ends);
    }

    /** Primera y última columna con tinta del renglón {@code [top, bottom)}, si tiene tinta en el 5 % del ancho. */
    private static void lineEnds(Ink ink, int top, int bottom, List<Integer> starts, List<Integer> ends) {
        int first = -1;
        int last = -1;
        int columns = 0;
        for (int x = 0; x < ink.w(); x++) {
            for (int y = top; y < bottom; y++) {
                if (ink.at(x, y)) {
                    first = first < 0 ? x : first;
                    last = x;
                    columns++;
                    break;
                }
            }
        }
        if (columns >= ink.w() * 0.05) {
            starts.add(first);
            ends.add(last);
        }
    }

    private static double variance(List<Integer> values) {
        double mean = values.stream().mapToInt(Integer::intValue).average().orElse(0);
        return values.stream().mapToDouble(v -> (v - mean) * (v - mean)).sum() / values.size();
    }

    /** Tinta de la hoja, recortada a la hoja: {@code w × h} píxeles, fila por fila. */
    private record Ink(boolean[] mask, int w, int h, int count) {
        boolean at(int x, int y) {
            return mask[y * w + x];
        }
    }

    /**
     * Toma la hoja (lo claro y sin color, no la mesa) y marca la tinta: lo que es más oscuro que el papel de
     * alrededor. La cuadrícula del cuaderno es más clara y no cuenta. {@code null} si no hay hoja.
     */
    private static Ink ink(BufferedImage image) {
        int w = image.getWidth();
        int h = image.getHeight();
        int[] gray = new int[w * h];
        boolean[] paper = new boolean[w * h];
        int[] paperRows = new int[h];
        int[] paperCols = new int[w];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int rgb = image.getRGB(x, y);
                int r = (rgb >> 16) & 0xFF;
                int g = (rgb >> 8) & 0xFF;
                int b = rgb & 0xFF;
                int max = Math.max(r, Math.max(g, b));
                int min = Math.min(r, Math.min(g, b));
                int i = y * w + x;
                gray[i] = (r * 299 + g * 587 + b * 114) / 1000;
                paper[i] = max > 110 && (max - min) < 0.22 * (max + 1);
                if (paper[i]) {
                    paperRows[y]++;
                    paperCols[x]++;
                }
            }
        }
        int[] rows = span(paperRows, w);
        int[] cols = span(paperCols, h);
        if (rows == null || cols == null) {
            return null;
        }
        int[] background = boxBlur(gray, w, h, Math.max(1, (int) Math.round(Math.max(w, h) / 64.0)));
        int iw = cols[1] - cols[0];
        int ih = rows[1] - rows[0];
        boolean[] mask = new boolean[iw * ih];
        int count = 0;
        for (int y = rows[0]; y < rows[1]; y++) {
            for (int x = cols[0]; x < cols[1]; x++) {
                int i = y * w + x;
                if (paper[i] && background[i] - gray[i] > 30) {
                    mask[(y - rows[0]) * iw + x - cols[0]] = true;
                    count++;
                }
            }
        }
        return new Ink(mask, iw, ih, count);
    }

    /**
     * Reduce promediando bloques de f × f píxeles, con f entero para que el lado mayor quede en {@code side} o un poco
     * más. drawImage, al reducir tanto, salta píxeles: oscurece la cuadrícula del cuaderno y la confunde con tinta.
     */
    static BufferedImage shrink(BufferedImage image, int side) {
        int f = Math.max(image.getWidth(), image.getHeight()) / side;
        if (f < 2) {
            return image;
        }
        int w = image.getWidth() / f;
        int h = image.getHeight() / f;
        BufferedImage result = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        int[] band = new int[w * f * f];
        for (int y = 0; y < h; y++) {
            image.getRGB(0, y * f, w * f, f, band, 0, w * f);
            for (int x = 0; x < w; x++) {
                int r = 0;
                int g = 0;
                int b = 0;
                for (int dy = 0; dy < f; dy++) {
                    for (int dx = 0; dx < f; dx++) {
                        int rgb = band[dy * w * f + x * f + dx];
                        r += (rgb >> 16) & 0xFF;
                        g += (rgb >> 8) & 0xFF;
                        b += rgb & 0xFF;
                    }
                }
                int n = f * f;
                result.setRGB(x, y, (r / n) << 16 | (g / n) << 8 | b / n);
            }
        }
        return result;
    }

    /** Primera y última línea (sin incluir) donde más de la mitad es papel, con 4 % de margen hacia dentro. */
    private static int[] span(int[] paperCount, int length) {
        int first = -1;
        int last = -1;
        for (int i = 0; i < paperCount.length; i++) {
            if (paperCount[i] * 2 > length) {
                first = first < 0 ? i : first;
                last = i;
            }
        }
        if (first < 0 || last - first < 50) {
            return null;
        }
        int margin = (last - first) / 25;
        return new int[] {first + margin, last - margin};
    }

    /** Variación media entre líneas vecinas del perfil suavizado, relativa a su media. */
    private static double modulation(int[] profile) {
        int n = profile.length;
        double[] smooth = smooth(profile);
        double sum = Arrays.stream(smooth).sum();
        double change = 0;
        for (int i = 1; i < n; i++) {
            change += Math.abs(smooth[i] - smooth[i - 1]);
        }
        return sum == 0 || n < 2 ? 0 : (change / (n - 1)) / (sum / n);
    }

    /** Media de cada línea con sus dos vecinas (fuera del borde cuenta 0). */
    private static double[] smooth(int[] profile) {
        int n = profile.length;
        double[] smooth = new double[n];
        for (int i = 0; i < n; i++) {
            smooth[i] = (profile[i] + (i > 0 ? profile[i - 1] : 0) + (i + 1 < n ? profile[i + 1] : 0)) / 3.0;
        }
        return smooth;
    }

    /** Promedio en una ventana de (2r+1) × (2r+1), repitiendo el borde. */
    private static int[] boxBlur(int[] values, int w, int h, int r) {
        int[] horizontal = new int[w * h];
        for (int y = 0; y < h; y++) {
            long sum = 0;
            for (int k = -r; k <= r; k++) {
                sum += values[y * w + Math.clamp(k, 0, w - 1)];
            }
            for (int x = 0; x < w; x++) {
                horizontal[y * w + x] = (int) (sum / (2 * r + 1));
                sum += values[y * w + Math.min(x + r + 1, w - 1)] - values[y * w + Math.max(x - r, 0)];
            }
        }
        int[] result = new int[w * h];
        for (int x = 0; x < w; x++) {
            long sum = 0;
            for (int k = -r; k <= r; k++) {
                sum += horizontal[Math.clamp(k, 0, h - 1) * w + x];
            }
            for (int y = 0; y < h; y++) {
                result[y * w + x] = (int) (sum / (2 * r + 1));
                sum += horizontal[Math.min(y + r + 1, h - 1) * w + x] - horizontal[Math.max(y - r, 0) * w + x];
            }
        }
        return result;
    }

    static byte[] toJpeg(BufferedImage image) {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ImageOutputStream stream = ImageIO.createImageOutputStream(out)) {
            writer.setOutput(stream);
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(JPEG_QUALITY);
            writer.write(null, new IIOImage(image, null, null), param);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            writer.dispose();
        }
        return out.toByteArray();
    }

    /** Orientación EXIF (1 a 8) de un JPEG; 1 si no tiene. Los reflejos (2, 4, 5 y 7) se dejan como vienen. */
    static int exifOrientation(byte[] data) {
        if (data.length < 4 || (data[0] & 0xFF) != 0xFF || (data[1] & 0xFF) != 0xD8) {
            return 1;
        }
        int i = 2;
        while (i + 4 <= data.length && (data[i] & 0xFF) == 0xFF) {
            int marker = data[i + 1] & 0xFF;
            int length = u16(data, i + 2, true);
            if (marker == 0xDA || length < 2) {
                return 1;
            }
            int start = i + 4;
            if (marker == 0xE1 && start + 14 <= data.length && data[start] == 'E' && data[start + 1] == 'x'
                    && data[start + 2] == 'i' && data[start + 3] == 'f') {
                return orientationFromTiff(data, start + 6, Math.min(data.length, i + 2 + length));
            }
            i += 2 + length;
        }
        return 1;
    }

    private static int orientationFromTiff(byte[] data, int tiff, int end) {
        boolean bigEndian = data[tiff] == 'M';
        int ifd = tiff + (int) u32(data, tiff + 4, bigEndian);
        if (ifd + 2 > end) {
            return 1;
        }
        int entries = u16(data, ifd, bigEndian);
        for (int e = 0; e < entries; e++) {
            int entry = ifd + 2 + e * 12;
            if (entry + 12 > end) {
                return 1;
            }
            if (u16(data, entry, bigEndian) == 0x0112) {
                int value = u16(data, entry + 8, bigEndian);
                return value >= 1 && value <= 8 ? value : 1;
            }
        }
        return 1;
    }

    private static int u16(byte[] data, int at, boolean bigEndian) {
        int a = data[at] & 0xFF;
        int b = data[at + 1] & 0xFF;
        return bigEndian ? (a << 8) | b : (b << 8) | a;
    }

    private static long u32(byte[] data, int at, boolean bigEndian) {
        long high = u16(data, at, bigEndian);
        long low = u16(data, at + 2, bigEndian);
        return bigEndian ? (high << 16) | low : (low << 16) | high;
    }
}
