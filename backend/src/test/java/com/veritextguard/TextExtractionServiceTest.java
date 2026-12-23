package com.veritextguard;

import com.veritextguard.config.AnalysisProperties;
import com.veritextguard.config.UploadProperties;
import com.veritextguard.entity.ExtractionStatus;
import com.veritextguard.exception.ApiException;
import com.veritextguard.service.TextExtractionService;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TextExtractionServiceTest {

    private final AnalysisProperties defaultAnalysisProps = new AnalysisProperties(
            50, 500, 15, null, null, null
    );
    private final TextExtractionService service = new TextExtractionService(
            defaultAnalysisProps,
            new UploadProperties(10_485_760L, 255, 180)
    );

    private static String sampleWords(int count) {
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i <= count; i++) {
            if (i > 1) {
                sb.append(' ');
            }
            sb.append("word").append(i);
        }
        return sb.append('.').toString();
    }

    @Test
    void extractsValidTxtPdfAndDocxDocuments() throws Exception {
        String txt = "\uFEFF" + sampleWords(60).replace(" ", "   ") + "\r\n\r\n\r\nSecond paragraph tokens.";
        TextExtractionService.ExtractionOutcome txtOutcome =
                service.extractAndValidate("txt", txt.getBytes(StandardCharsets.UTF_8));
        assertThat(txtOutcome.extractionStatus()).isEqualTo(ExtractionStatus.SUCCESS);
        assertThat(txtOutcome.wordCount()).isEqualTo(63);

        ByteArrayOutputStream pdfOut = new ByteArrayOutputStream();
        try (PDDocument pdf = new PDDocument()) {
            PDPage page = new PDPage();
            pdf.addPage(page);
            try (PDPageContentStream cs = new PDPageContentStream(pdf, page)) {
                cs.beginText();
                cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 10);
                cs.newLineAtOffset(50, 700);
                cs.showText(sampleWords(55));
                cs.endText();
            }
            pdf.save(pdfOut);
        }
        TextExtractionService.ExtractionOutcome pdfOutcome = service.extractAndValidate("pdf", pdfOut.toByteArray());
        assertThat(pdfOutcome.extractionStatus()).isEqualTo(ExtractionStatus.SUCCESS);
        assertThat(pdfOutcome.wordCount()).isEqualTo(55);

        ByteArrayOutputStream docxOut = new ByteArrayOutputStream();
        try (XWPFDocument docx = new XWPFDocument()) {
            docx.createParagraph().createRun().setText(sampleWords(58));
            docx.write(docxOut);
        }
        TextExtractionService.ExtractionOutcome docxOutcome = service.extractAndValidate("docx", docxOut.toByteArray());
        assertThat(docxOutcome.extractionStatus()).isEqualTo(ExtractionStatus.SUCCESS);
        assertThat(docxOutcome.wordCount()).isEqualTo(58);
    }

    @Test
    void rejectsScannedBlankPdfCorruptedPayloadAndWordCountBounds() throws Exception {
        ByteArrayOutputStream blankPdfOut = new ByteArrayOutputStream();
        try (PDDocument pdf = new PDDocument()) {
            pdf.addPage(new PDPage());
            pdf.save(blankPdfOut);
        }
        assertThatThrownBy(() -> service.extractAndValidate("pdf", blankPdfOut.toByteArray()))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getErrorCode()).isEqualTo("ERR_NO_EXTRACTABLE_TEXT"));

        assertThatThrownBy(() -> service.extractAndValidate("pdf", "%PDF-1.7 corrupted".getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getErrorCode()).isEqualTo("ERR_CORRUPTED_OR_ENCRYPTED_FILE"));

        assertThatThrownBy(() -> service.extractAndValidate("docx", new byte[]{0x50, 0x4B, 0x03, 0x04, 0x00}))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getErrorCode()).isEqualTo("ERR_CORRUPTED_OR_ENCRYPTED_FILE"));

        assertThatThrownBy(() -> service.extractAndValidate("txt", sampleWords(25).getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getErrorCode()).isEqualTo("ERR_TEXT_BELOW_MIN_WORDS"));

        assertThatThrownBy(() -> service.extractAndValidate("txt", sampleWords(501).getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getErrorCode()).isEqualTo("ERR_DOCUMENT_TOO_LONG"));
    }
}
