package com.veritextguard.service;

import com.veritextguard.dto.AiAssessmentResultResponse;
import com.veritextguard.dto.CombinedReportResponse;
import com.veritextguard.dto.PlagiarismMatchResponse;
import com.veritextguard.dto.PlagiarismResultResponse;
import com.veritextguard.exception.ApiException;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.font.encoding.WinAnsiEncoding;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Generates downloadable PDF Combined Reports (ASM-06, DES-RPT-001) exclusively
 * from pre-authorized CombinedReportResponse data, sanitizing all user-supplied
 * text safely for PDFBox WinAnsi rendering.
 */
@Service
public class PdfReportGeneratorService {

    private static final float MARGIN = 50f;
    private static final float PAGE_WIDTH = PDRectangle.LETTER.getWidth();
    private static final float PAGE_HEIGHT = PDRectangle.LETTER.getHeight();
    private static final float CONTENT_WIDTH = PAGE_WIDTH - (2 * MARGIN);
    private static final float LINE_HEIGHT_NORMAL = 14f;
    private static final float LINE_HEIGHT_HEADING = 18f;

    public byte[] generateCombinedReportPdf(CombinedReportResponse report) {
        if (report == null) {
            throw new ApiException(
                    HttpStatus.NOT_FOUND,
                    "ERR_REPORT_NOT_FOUND",
                    "Combined report data unavailable."
            );
        }

        try (PDDocument document = new PDDocument();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {

            PDFont boldFont = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
            PDFont regularFont = new PDType1Font(Standard14Fonts.FontName.HELVETICA);

            PdfCursor cursor = new PdfCursor(document, boldFont, regularFont);
            try {
                cursor.writeHeading("VERITEXT GUARD - COMBINED DOCUMENT ANALYSIS REPORT", 14f);
                cursor.writeLine("Report ID: " + report.reportId() + "   |   Job ID: " + report.jobId(), 9.5f, false);
                cursor.writeLine("Generated At (UTC): " + report.generatedAt()
                        + "   |   Status: " + report.processingStatus()
                        + (report.durationMs() != null ? " (" + report.durationMs() + " ms)" : ""), 9.5f, false);
                cursor.addGap(8f);

                cursor.writeHeading("[!] MANDATORY HUMAN REVIEW NOTICE", 11f);
                cursor.writeWrappedText(report.humanReviewNotice(), 10f, false);
                cursor.addGap(10f);

                CombinedReportResponse.DocumentInfo doc = report.documentInfo();
                cursor.writeHeading("1. DOCUMENT INFORMATION", 11f);
                cursor.writeWrappedText("Title: " + safeOrDash(doc.documentTitle()), 10f, false);
                cursor.writeWrappedText("Context Tag: " + safeOrDash(doc.courseOrContextTag()), 10f, false);
                cursor.writeWrappedText("Original File: " + safeOrDash(doc.originalFilename())
                        + " (" + safeOrDash(doc.declaredExtension()) + ")", 10f, false);
                cursor.writeLine("Length: " + (doc.wordCount() != null ? doc.wordCount() : 0)
                        + " words, " + (doc.characterCount() != null ? doc.characterCount() : 0) + " characters", 10f, false);
                cursor.writeWrappedText("SHA-256 Digest: " + safeOrDash(doc.sha256Checksum()), 9.5f, false);
                cursor.writeLine("Uploaded At (UTC): " + doc.uploadedAt(), 9.5f, false);
                cursor.addGap(10f);

                PlagiarismResultResponse plag = report.plagiarismAssessment();
                cursor.writeHeading("2. PLAGIARISM SIMILARITY ASSESSMENT (Corpus-Bounded)", 11f);
                cursor.writeLine("Overall Similarity: " + plag.overallSimilarityPct() + "%  ["
                        + plag.similarityBand() + "]", 10.5f, true);
                cursor.writeLine("Reference Corpus: " + plag.corpusDocCount()
                        + " enabled document(s)  |  Algorithm: " + plag.algorithmVersion(), 10f, false);
                cursor.writeWrappedText("Corpus Scope Notice: " + plag.corpusScopeNotice(), 9.5f, false);
                cursor.addGap(6f);

                List<PlagiarismMatchResponse> matches = plag.matches();
                if (matches == null || matches.isEmpty()) {
                    cursor.writeWrappedText("Matched Sources: No matching passages detected within the indexed reference corpus.", 10f, false);
                } else {
                    cursor.writeLine("Matched Sources (" + matches.size() + "):", 10f, true);
                    int idx = 1;
                    for (PlagiarismMatchResponse match : matches) {
                        cursor.writeWrappedText(
                                "[" + idx + "] " + safeOrDash(match.externalDocCode())
                                        + " - " + safeOrDash(match.sourceTitle())
                                        + " (" + match.matchSimilarityPct() + "%)",
                                10f,
                                true
                        );
                        cursor.writeLine("    Submitted Character Offsets: "
                                + match.submittedStartOffset() + " .. " + match.submittedEndOffset(), 9.5f, false);
                        cursor.writeWrappedText("    Excerpt: \"" + safeOrDash(match.matchedExcerpt()) + "\"", 9.5f, false);
                        cursor.addGap(4f);
                        idx++;
                    }
                }
                cursor.addGap(8f);

                AiAssessmentResultResponse ai = report.aiAssessment();
                cursor.writeHeading("3. AI-GENERATED CONTENT ASSESSMENT (Heuristic Indicator)", 11f);
                cursor.writeLine("Heuristic Indicator Score: " + ai.aiLikelihoodScore() + "%  ["
                        + ai.likelihoodBand() + "]", 10.5f, true);
                cursor.writeLine("Model Version: " + ai.modelVersion(), 10f, false);
                if (ai.signalBreakdown() != null && !ai.signalBreakdown().isEmpty()) {
                    cursor.writeLine("Observable Stylometric Signals:", 10f, true);
                    for (Map.Entry<String, Object> entry : ai.signalBreakdown().entrySet()) {
                        cursor.writeWrappedText("  - " + entry.getKey() + ": " + String.valueOf(entry.getValue()), 9.5f, false);
                    }
                }
                cursor.addGap(4f);
                cursor.writeWrappedText("Limitation Notice: " + ai.probabilisticDisclaimer(), 9.5f, false);
            } finally {
                cursor.close();
            }

            document.save(output);
            return output.toByteArray();
        } catch (IOException ex) {
            throw new ApiException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "ERR_PDF_GENERATION_FAILED",
                    "Unable to generate PDF combined report."
            );
        }
    }

