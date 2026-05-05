package com.unibuc.ts.semanticsearch.service;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
public class DocumentTextExtractorService {

    public ExtractedDoc extractDoc(MultipartFile file) throws IOException {
        String fileName = file.getOriginalFilename() == null ? "untitled" : file.getOriginalFilename();
        String sourceType = detectSourceType(fileName);

        if ("pdf".equals(sourceType)) {
            return extractPdf(file, fileName);
        }

        if (!"txt".equals(sourceType) && !"md".equals(sourceType)) {
            throw new IllegalArgumentException("Sunt suportate doar fisiere PDF, TXT si MD");
        }

        String text = new String(file.getBytes(), StandardCharsets.UTF_8);
        return new ExtractedDoc(fileName, sourceType, null, null, file.getSize(),
                List.of(new ExtractedPage(null, text)));
    }

    public String detectSourceType(String fileName) {
        String lower = fileName == null ? "" : fileName.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".pdf")) return "pdf";
        if (lower.endsWith(".txt")) return "txt";
        if (lower.endsWith(".md"))  return "md";
        return "manual";
    }

    private ExtractedDoc extractPdf(MultipartFile file, String fileName) throws IOException {
        try (PDDocument document = Loader.loadPDF(file.getBytes())) {
            PDDocumentInformation info = document.getDocumentInformation();
            PDFTextStripper stripper = new PDFTextStripper();
            List<ExtractedPage> pages = new ArrayList<>();

            for (int page = 1; page <= document.getNumberOfPages(); page++) {
                stripper.setStartPage(page);
                stripper.setEndPage(page);
                String pageText = stripper.getText(document);
                if (pageText != null && !pageText.isBlank()) {
                    pages.add(new ExtractedPage(page, pageText));
                }
            }

            if (pages.isEmpty()) {
                throw new IllegalArgumentException(
                        "PDF-ul nu contine text extractibil. PDF-urile scanate necesita OCR.");
            }

            return new ExtractedDoc(fileName, "pdf",
                    blankToNull(info.getTitle()), blankToNull(info.getAuthor()),
                    file.getSize(), pages);
        }
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
