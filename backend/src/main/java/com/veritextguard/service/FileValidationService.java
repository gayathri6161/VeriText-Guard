package com.veritextguard.service;

import com.veritextguard.config.AnalysisProperties;
import com.veritextguard.config.RuntimeConfigService;
import com.veritextguard.config.StorageProperties;
import com.veritextguard.config.UploadProperties;
import com.veritextguard.exception.ApiException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Enforces DAT-VAL-001 upload validation rules: filename safety, size limits,
 * allowed extensions (.txt, .pdf, .docx), magic-byte signatures, and SHA-256 hashing.
 */
@Service
public class FileValidationService {

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("txt", "pdf", "docx");
    private static final Set<String> WINDOWS_RESERVED_BASENAMES = Set.of(
            "CON", "PRN", "AUX", "NUL",
            "COM1", "COM2", "COM3", "COM4", "COM5", "COM6", "COM7", "COM8", "COM9",
            "LPT1", "LPT2", "LPT3", "LPT4", "LPT5", "LPT6", "LPT7", "LPT8", "LPT9"
    );
    private static final String MIME_TXT = "text/plain";
    private static final String MIME_PDF = "application/pdf";
    private static final String MIME_DOCX = "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
    private static final int MAX_ZIP_INSPECTION_ENTRIES = 1000;

    private final UploadProperties uploadProperties;
    private final RuntimeConfigService runtimeConfigService;

    public FileValidationService(UploadProperties uploadProperties) {
        this(
                uploadProperties,
                RuntimeConfigService.fromProperties(
                        uploadProperties,
                        new AnalysisProperties(50, 50_000, 15, null, null, null),
                        new StorageProperties(null, 60, 60, 3_600_000L)
                )
        );
    }

    @Autowired
    public FileValidationService(UploadProperties uploadProperties, RuntimeConfigService runtimeConfigService) {
        this.uploadProperties = uploadProperties;
        this.runtimeConfigService = runtimeConfigService;
    }

