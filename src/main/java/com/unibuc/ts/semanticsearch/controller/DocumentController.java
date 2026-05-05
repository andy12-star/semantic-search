package com.unibuc.ts.semanticsearch.controller;

import com.unibuc.ts.semanticsearch.dto.*;
import com.unibuc.ts.semanticsearch.service.DocumentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/api/documents")
@RequiredArgsConstructor
public class DocumentController {

    private final DocumentService documentService;

    @PostMapping(value = "/upload", consumes = MediaType.TEXT_PLAIN_VALUE)
    public ResponseEntity<DocSummaryDto> uploadText(
            @RequestParam String fileName,
            @RequestBody String content
    ) {
        return ResponseEntity.ok(documentService.saveDocumentWithPieces(fileName, "manual", content));
    }

    @PostMapping(value = "/upload-json", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<DocSummaryDto> uploadJson(@RequestBody UploadDocRequestDto req) {
        return ResponseEntity.ok(documentService.saveDocumentWithPieces(
                req.fileName(), req.sourceType(), req.content()));
    }

    @PostMapping("/upload-file")
    public ResponseEntity<DocSummaryDto> uploadFile(@RequestParam("file") MultipartFile file)
            throws IOException {
        return ResponseEntity.ok(documentService.saveMultipartDocument(file));
    }

    @GetMapping("/search")
    public List<SearchResultDto> search(
            @RequestParam String query,
            @RequestParam(defaultValue = "5") int limit,
            @RequestParam(defaultValue = "semantic") String mode,
            @RequestParam(required = false) Long documentId,
            @RequestParam(defaultValue = "true") boolean rerank
    ) {
        return documentService.search(query, limit, mode, documentId, rerank);
    }

    @GetMapping("/search/documents")
    public List<DocSearchResultDto> searchByDocument(
            @RequestParam String query,
            @RequestParam(defaultValue = "5") int limit,
            @RequestParam(defaultValue = "hybrid") String mode,
            @RequestParam(required = false) Long documentId,
            @RequestParam(defaultValue = "true") boolean rerank
    ) {
        return documentService.searchAggregatedByDocument(query, limit, mode, documentId, rerank);
    }

    @GetMapping
    public List<DocSummaryDto> listDocuments() {
        return documentService.getAllDocuments();
    }

    @GetMapping("/{documentId}/chunks")
    public List<PieceDto> getChunks(@PathVariable Long documentId) {
        return documentService.getPiecesForDocument(documentId);
    }

    @GetMapping("/stats")
    public DocStatsDto getStats() {
        return documentService.getStats();
    }

    @DeleteMapping("/{documentId}")
    public ResponseEntity<Void> deleteDocument(@PathVariable Long documentId) {
        documentService.deleteDocument(documentId);
        return ResponseEntity.noContent().build();
    }
}