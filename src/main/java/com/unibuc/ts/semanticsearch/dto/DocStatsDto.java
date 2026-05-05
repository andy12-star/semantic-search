package com.unibuc.ts.semanticsearch.dto;

import java.time.LocalDateTime;
import java.util.Map;

public record DocStatsDto(
        Long documentCount,
        Long chunkCount,
        Long totalCharacters,
        Double averagePiecesPerDocument,
        LocalDateTime lastUploadedAt,
        Map<String, Long> sourceTypeCounts
) {}