    public ValidatedUpload validate(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "ERR_EMPTY_FILE",
                    "The uploaded file is empty and contains no readable content."
            );
        }

        String originalFilename = validateFilename(file.getOriginalFilename());

        byte[] content;
        try {
            content = file.getBytes();
        } catch (IOException ex) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "ERR_MALFORMED_REQUEST",
                    "Unable to read uploaded file payload."
            );
        }

        if (content.length == 0) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "ERR_EMPTY_FILE",
                    "The uploaded file is empty and contains no readable content."
            );
        }

        long configuredMaxBytes = runtimeConfigService.getSnapshot().maxUploadBytes();
        if (content.length > configuredMaxBytes) {
            throw new ApiException(
                    HttpStatus.PAYLOAD_TOO_LARGE,
                    "ERR_FILE_TOO_LARGE",
                    "File exceeds the maximum allowed upload size of " + configuredMaxBytes + " bytes.",
                    Map.of("maxAllowedBytes", configuredMaxBytes)
            );
        }

        String extension = extractAndValidateExtension(originalFilename);
        String detectedMimeType = validateMagicSignature(extension, content);
        String sha256 = computeSha256Hex(content);

        return new ValidatedUpload(originalFilename, extension, detectedMimeType, content.length, sha256, content);
    }

    private String validateFilename(String rawFilename) {
        if (rawFilename == null || rawFilename.isBlank()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "ERR_INVALID_FILENAME",
                    "Original filename is required."
            );
        }
        String trimmed = rawFilename.trim();
        if (trimmed.length() > uploadProperties.maxFilenameLength()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "ERR_INVALID_FILENAME",
                    "Filename exceeds maximum allowed length of " + uploadProperties.maxFilenameLength() + " characters."
            );
        }
        if (trimmed.contains("..") || trimmed.contains("/") || trimmed.contains("\\") || trimmed.indexOf('\0') >= 0) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "ERR_INVALID_FILENAME",
                    "Filename contains forbidden path traversal or separator characters."
            );
        }
        for (int i = 0; i < trimmed.length(); i++) {
            char ch = trimmed.charAt(i);
            if (ch < 0x20 || ch == 0x7F || "<>:\"|?*".indexOf(ch) >= 0) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "ERR_INVALID_FILENAME",
                        "Filename contains invalid control or reserved characters."
                );
            }
        }
        int dotIndex = trimmed.lastIndexOf('.');
        String baseName = (dotIndex > 0 ? trimmed.substring(0, dotIndex) : trimmed).toUpperCase(Locale.ROOT);
        if (WINDOWS_RESERVED_BASENAMES.contains(baseName)) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "ERR_INVALID_FILENAME",
                    "Filename uses a reserved operating-system identifier."
            );
        }
        return trimmed;
    }

    private String extractAndValidateExtension(String filename) {
        int lastDot = filename.lastIndexOf('.');
        if (lastDot <= 0 || lastDot == filename.length() - 1) {
            throw new ApiException(
                    HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                    "ERR_UNSUPPORTED_FILE_TYPE",
                    "Only .txt, .pdf, and .docx files are supported."
            );
        }
        String ext = filename.substring(lastDot + 1).toLowerCase(Locale.ROOT);
        if (!ALLOWED_EXTENSIONS.contains(ext)) {
            throw new ApiException(
                    HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                    "ERR_UNSUPPORTED_FILE_TYPE",
                    "Unsupported file extension '." + ext + "'. Only .txt, .pdf, and .docx files are supported."
            );
        }
        return ext;
    }

    private String validateMagicSignature(String extension, byte[] content) {
        return switch (extension) {
            case "pdf" -> {
                if (!startsWithPdfHeader(content)) {
                    throw new ApiException(
                            HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                            "ERR_MIME_SIGNATURE_MISMATCH",
                            "Uploaded file content does not match a valid PDF document."
                    );
                }
                yield MIME_PDF;
            }
            case "docx" -> {
                if (!isValidDocxPackage(content)) {
                    throw new ApiException(
                            HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                            "ERR_MIME_SIGNATURE_MISMATCH",
                            "Uploaded file content does not match a valid DOCX OOXML package."
                    );
                }
                yield MIME_DOCX;
            }
            case "txt" -> {
                validatePlainTextUtf8(content);
                yield MIME_TXT;
            }
            default -> throw new ApiException(
                    HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                    "ERR_UNSUPPORTED_FILE_TYPE",
                    "Unsupported file type."
            );
        };
    }

    private boolean startsWithPdfHeader(byte[] content) {
        if (content.length < 5) {
            return false;
        }
        return content[0] == '%'
                && content[1] == 'P'
                && content[2] == 'D'
                && content[3] == 'F'
                && content[4] == '-';
    }

    private boolean isValidDocxPackage(byte[] content) {
        if (content.length < 4
                || content[0] != 0x50
                || content[1] != 0x4B
                || content[2] != 0x03
                || content[3] != 0x04) {
            return false;
        }
        long configuredMaxBytes = runtimeConfigService.getSnapshot().maxUploadBytes();
        long maxEntryBytes = Math.max(configuredMaxBytes * 5L, 50L * 1024L * 1024L);
        long maxTotalBytes = Math.max(configuredMaxBytes * 10L, 100L * 1024L * 1024L);
        boolean hasContentTypes = false;
        boolean hasWordDocument = false;
        long totalInflated = 0L;
        int inspected = 0;
        byte[] drainBuffer = new byte[8192];

        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(content))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                inspected++;
                if (inspected > MAX_ZIP_INSPECTION_ENTRIES) {
                    throw new ApiException(
                            HttpStatus.UNPROCESSABLE_ENTITY,
                            "ERR_CORRUPTED_OR_ENCRYPTED_FILE",
                            "The DOCX archive exceeds maximum allowed ZIP entry count."
                    );
                }
                String name = entry.getName();
                if (name == null || name.contains("..")) {
                    throw new ApiException(
                            HttpStatus.UNPROCESSABLE_ENTITY,
                            "ERR_CORRUPTED_OR_ENCRYPTED_FILE",
                            "The DOCX archive contains unsafe path entries."
                    );
                }
                long declaredSize = entry.getSize();
                if (declaredSize > maxEntryBytes) {
                    throw new ApiException(
                            HttpStatus.UNPROCESSABLE_ENTITY,
                            "ERR_CORRUPTED_OR_ENCRYPTED_FILE",
                            "The DOCX archive exceeds per-entry decompressed size limits."
                    );
                }

                long entryInflated = 0L;
                int bytesRead;
                while ((bytesRead = zis.read(drainBuffer)) != -1) {
                    entryInflated += bytesRead;
                    totalInflated += bytesRead;
                    if (entryInflated > maxEntryBytes || totalInflated > maxTotalBytes) {
                        throw new ApiException(
                                HttpStatus.UNPROCESSABLE_ENTITY,
                                "ERR_CORRUPTED_OR_ENCRYPTED_FILE",
                                "The DOCX archive exceeds decompression safety limits."
                        );
                    }
                }

                if ("[Content_Types].xml".equals(name)) {
                    hasContentTypes = true;
                } else if ("word/document.xml".equals(name)) {
                    hasWordDocument = true;
                }
            }
        } catch (ApiException ex) {
            throw ex;
        } catch (IOException | IllegalArgumentException ex) {
            throw new ApiException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "ERR_CORRUPTED_OR_ENCRYPTED_FILE",
                    "The DOCX archive is malformed or could not be inspected safely."
            );
        }
        if (inspected == 0) {
            throw new ApiException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "ERR_CORRUPTED_OR_ENCRYPTED_FILE",
                    "The DOCX archive header is truncated or contains no readable ZIP entries."
            );
        }
        return hasContentTypes && hasWordDocument;
    }

    private void validatePlainTextUtf8(byte[] content) {
        int offset = 0;
        if (content.length >= 3
                && (content[0] & 0xFF) == 0xEF
                && (content[1] & 0xFF) == 0xBB
                && (content[2] & 0xFF) == 0xBF) {
            offset = 3;
        }
        String decoded;
        try {
            decoded = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(content, offset, content.length - offset))
                    .toString();
        } catch (CharacterCodingException ex) {
            throw new ApiException(
                    HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                    "ERR_MIME_SIGNATURE_MISMATCH",
                    "Plain text upload is not valid UTF-8 text."
            );
        }

        for (int i = 0; i < decoded.length(); i++) {
            char ch = decoded.charAt(i);
            if ((ch < 0x20 && ch != '\n' && ch != '\r' && ch != '\t') || ch == 0x7F) {
                throw new ApiException(
                        HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                        "ERR_MIME_SIGNATURE_MISMATCH",
                        "Plain text upload contains invalid binary control bytes."
                );
            }
        }

        if (decoded.trim().isEmpty()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "ERR_EMPTY_FILE",
                    "The uploaded file contains only whitespace and no readable content."
            );
        }
    }

    public static String computeSha256Hex(byte[] content) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(content));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", ex);
        }
    }

    public record ValidatedUpload(
            String originalFilename,
            String declaredExtension,
            String detectedMimeType,
            long fileSizeBytes,
            String sha256Checksum,
            byte[] content
    ) {
    }
}
