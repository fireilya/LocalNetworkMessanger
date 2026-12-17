package ru.PerminovIlya.LocalNetworkMessanger.services;

import jakarta.annotation.PostConstruct;
import net.coobird.thumbnailator.Thumbnails;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import ru.PerminovIlya.LocalNetworkMessanger.entities.enums.AttachmentType;
import ru.PerminovIlya.LocalNetworkMessanger.exceptions.ResourceNotFoundException;
import ru.PerminovIlya.LocalNetworkMessanger.infrastructure.StorageProperties;
import ru.PerminovIlya.LocalNetworkMessanger.infrastructure.StoredFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.InvalidParameterException;
import java.util.UUID;

@Service
public class FileStorageService {
    private static final long MAX_FILE_SIZE_BYTES = 10L * 1024 * 1024;
    private static final int THUMBNAIL_SIZE = 320;
    private static final String FILES_DIR = "files";
    private static final String THUMBNAILS_DIR = "thumbnails";

    private final Path rootDir;

    public FileStorageService(StorageProperties properties) {
        this.rootDir = Path.of(properties.rootDir()).toAbsolutePath().normalize();
    }

    @PostConstruct
    public void init() {
        try {
            Files.createDirectories(rootDir.resolve(FILES_DIR));
            Files.createDirectories(rootDir.resolve(THUMBNAILS_DIR));
        } catch (IOException ex) {
            throw new UncheckedIOException("Failed to initialize file storage", ex);
        }
    }

    public StoredFile store(MultipartFile file) {
        if (file.isEmpty())
            throw new InvalidParameterException("Attachment must not be empty");
        if (file.getSize() > MAX_FILE_SIZE_BYTES)
            throw new InvalidParameterException("File exceeds the 10 MB limit");

        var originalName = sanitizeName(file.getOriginalFilename());
        var contentType = file.getContentType() == null || file.getContentType().isBlank()
                ? "application/octet-stream"
                : file.getContentType();
        var type = detectType(contentType);
        var storedName = UUID.randomUUID() + extractExtension(originalName);
        var relativePath = FILES_DIR + "/" + storedName;
        var target = rootDir.resolve(relativePath);

        try {
            file.transferTo(target);
        } catch (IOException ex) {
            throw new UncheckedIOException("Failed to store file " + originalName, ex);
        }

        String thumbnailPath = null;
        if (type == AttachmentType.PHOTO) {
            var thumbnailRelativePath = THUMBNAILS_DIR + "/" + storedName + ".jpg";
            try {
                Thumbnails.of(target.toFile())
                        .size(THUMBNAIL_SIZE, THUMBNAIL_SIZE)
                        .outputFormat("jpg")
                        .toFile(rootDir.resolve(thumbnailRelativePath).toFile());
                thumbnailPath = thumbnailRelativePath;
            } catch (IOException ex) {
                thumbnailPath = null;
            }
        }

        return new StoredFile(relativePath, thumbnailPath, contentType, file.getSize(), originalName, type);
    }

    public Resource load(String relativePath) {
        var resolved = rootDir.resolve(relativePath).normalize();
        if (!resolved.startsWith(rootDir))
            throw new InvalidParameterException("Invalid file path");
        if (!Files.exists(resolved))
            throw new ResourceNotFoundException("File not found on server");
        return new FileSystemResource(resolved);
    }

    public void delete(String relativePath) {
        var resolved = rootDir.resolve(relativePath).normalize();
        if (!resolved.startsWith(rootDir))
            return;
        try {
            Files.deleteIfExists(resolved);
        } catch (IOException ignored) {
        }
    }

    public String contentTypeOf(String relativePath) {
        var resolved = rootDir.resolve(relativePath).normalize();
        try {
            var probed = Files.probeContentType(resolved);
            return probed == null ? "application/octet-stream" : probed;
        } catch (IOException ex) {
            return "application/octet-stream";
        }
    }

    private String sanitizeName(String originalName) {
        if (originalName == null || originalName.isBlank())
            return "file";
        return Path.of(originalName).getFileName().toString();
    }

    private String extractExtension(String name) {
        var dotIndex = name.lastIndexOf('.');
        if (dotIndex <= 0 || dotIndex == name.length() - 1)
            return "";
        var extension = name.substring(dotIndex + 1);
        return extension.matches("[A-Za-z0-9]{1,10}") ? "." + extension.toLowerCase() : "";
    }

    private AttachmentType detectType(String contentType) {
        if (contentType.startsWith("image/"))
            return AttachmentType.PHOTO;
        if (contentType.startsWith("video/"))
            return AttachmentType.VIDEO;
        if (contentType.startsWith("audio/"))
            return AttachmentType.AUDIO;
        return AttachmentType.FILE;
    }
}