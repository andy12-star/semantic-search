package com.unibuc.ts.semanticsearch.dto;

import java.time.LocalDateTime;

public record DocSummaryDto(
        Long id,
        String fileName,
        String sourceType,
        LocalDateTime uploadedAt,
        String pdfTitle,
        String pdfAuthor,
        Long fileSizeBytes,
        long pieceCount
) {}
