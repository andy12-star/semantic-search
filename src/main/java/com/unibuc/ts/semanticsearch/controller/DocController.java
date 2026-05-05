package com.unibuc.ts.semanticsearch.controller;

import com.unibuc.ts.semanticsearch.dto.DocSummaryDto;
import com.unibuc.ts.semanticsearch.service.DocumentService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/docs")
public class DocController {

    private final DocumentService documentService;

    public DocController(DocumentService documentService) {
        this.documentService = documentService;
    }

    @PostMapping(value = "/upload", consumes = "multipart/form-data")
    public ResponseEntity<Void> upload(@RequestParam("file") org.springframework.web.multipart.MultipartFile file) {
        documentService.uploadDocument(file);
        return ResponseEntity.ok().build();
    }

    @GetMapping
    public List<DocSummaryDto> list() {
        return documentService.getAllDocs().stream()
                .map(doc -> new DocSummaryDto(
                        doc.getId(),
                        doc.getFileName(),
                        doc.getSourceType(),
                        doc.getUploadedAt(),
                        doc.getPdfTitle(),
                        doc.getPdfAuthor(),
                        doc.getFileSizeBytes(),
                        doc.getPieces().size()
                ))
                .collect(Collectors.toList());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        documentService.deleteDocument(id);
        return ResponseEntity.ok().build();
    }
}
