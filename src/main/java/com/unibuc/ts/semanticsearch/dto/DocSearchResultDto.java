package com.unibuc.ts.semanticsearch.dto;

import java.util.List;

public record DocSearchResultDto(
        Long documentId,
        String fileName,
        String sourceType,
        String pdfTitle,
        String pdfAuthor,
        Integer bestPageNumber,
        Double bestScore,
        Double averageScore,
        int matchedPieceCount,
        List<SearchResultDto> topPieces
) {}
