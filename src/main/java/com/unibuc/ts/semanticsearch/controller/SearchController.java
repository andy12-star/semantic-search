package com.unibuc.ts.semanticsearch.controller;

import com.unibuc.ts.semanticsearch.dto.DocSearchResultDto;
import com.unibuc.ts.semanticsearch.service.DocumentService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class SearchController {

    private final DocumentService documentService;

    public SearchController(DocumentService documentService) {
        this.documentService = documentService;
    }

    @PostMapping("/search")
    public List<DocSearchResultDto> search(@RequestBody SearchRequest request) {
        return documentService.search(request.getQuery(), request.getDocId(), request.getSearchMode());
    }

    public static class SearchRequest {
        private String query;
        private Long docId;
        private String searchMode = "HYBRID";

        public String getQuery() { return query; }
        public void setQuery(String query) { this.query = query; }
        public Long getDocId() { return docId; }
        public void setDocId(Long docId) { this.docId = docId; }
        public String getSearchMode() { return searchMode; }
        public void setSearchMode(String searchMode) { this.searchMode = searchMode; }
    }
}
