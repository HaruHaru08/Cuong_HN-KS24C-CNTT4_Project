package com.example.du_an_web_doc_truyen_chu.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class FileStorageService {

    @Value("${file.upload.dir:uploads}")
    private String uploadDir;

    private static final long MAX_FILE_SIZE = 2 * 1024 * 1024; // 2MB
    private static final Set<String> ALLOWED_EXTENSIONS = new HashSet<>(
            Arrays.asList("jpg", "jpeg", "png", "webp")
    );
    private static final Set<String> MIME_TYPES = new HashSet<>(
            Arrays.asList("image/jpeg", "image/png", "image/webp")
    );

    public String storeFile(MultipartFile file) throws IOException, IllegalArgumentException {
        return storeFile(file, "avatars");
    }

    public String storeFile(MultipartFile file, String subDir) throws IOException, IllegalArgumentException {
        log.info("Starting file storage process for file: {} in dir: {}", file.getOriginalFilename(), subDir);

        validateFileNotEmpty(file);
        validateFileSize(file);
        validateFileExtension(file);
        validateMimeType(file);

        String filename = generateUniqueFilename(file);
        Path uploadPath = createUploadDirectory(subDir);
        Path filePath = uploadPath.resolve(filename);

        try {
            log.debug("Storing file at path: {}", filePath);
            Files.write(filePath, file.getBytes());
            
            String relativePath = subDir + "/" + filename;
            log.info("File stored successfully: {}", relativePath);
            return relativePath;

        } catch (IOException e) {
            log.error("Failed to store file: {}", filename, e);
            throw new IOException("Không thể lưu tệp hình ảnh. Vui lòng thử lại.");
        }
    }

    public String storeAvatar(MultipartFile file) throws IOException, IllegalArgumentException {
        return storeFile(file, "avatars");
    }

    public String storeCover(MultipartFile file) throws IOException, IllegalArgumentException {
        return storeFile(file, "covers");
    }

    private void validateFileNotEmpty(MultipartFile file) throws IllegalArgumentException {
        if (file == null || file.isEmpty()) {
            log.warn("Empty file upload attempt detected");
            throw new IllegalArgumentException("Vui lòng chọn một tệp hình ảnh để tải lên.");
        }
    }

    private void validateFileSize(MultipartFile file) throws IllegalArgumentException {
        if (file.getSize() > MAX_FILE_SIZE) {
            log.warn("File size exceeds limit: {} bytes (max: {} bytes)", file.getSize(), MAX_FILE_SIZE);
            throw new IllegalArgumentException("Kích thước tệp không được vượt quá 2MB.");
        }
    }

    private void validateFileExtension(MultipartFile file) throws IllegalArgumentException {
        String originalFilename = file.getOriginalFilename();
        if (originalFilename == null || !originalFilename.contains(".")) {
            log.warn("Invalid filename format: {}", originalFilename);
            throw new IllegalArgumentException("Tệp không có phần mở rộng hợp lệ.");
        }

        String extension = originalFilename.substring(originalFilename.lastIndexOf(".") + 1)
                .toLowerCase();

        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            log.warn("Invalid file extension: {}. Allowed: {}", extension, ALLOWED_EXTENSIONS);
            throw new IllegalArgumentException(
                    "Chỉ hỗ trợ các định dạng: JPG, JPEG, PNG, WEBP. Định dạng của bạn: ." + extension);
        }
    }

    private void validateMimeType(MultipartFile file) throws IllegalArgumentException {
        String contentType = file.getContentType();
        if (contentType == null || !MIME_TYPES.contains(contentType.toLowerCase())) {
            log.warn("Invalid MIME type: {}", contentType);
            throw new IllegalArgumentException("Loại tệp không được hỗ trợ. Chỉ hỏi tệp hình ảnh được chấp nhận.");
        }
    }

    private String generateUniqueFilename(MultipartFile file) {
        String originalFilename = file.getOriginalFilename();
        String extension = originalFilename.substring(originalFilename.lastIndexOf("."))
                .toLowerCase();

        String uniqueFilename = UUID.randomUUID() + extension;
        log.debug("Generated unique filename: {}", uniqueFilename);
        return uniqueFilename;
    }

    private Path createUploadDirectory(String subDir) throws IOException {
        Path uploadPath = Paths.get(uploadDir, subDir).toAbsolutePath();

        if (!Files.exists(uploadPath)) {
            try {
                log.info("Creating upload directory: {}", uploadPath);
                Files.createDirectories(uploadPath);
            } catch (IOException e) {
                log.error("Failed to create upload directory: {}", uploadPath, e);
                throw new IOException("Không thể tạo thư mục lưu trữ. Vui lòng kiểm tra quyền truy cập.");
            }
        }

        return uploadPath;
    }

    public void deleteFile(String relativePath) {
        if (relativePath == null || relativePath.isBlank()) {
            log.warn("Cannot delete file with null or empty path");
            return;
        }

        try {
            Path filePath = Paths.get(uploadDir).toAbsolutePath().resolve(relativePath);
            
            if (Files.exists(filePath)) {
                Files.delete(filePath);
                log.info("File deleted successfully: {}", relativePath);
            }
        } catch (IOException e) {
            log.error("Failed to delete file: {}", relativePath, e);
        }
    }
}
