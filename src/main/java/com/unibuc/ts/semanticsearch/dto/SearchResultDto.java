package com.unibuc.ts.semanticsearch.dto;

public record SearchResultDto(
        Long pieceId,
        Long documentId,
        String fileName,
        String sourceType,
        String pdfTitle,
        String pdfAuthor,
        String content,
        String highlightedContent,
        Integer chunkIndex,
        Integer pageNumber,
        Double semanticScore,
        Double keywordScore,
        Double combinedScore,
        String rankExplanation,
        String matchType
) {
}
