package com.unibuc.ts.semanticsearch.dto;

public record PieceDto(
        Long id,
        Integer pieceIndex,
        Integer pageNumber,
        String content,
        int characterCount
) {
}
