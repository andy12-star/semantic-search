package com.unibuc.ts.semanticsearch.service;

import java.util.List;

public record ExtractedDoc(
        String fileName,
        String sourceType,
        String pdfTitle,
        String pdfAuthor,
        Long fileSizeBytes,
        List<ExtractedPage> pages
) {}