    static String sanitizeForWinAnsi(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        String normalized = raw
                .replace('\u2018', '\'')
                .replace('\u2019', '\'')
                .replace('\u201C', '"')
                .replace('\u201D', '"')
                .replace('\u2013', '-')
                .replace('\u2014', '-')
                .replace("\u2026", "...")
                .replace('\u00A0', ' ');

        StringBuilder safe = new StringBuilder(normalized.length());
        for (int i = 0; i < normalized.length(); ) {
            int cp = normalized.codePointAt(i);
            i += Character.charCount(cp);

            if (cp == '\n') {
                safe.append('\n');
            } else if (cp == '\r' || cp == '\t') {
                safe.append(' ');
            } else if (cp < 0x20 || cp == 0x7F) {
                safe.append(' ');
            } else if (WinAnsiEncoding.INSTANCE.contains(cp)) {
                safe.appendCodePoint(cp);
            } else {
                safe.append('?');
            }
        }
        return safe.toString();
    }

    private static String safeOrDash(String value) {
        return (value == null || value.isBlank()) ? "-" : value;
    }

    private static final class PdfCursor {
        private final PDDocument document;
        private final PDFont boldFont;
        private final PDFont regularFont;
        private PDPageContentStream stream;
        private float y;

        private PdfCursor(PDDocument document, PDFont boldFont, PDFont regularFont) throws IOException {
            this.document = document;
            this.boldFont = boldFont;
            this.regularFont = regularFont;
            openNewPage();
        }

        private void openNewPage() throws IOException {
            if (stream != null) {
                stream.close();
            }
            PDPage page = new PDPage(PDRectangle.LETTER);
            document.addPage(page);
            stream = new PDPageContentStream(document, page);
            y = PAGE_HEIGHT - MARGIN;
        }

        private void ensureSpace(float needed) throws IOException {
            if (y - needed < MARGIN) {
                openNewPage();
            }
        }

        private void addGap(float points) {
            y -= points;
        }

        private void writeHeading(String text, float fontSize) throws IOException {
            writeWrappedText(text, fontSize, true);
            y -= 2f;
        }

        private void writeLine(String text, float fontSize, boolean bold) throws IOException {
            writeWrappedText(text, fontSize, bold);
        }

        private void writeWrappedText(String rawText, float fontSize, boolean bold) throws IOException {
            PDFont font = bold ? boldFont : regularFont;
            float lineStep = bold ? Math.max(LINE_HEIGHT_NORMAL, fontSize + 5f) : LINE_HEIGHT_NORMAL;
            String sanitized = sanitizeForWinAnsi(rawText);
            String[] paragraphs = sanitized.split("\n", -1);

            for (String paragraph : paragraphs) {
                List<String> wrappedLines = wrapParagraph(paragraph, font, fontSize, CONTENT_WIDTH);
                for (String line : wrappedLines) {
                    ensureSpace(lineStep);
                    stream.beginText();
                    stream.setFont(font, fontSize);
                    stream.newLineAtOffset(MARGIN, y);
                    stream.showText(line);
                    stream.endText();
                    y -= lineStep;
                }
            }
        }

        private static List<String> wrapParagraph(
                String text,
                PDFont font,
                float fontSize,
                float maxWidth
        ) throws IOException {
            List<String> lines = new ArrayList<>();
            String trimmed = text == null ? "" : text.trim();
            if (trimmed.isEmpty()) {
                lines.add("");
                return lines;
            }

            String[] words = trimmed.split("\\s+");
            StringBuilder current = new StringBuilder();

            for (String word : words) {
                String candidate = current.isEmpty() ? word : current + " " + word;
                if (stringWidth(font, fontSize, candidate) <= maxWidth) {
                    current = new StringBuilder(candidate);
                    continue;
                }

                if (!current.isEmpty()) {
                    lines.add(current.toString());
                    current = new StringBuilder();
                }

                if (stringWidth(font, fontSize, word) <= maxWidth) {
                    current.append(word);
                } else {
                    StringBuilder piece = new StringBuilder();
                    for (int i = 0; i < word.length(); i++) {
                        char ch = word.charAt(i);
                        if (stringWidth(font, fontSize, piece.toString() + ch) > maxWidth && !piece.isEmpty()) {
                            lines.add(piece.toString());
                            piece = new StringBuilder();
                        }
                        piece.append(ch);
                    }
                    current = piece;
                }
            }
            if (!current.isEmpty()) {
                lines.add(current.toString());
            }
            return lines;
        }

        private static float stringWidth(PDFont font, float fontSize, String text) throws IOException {
            return (font.getStringWidth(text) / 1000f) * fontSize;
        }

        private void close() throws IOException {
            if (stream != null) {
                stream.close();
                stream = null;
            }
        }
    }
}
