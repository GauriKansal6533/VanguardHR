
package com.gauri.vanguard_hr.service;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.contentstream.PDFStreamEngine;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;
import org.apache.pdfbox.util.Matrix;
import org.apache.pdfbox.util.Vector;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.apache.pdfbox.contentstream.operator.color.SetNonStrokingColor;
import org.apache.pdfbox.contentstream.operator.color.SetNonStrokingColorN;
import org.apache.pdfbox.contentstream.operator.color.SetNonStrokingColorSpace;
import org.apache.pdfbox.contentstream.operator.color.SetNonStrokingDeviceRGBColor;
import org.apache.pdfbox.contentstream.operator.color.SetNonStrokingDeviceGrayColor;
import org.apache.pdfbox.contentstream.operator.color.SetNonStrokingDeviceCMYKColor;

import java.io.IOException;
import java.util.List;
import java.util.Set;

@Service
public class ResumeTextExtractor {

    public static final int MAX_BYTES = 5 * 1024 * 1024;
    private static final int MAX_CHARS = 20000;

    private final ResumeInjectionDetector injectionDetector;
    private final ResumeSecurityAuditService auditService;

    public ResumeTextExtractor(
            ResumeInjectionDetector injectionDetector,
            ResumeSecurityAuditService auditService) {
        this.injectionDetector = injectionDetector;
        this.auditService = auditService;
    }

    public static class ResumeExtractionException extends RuntimeException {
        public ResumeExtractionException(String message) {
            super(message);
        }
    }

    private static class SanitizingPDFTextStripper extends PDFTextStripper {

        private final StringBuilder filteredText = new StringBuilder();

        private boolean currentGlyphNearWhite;

        public SanitizingPDFTextStripper() throws IOException {
    super();

    addOperator(new SetNonStrokingDeviceRGBColor(this));
    addOperator(new SetNonStrokingDeviceGrayColor(this));
    addOperator(new SetNonStrokingDeviceCMYKColor(this));
    addOperator(new SetNonStrokingColor(this));
    addOperator(new SetNonStrokingColorN(this));
    addOperator(new SetNonStrokingColorSpace(this));
}
        @Override
        protected void showGlyph(
                Matrix textRenderingMatrix,
                PDFont font,
                int code,
                Vector displacement) throws IOException {

            boolean previousNearWhite = currentGlyphNearWhite;

            try {
                int rgb = getGraphicsState()
                        .getNonStrokingColor()
                        .toRGB();

                int red = (rgb >> 16) & 0xFF;
                int green = (rgb >> 8) & 0xFF;
                int blue = rgb & 0xFF;

                currentGlyphNearWhite =
                        red > 240 && green > 240 && blue > 240;

            } catch (IOException e) {
                currentGlyphNearWhite = false;
            }

            try {
                super.showGlyph(
                        textRenderingMatrix,
                        font,
                        code,
                        displacement
                );
            } finally {
                currentGlyphNearWhite = previousNearWhite;
            }
        }

        @Override
        protected void processTextPosition(TextPosition position) {

            String character = position.getUnicode();

            if (character == null || character.isEmpty()) {
                return;
            }

            boolean hidden =
                    position.getFontSizeInPt() < 2.0f
                            || currentGlyphNearWhite;

            if (hidden) {
                filteredText.append(character);
                return;
            }

            super.processTextPosition(position);
        }

        public String getFilteredText() {
            return filteredText.toString();
        }
    }

    public String extractText(MultipartFile file) {

        if (file == null || file.isEmpty()) {
            throw new ResumeExtractionException("No file was uploaded.");
        }

        try {
            return extractText(file.getBytes(), file.getOriginalFilename());
        } catch (IOException e) {
            throw new ResumeExtractionException("The file could not be read.");
        }
    }

