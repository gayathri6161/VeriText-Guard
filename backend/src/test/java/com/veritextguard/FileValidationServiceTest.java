package com.veritextguard;

import com.veritextguard.config.UploadProperties;
import com.veritextguard.exception.ApiException;
import com.veritextguard.service.FileValidationService;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FileValidationServiceTest {

    private final FileValidationService service =
            new FileValidationService(new UploadProperties(1024L, 255, 180));

    @Test
    void rejectsEmptyAndWhitespaceTxtFiles() {
        MockMultipartFile empty = new MockMultipartFile("file", "empty.txt", "text/plain", new byte[0]);
        assertThatThrownBy(() -> service.validate(empty))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException apiEx = (ApiException) ex;
                    assertThat(apiEx.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(apiEx.getErrorCode()).isEqualTo("ERR_EMPTY_FILE");
                });

        MockMultipartFile whitespace = new MockMultipartFile(
                "file", "blank.txt", "text/plain", "   \r\n\t  ".getBytes(StandardCharsets.UTF_8)
        );
        assertThatThrownBy(() -> service.validate(whitespace))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getErrorCode()).isEqualTo("ERR_EMPTY_FILE"));
    }

    @Test
    void rejectsOversizedFileWith413() {
        byte[] oversized = "a".repeat(1025).getBytes(StandardCharsets.UTF_8);
        MockMultipartFile file = new MockMultipartFile("file", "big.txt", "text/plain", oversized);

        assertThatThrownBy(() -> service.validate(file))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException apiEx = (ApiException) ex;
                    assertThat(apiEx.getStatus()).isEqualTo(HttpStatus.PAYLOAD_TOO_LARGE);
                    assertThat(apiEx.getErrorCode()).isEqualTo("ERR_FILE_TOO_LARGE");
                });
    }

    @Test
    void rejectsInvalidAndTraversalFilenames() {
        byte[] payload = "Valid academic sample paragraph text.".getBytes(StandardCharsets.UTF_8);

        MockMultipartFile traversal = new MockMultipartFile("file", "../secret.txt", "text/plain", payload);
        assertThatThrownBy(() -> service.validate(traversal))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getErrorCode()).isEqualTo("ERR_INVALID_FILENAME"));

        String tooLongName = "a".repeat(252) + ".txt";
        MockMultipartFile tooLong = new MockMultipartFile("file", tooLongName, "text/plain", payload);
        assertThatThrownBy(() -> service.validate(tooLong))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getErrorCode()).isEqualTo("ERR_INVALID_FILENAME"));

        MockMultipartFile reserved = new MockMultipartFile("file", "CON.txt", "text/plain", payload);
        assertThatThrownBy(() -> service.validate(reserved))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getErrorCode()).isEqualTo("ERR_INVALID_FILENAME"));
    }

    @Test
    void rejectsUnsupportedExtensionsAndSpoofedMagicSignatures() {
        byte[] exeBytes = new byte[]{0x4D, 0x5A, 0x00, 0x01, 0x02, 0x03};

        MockMultipartFile unsupported = new MockMultipartFile("file", "script.sh", "text/plain", exeBytes);
        assertThatThrownBy(() -> service.validate(unsupported))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException apiEx = (ApiException) ex;
                    assertThat(apiEx.getStatus()).isEqualTo(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
                    assertThat(apiEx.getErrorCode()).isEqualTo("ERR_UNSUPPORTED_FILE_TYPE");
                });

        MockMultipartFile fakePdf = new MockMultipartFile("file", "payload.pdf", "application/pdf", exeBytes);
        assertThatThrownBy(() -> service.validate(fakePdf))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException apiEx = (ApiException) ex;
                    assertThat(apiEx.getStatus()).isEqualTo(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
                    assertThat(apiEx.getErrorCode()).isEqualTo("ERR_MIME_SIGNATURE_MISMATCH");
                });

        MockMultipartFile fakeDocx = new MockMultipartFile("file", "payload.docx", "application/octet-stream", exeBytes);
        assertThatThrownBy(() -> service.validate(fakeDocx))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getErrorCode()).isEqualTo("ERR_MIME_SIGNATURE_MISMATCH"));

        MockMultipartFile binaryTxt = new MockMultipartFile("file", "binary.txt", "text/plain", exeBytes);
        assertThatThrownBy(() -> service.validate(binaryTxt))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getErrorCode()).isEqualTo("ERR_MIME_SIGNATURE_MISMATCH"));
    }

    @Test
    void validatesLegitimateTxtAndDocxPackages() throws Exception {
        byte[] txtBytes = "Clean academic prose for testing SHA256 hashing.".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile txtFile = new MockMultipartFile("file", "essay.txt", "text/plain", txtBytes);

        FileValidationService.ValidatedUpload txtResult = service.validate(txtFile);
        assertThat(txtResult.declaredExtension()).isEqualTo("txt");
        assertThat(txtResult.detectedMimeType()).isEqualTo("text/plain");
        assertThat(txtResult.sha256Checksum()).hasSize(64);

        ByteArrayOutputStream docxBytesOut = new ByteArrayOutputStream();
        try (XWPFDocument doc = new XWPFDocument()) {
            doc.createParagraph().createRun().setText("OOXML validation content.");
            doc.write(docxBytesOut);
        }
        FileValidationService largeLimitService = new FileValidationService(new UploadProperties(10_485_760L, 255, 180));
        MockMultipartFile docxFile = new MockMultipartFile(
                "file",
                "paper.docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                docxBytesOut.toByteArray()
        );
        FileValidationService.ValidatedUpload docxResult = largeLimitService.validate(docxFile);
        assertThat(docxResult.declaredExtension()).isEqualTo("docx");
        assertThat(docxResult.detectedMimeType())
                .isEqualTo("application/vnd.openxmlformats-officedocument.wordprocessingml.document");
    }

    @Test
    void rejectsDocxZipBombsMalformedArchivesAndNonDocxZips() throws Exception {
        FileValidationService standardService = new FileValidationService(new UploadProperties(10_485_760L, 255, 180));

        // 1. Single entry inflating past 50 MB per-entry limit
        byte[] singleEntryBomb = buildZeroFilledZip(1, 55 * 1024 * 1024);
        MockMultipartFile singleBombFile = new MockMultipartFile(
                "file", "single-bomb.docx", "application/octet-stream", singleEntryBomb
        );
        assertThatThrownBy(() -> standardService.validate(singleBombFile))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException api = (ApiException) ex;
                    assertThat(api.getStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
                    assertThat(api.getErrorCode()).isEqualTo("ERR_CORRUPTED_OR_ENCRYPTED_FILE");
                });

        // 2. Multiple entries under 50 MB each whose aggregate exceeds 100 MB cap
        byte[] aggregateBomb = buildZeroFilledZip(3, 40 * 1024 * 1024);
        MockMultipartFile aggregateBombFile = new MockMultipartFile(
                "file", "aggregate-bomb.docx", "application/octet-stream", aggregateBomb
        );
        assertThatThrownBy(() -> standardService.validate(aggregateBombFile))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException api = (ApiException) ex;
                    assertThat(api.getStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
                    assertThat(api.getErrorCode()).isEqualTo("ERR_CORRUPTED_OR_ENCRYPTED_FILE");
                });

        // 3. Malformed truncated ZIP starting with PK\x03\x04
        MockMultipartFile malformedDocx = new MockMultipartFile(
                "file", "broken.docx", "application/octet-stream", new byte[]{0x50, 0x4B, 0x03, 0x04, 0x14, 0x00}
        );
        assertThatThrownBy(() -> standardService.validate(malformedDocx))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getErrorCode()).isEqualTo("ERR_CORRUPTED_OR_ENCRYPTED_FILE"));

        // 4. Clean non-DOCX ZIP without [Content_Types].xml / word/document.xml -> 415 mismatch
        ByteArrayOutputStream plainZipOut = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(plainZipOut)) {
            zos.putNextEntry(new ZipEntry("notes/hello.txt"));
            zos.write("just a normal zip".getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
        }
        MockMultipartFile nonDocxZip = new MockMultipartFile(
                "file", "not-word.docx", "application/zip", plainZipOut.toByteArray()
        );
        assertThatThrownBy(() -> standardService.validate(nonDocxZip))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException api = (ApiException) ex;
                    assertThat(api.getStatus()).isEqualTo(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
                    assertThat(api.getErrorCode()).isEqualTo("ERR_MIME_SIGNATURE_MISMATCH");
                });
    }

    private static byte[] buildZeroFilledZip(int entries, int bytesPerEntry) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] chunk = new byte[64 * 1024];
        try (ZipOutputStream zos = new ZipOutputStream(out)) {
            for (int e = 0; e < entries; e++) {
                zos.putNextEntry(new ZipEntry("payload-" + e + ".xml"));
                int remaining = bytesPerEntry;
                while (remaining > 0) {
                    int writeLen = Math.min(chunk.length, remaining);
                    zos.write(chunk, 0, writeLen);
                    remaining -= writeLen;
                }
                zos.closeEntry();
            }
        }
        return out.toByteArray();
    }
}
