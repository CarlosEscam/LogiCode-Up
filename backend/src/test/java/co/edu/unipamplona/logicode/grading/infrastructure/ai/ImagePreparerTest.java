package co.edu.unipamplona.logicode.grading.infrastructure.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Random;

import javax.imageio.ImageIO;

import co.edu.unipamplona.logicode.grading.application.GradingProvider;
import org.junit.jupiter.api.Test;

/** Las fotos de celular llegan enderezadas y reducidas; una imagen dañada es un fallo técnico; se nota si el escrito está de lado. */
class ImagePreparerTest {

    @Test
    void rotatesByExifOrientationAndLimitsTheLongestSide() throws IOException {
        byte[] jpeg = withOrientation(jpeg(800, 400), 6);
        assertThat(ImagePreparer.exifOrientation(jpeg)).isEqualTo(6);
        BufferedImage prepared = new ImagePreparer(200).load(jpeg).image();
        assertThat(prepared.getWidth()).isEqualTo(100);
        assertThat(prepared.getHeight()).isEqualTo(200);
    }

    @Test
    void smallImagesKeepTheirSize() throws IOException {
        byte[] png = OllamaGradingAdapterTest.png(120, 80);
        assertThat(ImagePreparer.exifOrientation(png)).isEqualTo(1);
        BufferedImage prepared = new ImagePreparer(1280).load(png).image();
        assertThat(prepared.getWidth()).isEqualTo(120);
        assertThat(prepared.getHeight()).isEqualTo(80);
    }

    @Test
    void damagedImageIsATechnicalFailure() {
        assertThatThrownBy(() -> new ImagePreparer(100).load(new byte[] {1, 2, 3}))
                .isInstanceOf(GradingProvider.GradingFailure.class);
    }

    @Test
    void hugeImagesAreRejectedBeforeOpeningThem() throws IOException {
        // Cabecera PNG de 20.000 × 20.000 píxeles; abrirla ocuparía más de 1 GB.
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        png.write(new byte[] {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A});
        java.nio.ByteBuffer ihdr = java.nio.ByteBuffer.allocate(13).putInt(20_000).putInt(20_000)
                .put((byte) 8).put((byte) 2).put((byte) 0).put((byte) 0).put((byte) 0);
        java.util.zip.CRC32 crc = new java.util.zip.CRC32();
        crc.update("IHDR".getBytes());
        crc.update(ihdr.array());
        png.write(java.nio.ByteBuffer.allocate(4).putInt(13).array());
        png.write("IHDR".getBytes());
        png.write(ihdr.array());
        png.write(java.nio.ByteBuffer.allocate(4).putInt((int) crc.getValue()).array());
        assertThatThrownBy(() -> new ImagePreparer(1280).load(png.toByteArray()))
                .isInstanceOf(GradingProvider.GradingFailure.class)
                .hasMessageContaining("demasiado grande");
    }

    @Test
    void noticesWhenTheWritingRunsTopToBottom() {
        BufferedImage small = ImagePreparer.shrink(notebookPhoto(), 1000);
        assertThat(small.getHeight()).isEqualTo(1000);
        assertThat(ImagePreparer.sideways(small)).isFalse();
        assertThat(ImagePreparer.sideways(ImagePreparer.transform(small, 1000, 1))).isTrue();
        assertThat(ImagePreparer.sideways(ImagePreparer.transform(small, 1000, 2))).isFalse();
        assertThat(ImagePreparer.sideways(ImagePreparer.transform(small, 1000, 3))).isTrue();
    }

    @Test
    void withoutPaperOrInkItIsNotSideways() {
        BufferedImage white = new BufferedImage(1200, 1600, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = white.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, 1200, 1600);
        g.dispose();
        assertThat(ImagePreparer.sideways(ImagePreparer.transform(white, 1000, 1))).isFalse();
        assertThat(ImagePreparer.sideways(new BufferedImage(1000, 750, BufferedImage.TYPE_INT_RGB))).isFalse();
    }

