package com.gauri.vanguard_hr.service;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@Service
public class ResumeTextExtractor {

    public static final int MAX_BYTES = 5 * 1024 * 1024;
    private static final int MAX_CHARS = 20000;

    public static class ResumeExtractionException extends RuntimeException {
        public ResumeExtractionException(String message) {
            super(message);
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

        // Every real PDF starts with the bytes %PDF
        if (bytes.length < 5 || bytes[0] != '%' || bytes[1] != 'P' || bytes[2] != 'D' || bytes[3] != 'F') {
            throw new ResumeExtractionException("The file does not look like a valid PDF.");
        }

        try (PDDocument document = Loader.loadPDF(bytes)) {
            String text = new PDFTextStripper().getText(document)
                    .replaceAll("[ \\t]+", " ")
                    .replaceAll("\\n{3,}", "\n\n")
                    .trim();

            if (text.isBlank()) {
                throw new ResumeExtractionException(
                        "No selectable text was found. Scanned or image only PDFs are not supported.");
            }
            return text.length() > MAX_CHARS ? text.substring(0, MAX_CHARS) : text;

        } catch (InvalidPasswordException e) {
            throw new ResumeExtractionException("Password protected PDFs are not supported.");
        } catch (IOException e) {
            throw new ResumeExtractionException("The PDF could not be read. It may be damaged.");
        }
    }
}