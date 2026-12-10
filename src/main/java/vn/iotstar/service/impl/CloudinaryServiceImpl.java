package vn.iotstar.service.impl;

import com.cloudinary.Cloudinary;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import vn.iotstar.service.CloudinaryService;
import vn.iotstar.service.CloudinaryUploadResult;

import javax.imageio.ImageIO;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
public class CloudinaryServiceImpl implements CloudinaryService {
    private static final String LOCAL_PREFIX = "local:";
    private static final Set<String> ALLOWED_EXT = Set.of("jpg", "jpeg", "png", "gif", "webp");

    private final Cloudinary cloudinary;
    private final boolean cloudinaryConfigured;
    private final Path uploadDir;

    public CloudinaryServiceImpl(Cloudinary cloudinary,
                                 @Value("${cloudinary.cloud-name:}") String cloudName,
                                 @Value("${cloudinary.api-key:}") String apiKey,
                                 @Value("${cloudinary.api-secret:}") String apiSecret,
                                 @Value("${storage.upload-dir:uploads}") String uploadDir) {
        this.cloudinary = cloudinary;
        this.cloudinaryConfigured = cloudName != null && !cloudName.isBlank()
                && apiKey != null && !apiKey.isBlank()
                && apiSecret != null && !apiSecret.isBlank();
        this.uploadDir = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    @Override
    public CloudinaryUploadResult upload(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Chưa chọn ảnh");
        }

        String contentType = file.getContentType();
        if (contentType == null || !contentType.toLowerCase(Locale.ROOT).startsWith("image/")) {
            throw new IllegalArgumentException("Chỉ cho phép tải lên tập tin hình ảnh");
        }

        String ext = extractAllowedExtension(file.getOriginalFilename(), contentType);
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new IllegalStateException("Không đọc được dữ liệu ảnh", e);
        }

        if (!isValidImageBytes(bytes, ext)) {
            throw new IllegalArgumentException("Nội dung tập tin không phải hình ảnh hợp lệ");
        }

        if (cloudinaryConfigured) {
            try {
                Map<?, ?> result = cloudinary.uploader().upload(bytes, Map.of("folder", "shop/products"));
                return new CloudinaryUploadResult(
                        String.valueOf(result.get("secure_url")),
                        String.valueOf(result.get("public_id"))
                );
            } catch (Exception e) {
                throw new IllegalStateException("Upload ảnh lên Cloudinary thất bại", e);
            }
        }

        try {
            Files.createDirectories(uploadDir);
            String filename = "p" + UUID.randomUUID().toString().replace("-", "") + "." + ext;
            Path target = uploadDir.resolve(filename).normalize();
            if (!target.startsWith(uploadDir)) {
                throw new IllegalArgumentException("Đường dẫn lưu tệp không hợp lệ");
            }
            Files.write(target, bytes);
            return new CloudinaryUploadResult("/uploads/" + filename, LOCAL_PREFIX + filename);
        } catch (IOException e) {
            throw new IllegalStateException("Lưu ảnh cục bộ thất bại", e);
        }
    }

    @Override
    public void delete(String publicId) {
        if (publicId == null || publicId.isBlank()) {
            return;
        }
        if (publicId.startsWith(LOCAL_PREFIX)) {
            String filename = publicId.substring(LOCAL_PREFIX.length());
            if (filename.isBlank() || filename.contains("..") || filename.contains("/") || filename.contains("\\") || ".".equals(filename)) {
                return;
            }
            try {
                Path target = uploadDir.resolve(filename).normalize();
                if (target.startsWith(uploadDir)) {
                    Files.deleteIfExists(target);
                }
            } catch (IOException e) {
                log.warn("Không xóa được file cục bộ {}: {}", filename, e.getMessage());
            }
            return;
        }

        if (!cloudinaryConfigured) {
            return;
        }
        try {
            cloudinary.uploader().destroy(publicId, Map.of("resource_type", "image"));
        } catch (Exception e) {
            log.warn("Không xóa được ảnh Cloudinary {}: {}", publicId, e.getMessage());
        }
    }

    @Override
    public void deleteAfterCommit(String publicId) {
        if (publicId == null || publicId.isBlank()) {
            return;
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    delete(publicId);
                }
            });
        } else {
            delete(publicId);
        }
    }

    @Override
    public void deleteOnRollback(String publicId) {
        if (publicId == null || publicId.isBlank()) {
            return;
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status == STATUS_ROLLED_BACK) {
                        delete(publicId);
                    }
                }
            });
        }
    }

    private String extractAllowedExtension(String originalName, String contentType) {
        if (originalName != null && !originalName.isBlank()) {
            int dot = originalName.lastIndexOf('.');
            if (dot >= 0 && dot < originalName.length() - 1) {
                String ext = originalName.substring(dot + 1).toLowerCase(Locale.ROOT);
                if (!ALLOWED_EXT.contains(ext)) {
                    throw new IllegalArgumentException("Đuôi tập tin không được hỗ trợ (chỉ nhận JPG, PNG, GIF, WEBP)");
                }
                return ext;
            }
        }
        String ct = contentType.toLowerCase(Locale.ROOT);
        if (ct.contains("png")) return "png";
        if (ct.contains("gif")) return "gif";
        if (ct.contains("webp")) return "webp";
        if (ct.contains("jpeg") || ct.contains("jpg")) return "jpg";
        throw new IllegalArgumentException("Định dạng ảnh không được hỗ trợ (chỉ nhận JPG, PNG, GIF, WEBP)");
    }

    private boolean isValidImageBytes(byte[] bytes, String ext) {
        if ("webp".equals(ext)) {
            return bytes.length >= 12
                    && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                    && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P';
        }
        try {
            return ImageIO.read(new ByteArrayInputStream(bytes)) != null;
        } catch (IOException e) {
            return false;
        }
    }
}