    @Test
    void tellsWhichWayTheWritingIsUpright() {
        BufferedImage small = ImagePreparer.shrink(notebookPhoto(), 1000);
        assertThat(ImagePreparer.upsideDown(small)).isFalse();
        assertThat(ImagePreparer.upsideDown(ImagePreparer.transform(small, 1000, 2))).isTrue();
        assertThat(ImagePreparer.uprightTurns(small)).isZero();
        assertThat(ImagePreparer.uprightTurns(ImagePreparer.transform(small, 1000, 1))).isEqualTo(3);
        assertThat(ImagePreparer.uprightTurns(ImagePreparer.transform(small, 1000, 3))).isEqualTo(1);
    }

    @Test
    void loadStraightensASidewaysPhoto() throws IOException {
        ImagePreparer preparer = new ImagePreparer(1280);
        ImagePreparer.Photo asTaken = preparer.load(jpeg(notebookPhoto()));
        assertThat(asTaken.turned()).isFalse();
        assertThat(upright(asTaken.image())).isTrue();
        for (int turns : new int[] {1, 3}) {
            ImagePreparer.Photo photo = preparer.load(jpeg(ImagePreparer.transform(notebookPhoto(), 4000, turns)));
            assertThat(photo.turned()).isTrue();
            assertThat(photo.image().getHeight()).isEqualTo(1280);
            assertThat(upright(photo.image())).isTrue();
        }
    }

    /** La hoja de {@link #notebookPhoto} empieza al 12,5 % de la altura y, de cabeza, al 15 %: ahí se ve papel. */
    static boolean upright(BufferedImage image) {
        return new Color(image.getRGB(image.getWidth() / 2, (int) (image.getHeight() * 0.1375))).getRed() > 150;
    }

    /** Hoja cuadriculada sobre una mesa verde, con renglones de "palabras" oscuras: una foto de 1800 × 4000. */
    static BufferedImage notebookPhoto() {
        BufferedImage photo = new BufferedImage(1800, 4000, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = photo.createGraphics();
        g.setColor(new Color(60, 140, 40));
        g.fillRect(0, 0, 1800, 4000);
        g.setColor(new Color(235, 238, 245));
        g.fillRect(150, 500, 1500, 2900);
        g.setColor(new Color(215, 218, 228));
        for (int i = 0; i < 2900; i += 40) {
            g.fillRect(150, 500 + i, 1500, 2);
            g.fillRect(150 + Math.min(i, 1498), 500, 2, 2900);
        }
        g.setColor(new Color(50, 50, 70));
        Random random = new Random(7);
        for (int y = 650; y < 3250; y += 90) {
            int x = 250 + random.nextInt(3) * 60;
            int end = 900 + random.nextInt(650);
            while (x < end) {
                int word = 60 + random.nextInt(160);
                g.fillRect(x, y, word, 30);
                x += word + 35;
            }
        }
        g.dispose();
        return photo;
    }

    static byte[] jpeg(BufferedImage image) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "jpg", out);
        return out.toByteArray();
    }

    private static byte[] jpeg(int width, int height) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB), "jpg", out);
        return out.toByteArray();
    }

    /** Inserta un segmento APP1 Exif mínimo (big-endian) con la etiqueta de orientación tras el SOI. */
    private static byte[] withOrientation(byte[] jpeg, int orientation) {
        byte[] tiff = {'M', 'M', 0, 42, 0, 0, 0, 8, 0, 1, 0x01, 0x12, 0, 3, 0, 0, 0, 1, 0, (byte) orientation, 0, 0,
                0, 0, 0, 0, 0, 0};
        byte[] header = {'E', 'x', 'i', 'f', 0, 0};
        int length = 2 + header.length + tiff.length;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(jpeg, 0, 2);
        out.write(0xFF);
        out.write(0xE1);
        out.write(length >> 8);
        out.write(length & 0xFF);
        out.write(header, 0, header.length);
        out.write(tiff, 0, tiff.length);
        out.write(jpeg, 2, jpeg.length - 2);
        return out.toByteArray();
    }
}