    public String extractText(byte[] bytes, String fileName) {

        String name = fileName == null ? "" : fileName.toLowerCase();

        if (!name.endsWith(".pdf")) {
            throw new ResumeExtractionException("Only PDF files are supported.");
        }

        if (bytes == null || bytes.length == 0) {
            throw new ResumeExtractionException("The file is empty.");
        }

        if (bytes.length > MAX_BYTES) {
            throw new ResumeExtractionException("That PDF is larger than 5 MB.");
        }

        if (bytes.length < 5 || bytes[0] != '%'
                || bytes[1] != 'P' || bytes[2] != 'D'
                || bytes[3] != 'F') {
            throw new ResumeExtractionException(
                    "The file does not look like a valid PDF.");
        }

        try (PDDocument document = Loader.loadPDF(bytes)) {

            // Step 1: Inspect standard and custom PDF metadata.
            PDDocumentInformation information =
                    document.getDocumentInformation();

            StringBuilder metadata = new StringBuilder();

            appendMetadata(metadata, "Title", information.getTitle());
            appendMetadata(metadata, "Author", information.getAuthor());
            appendMetadata(metadata, "Subject", information.getSubject());
            appendMetadata(metadata, "Keywords", information.getKeywords());
            appendMetadata(metadata, "Creator", information.getCreator());
            appendMetadata(metadata, "Producer", information.getProducer());

            Set<String> metadataKeys = information.getMetadataKeys();

            for (String key : metadataKeys) {
                appendMetadata(
                        metadata,
                        key,
                        information.getCustomMetadataValue(key));
            }

            List<ResumeInjectionDetector.Finding> metadataFindings =
                    injectionDetector.inspect(metadata.toString());

            if (!metadataFindings.isEmpty()) {
                auditService.recordFindings(
                        metadataFindings,
                        "RESUME_PDF_METADATA");

                throw new ResumeExtractionException(
                        "Security check failed: suspicious instructions were found in PDF metadata.");
            }

            // Clear standard document-information metadata in memory.
            document.setDocumentInformation(new PDDocumentInformation());

            // Step 2: Extract visible text and collect filtered text separately.
            SanitizingPDFTextStripper stripper =
                    new SanitizingPDFTextStripper();

            String text = stripper.getText(document)
                    .replaceAll("[ \\t]+", " ")
                    .replaceAll("\\n{3,}", "\n\n")
                    .trim();

            String hiddenText = stripper.getFilteredText();

            // Step 3: Inspect filtered text before discarding it.
            List<ResumeInjectionDetector.Finding> hiddenFindings =
                    injectionDetector.inspect(hiddenText);

            if (!hiddenFindings.isEmpty()) {
                auditService.recordFindings(
                        hiddenFindings,
                        "RESUME_PDF_HIDDEN_TEXT");

                throw new ResumeExtractionException(
                        "Security check failed: suspicious instructions were found in hidden PDF text.");
            }

            // Step 4: Check that visible text remains.
            if (text.isBlank()) {
                throw new ResumeExtractionException(
                        "No selectable visible text was found. Scanned or image-only PDFs are not supported.");
            }

            // Step 5: Scan complete visible text before truncation.
            List<ResumeInjectionDetector.Finding> findings =
                    injectionDetector.inspect(text);

            if (!findings.isEmpty()) {
                auditService.recordFindings(
                        findings,
                        "RESUME_PDF_UPLOAD");

                throw new ResumeExtractionException(
                        "Security check failed: this resume contains suspicious instructions and was blocked.");
            }

            // Step 6: Apply the existing text-size limit.
            if (text.length() > MAX_CHARS) {
                text = text.substring(0, MAX_CHARS);
            }

            return text;

        } catch (InvalidPasswordException e) {
            throw new ResumeExtractionException(
                    "Password protected PDFs are not supported.");

        } catch (IOException e) {
            throw new ResumeExtractionException(
                    "The PDF could not be read. It may be damaged.");
        }
    }

    private void appendMetadata(
            StringBuilder builder,
            String key,
            String value) {

        if (value != null && !value.isBlank()) {
            builder.append(key)
                    .append(": ")
                    .append(value)
                    .append('\n');
        }
    }
}
