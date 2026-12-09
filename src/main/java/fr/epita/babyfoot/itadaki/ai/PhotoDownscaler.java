package fr.epita.babyfoot.itadaki.ai;

import fr.epita.babyfoot.itadaki.application.PhotoData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

/**
 * Phone photos are several MB; the model does not need that resolution to recognise a dish,
 * and a smaller upload makes each analysis noticeably faster. The stored photo stays untouched.
 */
@Component
public class PhotoDownscaler {

    static final int MAX_SIDE_PIXELS = 1536;

    private static final Logger log = LoggerFactory.getLogger(PhotoDownscaler.class);

    public PhotoData downscale(PhotoData photo) {
        try {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(photo.content()));
            if (image == null || Math.max(image.getWidth(), image.getHeight()) <= MAX_SIDE_PIXELS) {
                return photo;
            }
            return new PhotoData("image/jpeg", toJpeg(resize(image)));
        } catch (IOException e) {
            log.warn("Could not downscale photo, sending it unchanged", e);
            return photo;
        }
    }

    private static BufferedImage resize(BufferedImage image) {
        double scale = (double) MAX_SIDE_PIXELS / Math.max(image.getWidth(), image.getHeight());
        int width = (int) Math.round(image.getWidth() * scale);
        int height = (int) Math.round(image.getHeight() * scale);

        // RGB without alpha because JPEG has no transparency; transparent PNG areas become white.
        BufferedImage resized = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = resized.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            graphics.setColor(Color.WHITE);
            graphics.fillRect(0, 0, width, height);
            graphics.drawImage(image, 0, 0, width, height, null);
        } finally {
            graphics.dispose();
        }
        return resized;
    }

    private static byte[] toJpeg(BufferedImage image) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "jpg", out);
        return out.toByteArray();
    }
}
