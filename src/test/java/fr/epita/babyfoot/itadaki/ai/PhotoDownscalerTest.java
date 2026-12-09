package fr.epita.babyfoot.itadaki.ai;

import fr.epita.babyfoot.itadaki.application.PhotoData;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

class PhotoDownscalerTest {

    private final PhotoDownscaler downscaler = new PhotoDownscaler();

    @Test
    void shrinksLargePhotoToMaxSideAsJpegKeepingAspectRatio() throws IOException {
        PhotoData large = png(3000, 2000);

        PhotoData sent = downscaler.downscale(large);

        BufferedImage image = ImageIO.read(new ByteArrayInputStream(sent.content()));
        assertThat(sent.contentType()).isEqualTo("image/jpeg");
        assertThat(image.getWidth()).isEqualTo(PhotoDownscaler.MAX_SIDE_PIXELS);
        assertThat(image.getHeight()).isEqualTo(1024);
    }

    @Test
    void leavesSmallPhotoUntouched() throws IOException {
        PhotoData small = png(800, 600);

        assertThat(downscaler.downscale(small)).isSameAs(small);
    }

    @Test
    void sendsUnreadableBytesUnchanged() {
        PhotoData garbage = new PhotoData("image/jpeg", new byte[]{1, 2, 3});

        assertThat(downscaler.downscale(garbage)).isSameAs(garbage);
    }

    private static PhotoData png(int width, int height) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB), "png", out);
        return new PhotoData("image/png", out.toByteArray());
    }
}
