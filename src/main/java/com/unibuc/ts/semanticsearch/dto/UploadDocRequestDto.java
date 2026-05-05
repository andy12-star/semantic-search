package com.unibuc.ts.semanticsearch.dto;

public record UploadDocRequestDto(
        String fileName,
        String sourceType,
        String content
) {
}
