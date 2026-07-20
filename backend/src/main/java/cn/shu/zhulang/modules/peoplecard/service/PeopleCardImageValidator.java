package cn.shu.zhulang.modules.peoplecard.service;

import cn.shu.zhulang.common.exception.BusinessException;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Component
public class PeopleCardImageValidator {

    public static final long MAX_PHOTO_SIZE = 10L * 1024 * 1024;
    private static final long MAX_PIXELS = 40_000_000L;
    private static final int MAX_DIMENSION = 12_000;
    private static final Map<ImageType, Set<String>> ALLOWED_MIME_TYPES = Map.of(
            ImageType.JPEG, Set.of("image/jpeg", "image/jpg"),
            ImageType.PNG, Set.of("image/png"),
            ImageType.GIF, Set.of("image/gif")
    );

    public ValidatedImage validate(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) throw new BusinessException("人物贴照片不能为空");
        if (file.getSize() > MAX_PHOTO_SIZE) throw new BusinessException("人物贴照片不能超过10MB");

        byte[] header;
        try (InputStream input = file.getInputStream()) {
            header = input.readNBytes(16);
        }
        ImageType type = detectType(header);
        if (type == null) throw new BusinessException("仅支持真实的 JPEG、PNG 或 GIF 图片");

        String declaredMime = normalizeMime(file.getContentType());
        if (!ALLOWED_MIME_TYPES.get(type).contains(declaredMime)) {
            throw new BusinessException("图片内容与 Content-Type 不一致");
        }

        String extension = extensionOf(file.getOriginalFilename());
        if (!type.extensions.contains(extension)) {
            throw new BusinessException("图片内容与文件扩展名不一致");
        }

        validateDimensions(file, type);
        return new ValidatedImage(type.canonicalMime, extension);
    }

    private void validateDimensions(MultipartFile file, ImageType expectedType) throws IOException {
        try (InputStream input = file.getInputStream(); ImageInputStream imageInput = ImageIO.createImageInputStream(input)) {
            if (imageInput == null) throw new BusinessException("无法解析图片内容");
            Iterator<ImageReader> readers = ImageIO.getImageReaders(imageInput);
            if (!readers.hasNext()) throw new BusinessException("图片内容损坏或格式不受支持");
            ImageReader reader = readers.next();
            try {
                reader.setInput(imageInput, true, true);
                String format = reader.getFormatName().toUpperCase(Locale.ROOT);
                if (!expectedType.readerFormats.contains(format)) {
                    throw new BusinessException("图片内容格式校验失败");
                }
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width <= 0 || height <= 0 || width > MAX_DIMENSION || height > MAX_DIMENSION
                        || (long) width * height > MAX_PIXELS) {
                    throw new BusinessException("图片尺寸过大，最多支持4000万像素且单边不超过12000像素");
                }
            } finally {
                reader.dispose();
            }
        }
    }

    private ImageType detectType(byte[] bytes) {
        if (bytes.length >= 3 && (bytes[0] & 0xff) == 0xff && (bytes[1] & 0xff) == 0xd8
                && (bytes[2] & 0xff) == 0xff) return ImageType.JPEG;
        if (bytes.length >= 8 && (bytes[0] & 0xff) == 0x89 && bytes[1] == 0x50 && bytes[2] == 0x4e
                && bytes[3] == 0x47 && bytes[4] == 0x0d && bytes[5] == 0x0a
                && bytes[6] == 0x1a && bytes[7] == 0x0a) return ImageType.PNG;
        if (bytes.length >= 6) {
            String signature = new String(bytes, 0, 6, java.nio.charset.StandardCharsets.US_ASCII);
            if ("GIF87a".equals(signature) || "GIF89a".equals(signature)) return ImageType.GIF;
        }
        return null;
    }

    private String normalizeMime(String contentType) {
        if (contentType == null) return "";
        int separator = contentType.indexOf(';');
        String value = separator >= 0 ? contentType.substring(0, separator) : contentType;
        return value.trim().toLowerCase(Locale.ROOT);
    }

    private String extensionOf(String filename) {
        if (filename == null) return "";
        int dot = filename.lastIndexOf('.');
        return dot < 0 ? "" : filename.substring(dot + 1).trim().toLowerCase(Locale.ROOT);
    }

    public record ValidatedImage(String contentType, String extension) {
    }

    private enum ImageType {
        JPEG("image/jpeg", Set.of("jpg", "jpeg"), Set.of("JPEG", "JPG")),
        PNG("image/png", Set.of("png"), Set.of("PNG")),
        GIF("image/gif", Set.of("gif"), Set.of("GIF"));

        private final String canonicalMime;
        private final Set<String> extensions;
        private final Set<String> readerFormats;

        ImageType(String canonicalMime, Set<String> extensions, Set<String> readerFormats) {
            this.canonicalMime = canonicalMime;
            this.extensions = extensions;
            this.readerFormats = readerFormats;
        }
    }
}
