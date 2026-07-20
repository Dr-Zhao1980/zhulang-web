package cn.shu.zhulang.modules.peoplecard.service;

import cn.shu.zhulang.common.exception.BusinessException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PeopleCardImageValidatorTest {

    private final PeopleCardImageValidator validator = new PeopleCardImageValidator();

    @Test
    void acceptsARealPngAndReportsCanonicalType() throws Exception {
        BufferedImage image = new BufferedImage(4, 3, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ImageIO.write(image, "png", bytes);
        MockMultipartFile file = new MockMultipartFile(
                "photo", "wave.png", "image/png", bytes.toByteArray());

        PeopleCardImageValidator.ValidatedImage result = validator.validate(file);

        assertEquals("image/png", result.contentType());
        assertEquals("png", result.extension());
    }

    @Test
    void rejectsSpoofedImageEvenWhenNameAndContentTypeLookValid() {
        MockMultipartFile file = new MockMultipartFile(
                "photo", "wave.png", "image/png", "not an image".getBytes());

        assertThrows(BusinessException.class, () -> validator.validate(file));
    }

    @Test
    void rejectsExtensionThatDoesNotMatchTheImageContent() throws Exception {
        BufferedImage image = new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ImageIO.write(image, "png", bytes);
        MockMultipartFile file = new MockMultipartFile(
                "photo", "wave.jpg", "image/png", bytes.toByteArray());

        assertThrows(BusinessException.class, () -> validator.validate(file));
    }
}
