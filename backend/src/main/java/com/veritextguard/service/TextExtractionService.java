package com.veritextguard.service;

import com.veritextguard.config.AnalysisProperties;
import com.veritextguard.config.RuntimeConfigService;
import com.veritextguard.config.StorageProperties;
import com.veritextguard.config.UploadProperties;
import com.veritextguard.entity.ExtractionStatus;
import com.veritextguard.exception.ApiException;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Autowired;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.openxml4j.util.ZipSecureFile;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.regex.Pattern;

/**
 * Extracts and normalizes UTF-8 plain text from validated .txt, text-based .pdf, and .docx documents.
 */
@Service
public class TextExtractionService {

    private static final Pattern MULTI_SPACE = Pattern.compile("[ \\t\\x0B\\f]+");
    private static final Pattern MULTI_NEWLINE = Pattern.compile("\\n{3,}");
    private static final Pattern WHITESPACE_SPLIT = Pattern.compile("\\s+");

    private final RuntimeConfigService runtimeConfigService;
    private final UploadProperties uploadProperties;

    public TextExtractionService(AnalysisProperties analysisProperties, UploadProperties uploadProperties) {
        this(
                uploadProperties,
                RuntimeConfigService.fromProperties(
                        uploadProperties,
                        analysisProperties,
                        new StorageProperties(null, 60, 60, 3_600_000L)
                )
        );
    }

    @Autowired
    public TextExtractionService(UploadProperties uploadProperties, RuntimeConfigService runtimeConfigService) {
        this.uploadProperties = uploadProperties;
        this.runtimeConfigService = runtimeConfigService;
    }

    @PostConstruct
    void configureDocxZipSafetyGuards() {
        ZipSecureFile.setMinInflateRatio(0.01d);
        ZipSecureFile.setMaxEntrySize(Math.max(uploadProperties.maxBytes() * 5L, 50L * 1024L * 1024L));
        ZipSecureFile.setMaxTextSize(10_000_000L);
    }

    public ExtractionOutcome extractAndValidate(String declaredExtension, byte[] content) {
        RawExtraction raw = switch (declaredExtension) {
            case "txt" -> new RawExtraction(decodeUtf8StripBom(content), "utf8-plain-text");
            case "pdf" -> extractPdf(content);
            case "docx" -> extractDocx(content);
            default -> throw new ApiException(
                    HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                    "ERR_UNSUPPORTED_FILE_TYPE",
                    "Unsupported file type."
            );
        };

        String normalized = normalizeText(raw.rawText());
        if (normalized.isEmpty()) {
            throw new ApiException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "ERR_NO_EXTRACTABLE_TEXT",
                    "No selectable text could be extracted from this document. Scanned or image-only files are not supported in the MVP."
            );
        }

        int wordCount = countWords(normalized);
        int characterCount = normalized.length();

        RuntimeConfigService.RuntimeConfigSnapshot cfg = runtimeConfigService.getSnapshot();
        if (wordCount < cfg.minWordCount()) {
            throw new ApiException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "ERR_TEXT_BELOW_MIN_WORDS",
                    "Extracted text contains " + wordCount + " words, which is below the minimum required "
                            + cfg.minWordCount() + " words."
            );
        }

        if (wordCount > cfg.maxWordCount()) {
            throw new ApiException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "ERR_DOCUMENT_TOO_LONG",
                    "Extracted text contains " + wordCount + " words, exceeding the configured upper safety limit of "
                            + cfg.maxWordCount() + " words."
            );
        }

        return new ExtractionOutcome(
                normalized,
                wordCount,
                characterCount,
                ExtractionStatus.SUCCESS,
                raw.method()
        );
    }

    private RawExtraction extractPdf(byte[] content) {
        try (PDDocument document = Loader.loadPDF(content)) {
            if (document.isEncrypted()) {
                throw new ApiException(
                        HttpStatus.UNPROCESSABLE_ENTITY,
                        "ERR_CORRUPTED_OR_ENCRYPTED_FILE",
                        "Encrypted or password-protected PDF documents cannot be processed."
                );
            }
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            String text = stripper.getText(document);
            if (text == null || text.trim().isEmpty()) {
                throw new ApiException(
                        HttpStatus.UNPROCESSABLE_ENTITY,
                        "ERR_NO_EXTRACTABLE_TEXT",
                        "No selectable text could be extracted from this PDF. Scanned or image-only PDFs are not supported in the MVP."
                );
            }
            return new RawExtraction(text, "pdfbox-3.0.8");
        } catch (ApiException ex) {
            throw ex;
        } catch (InvalidPasswordException ex) {
            throw new ApiException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "ERR_CORRUPTED_OR_ENCRYPTED_FILE",
                    "Encrypted or password-protected PDF documents cannot be processed."
            );
        } catch (IOException | RuntimeException ex) {
            throw new ApiException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "ERR_CORRUPTED_OR_ENCRYPTED_FILE",
                    "The PDF document appears corrupted or could not be parsed safely."
            );
        }
    }

    private RawExtraction extractDocx(byte[] content) {
        try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(content));
             XWPFWordExtractor extractor = new XWPFWordExtractor(document)) {
            String text = extractor.getText();
            if (text == null || text.trim().isEmpty()) {
                throw new ApiException(
                        HttpStatus.UNPROCESSABLE_ENTITY,
                        "ERR_NO_EXTRACTABLE_TEXT",
                        "No selectable text could be extracted from this DOCX document."
                );
            }
            return new RawExtraction(text, "poi-ooxml-6.0.1");
        } catch (ApiException ex) {
            throw ex;
        } catch (IOException | RuntimeException ex) {
            throw new ApiException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "ERR_CORRUPTED_OR_ENCRYPTED_FILE",
                    "The DOCX document appears corrupted, encrypted, or violates archive safety limits."
            );
        }
    }

    private static String decodeUtf8StripBom(byte[] content) {
        int offset = 0;
        if (content.length >= 3
                && (content[0] & 0xFF) == 0xEF
                && (content[1] & 0xFF) == 0xBB
                && (content[2] & 0xFF) == 0xBF) {
            offset = 3;
        }
        return new String(content, offset, content.length - offset, StandardCharsets.UTF_8);
    }

    public static String normalizeText(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        String nfkc = Normalizer.normalize(raw, Normalizer.Form.NFKC);
        String lf = nfkc.replace("\r\n", "\n").replace('\r', '\n');
        String collapsedSpaces = MULTI_SPACE.matcher(lf).replaceAll(" ");
        String[] lines = collapsedSpaces.split("\n", -1);
        StringBuilder cleaned = new StringBuilder(collapsedSpaces.length());
        for (int i = 0; i < lines.length; i++) {
            if (i > 0) {
                cleaned.append('\n');
            }
            cleaned.append(lines[i].trim());
        }
        return MULTI_NEWLINE.matcher(cleaned.toString()).replaceAll("\n\n").trim();
    }

    public static int countWords(String normalizedText) {
        if (normalizedText == null || normalizedText.isBlank()) {
            return 0;
        }
        return WHITESPACE_SPLIT.split(normalizedText.trim()).length;
    }

    private record RawExtraction(String rawText, String method) {
    }

    public record ExtractionOutcome(
            String extractedText,
            int wordCount,
            int characterCount,
            ExtractionStatus extractionStatus,
            String extractionMethod
    ) {
    }
}
