package com.veritextguard.service;

import com.veritextguard.config.StorageProperties;
import com.veritextguard.exception.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.FileVisitOption;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Stores uploaded binaries outside web-accessible static directories under UUID keys.
 */
@Service
public class LocalFileStorageService implements FileStorageService {

    private static final Logger log = LoggerFactory.getLogger(LocalFileStorageService.class);
    private static final DateTimeFormatter YEAR_MONTH_FORMAT = DateTimeFormatter.ofPattern("yyyy/MM")
            .withZone(ZoneOffset.UTC);

    private final Path rootPath;

    public LocalFileStorageService(StorageProperties storageProperties) {
        this.rootPath = Path.of(storageProperties.rootDir()).toAbsolutePath().normalize();
    }

    @Override
    public String store(UUID documentId, String extension, byte[] content, Instant uploadedAt) {
        String dateBucket = YEAR_MONTH_FORMAT.format(uploadedAt != null ? uploadedAt : Instant.now());
        String relativeKey = "uploads/" + dateBucket + "/" + documentId + "." + extension;
        Path target = resolveSafe(relativeKey);
        try {
            Files.createDirectories(target.getParent());
            Files.write(target, content, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
            return relativeKey;
        } catch (IOException ex) {
            throw new ApiException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "ERR_STORAGE_FAILURE",
                    "Unable to store the uploaded document safely."
            );
        }
    }

    @Override
    public boolean deleteIfExists(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            return false;
        }
        try {
            Path target = resolveSafe(storageKey);
            return Files.deleteIfExists(target);
        } catch (IOException | IllegalArgumentException ex) {
            log.warn("Unable to delete stored file key={}", storageKey, ex);
            return false;
        }
    }

    @Override
    public boolean exists(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            return false;
        }
        try {
            return Files.exists(resolveSafe(storageKey));
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    @Override
    public List<StoredFileInfo> listStoredUploadFiles() {
        Path uploadsDir = rootPath.resolve("uploads").normalize();
        if (!Files.isDirectory(uploadsDir, LinkOption.NOFOLLOW_LINKS) || Files.isSymbolicLink(uploadsDir)) {
            return List.of();
        }
        List<StoredFileInfo> results = new ArrayList<>();
        try {
            Files.walkFileTree(uploadsDir, EnumSet.noneOf(FileVisitOption.class), 8, new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                    if (Files.isSymbolicLink(dir) || attrs.isSymbolicLink()) {
                        return FileVisitResult.SKIP_SUBTREE;
                    }
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                    if (attrs.isSymbolicLink() || Files.isSymbolicLink(file) || !attrs.isRegularFile()) {
                        return FileVisitResult.CONTINUE;
                    }
                    Path normalized = file.toAbsolutePath().normalize();
                    if (!normalized.startsWith(uploadsDir)) {
                        return FileVisitResult.CONTINUE;
                    }
                    String relativeKey = rootPath.relativize(normalized).toString().replace('\\', '/');
                    results.add(new StoredFileInfo(relativeKey, attrs.lastModifiedTime().toInstant()));
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFileFailed(Path file, IOException exc) {
                    log.warn("Unable to inspect stored upload entry {}", file, exc);
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException ex) {
            log.warn("Failed walking managed uploads directory", ex);
        }
        return results;
    }

    @Override
    public int purgeExpiredStagingFiles(Duration ttl) {
        Path stagingDir = rootPath.resolve("staging").normalize();
        if (!Files.isDirectory(stagingDir)) {
            return 0;
        }
        Instant cutoff = Instant.now().minus(ttl);
        int deletedCount = 0;
        try (Stream<Path> files = Files.walk(stagingDir)) {
            for (Path path : files.filter(Files::isRegularFile).toList()) {
                if (Files.getLastModifiedTime(path).toInstant().isBefore(cutoff)) {
                    if (Files.deleteIfExists(path)) {
                        deletedCount++;
                    }
                }
            }
        } catch (IOException ex) {
            log.warn("Failed during staging file cleanup", ex);
        }
        return deletedCount;
    }

    private Path resolveSafe(String relativeKey) {
        Path resolved = rootPath.resolve(relativeKey).normalize();
        if (!resolved.startsWith(rootPath)) {
            throw new IllegalArgumentException("Resolved storage path escapes configured root directory.");
        }
        return resolved;
    }
}
