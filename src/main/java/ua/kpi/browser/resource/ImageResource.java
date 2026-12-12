package ua.kpi.browser.resource;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;

/** Зображення. Після завантаження декодується, якщо формат підтримує платформа Java. */
public class ImageResource extends Resource {

    private BufferedImage image;

    public ImageResource(ResourceReference reference) {
        super(reference);
    }

    @Override
    public ResourceType getType() {
        return ResourceType.IMAGE;
    }

    @Override
    protected void onLoaded() {
        try {
            image = ImageIO.read(new ByteArrayInputStream(getData()));
        } catch (Exception e) {
            image = null; // SVG, WebP тощо: байти є, але попереднього перегляду не буде
        }
    }

    /** @return декодоване зображення або null, якщо формат не підтримується */
    public BufferedImage getImage() {
        return image;
    }

    public String dimensions() {
        return image == null ? "—" : image.getWidth() + "×" + image.getHeight();
    }
}
