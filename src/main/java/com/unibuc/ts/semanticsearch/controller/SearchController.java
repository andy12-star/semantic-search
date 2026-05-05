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
        return documentService.search(request.getQuery());
    }

    public static class SearchRequest {
        private String query;
        public String getQuery() { return query; }
        public void setQuery(String query) { this.query = query; }
    }
}
