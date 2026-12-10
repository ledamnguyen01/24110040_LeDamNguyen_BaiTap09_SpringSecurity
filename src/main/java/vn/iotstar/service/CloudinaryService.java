package vn.iotstar.service;

import org.springframework.web.multipart.MultipartFile;

public interface CloudinaryService {
    CloudinaryUploadResult upload(MultipartFile file);

    void delete(String publicId);

    void deleteAfterCommit(String publicId);

    void deleteOnRollback(String publicId);
}
