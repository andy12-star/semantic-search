package com.unibuc.ts.semanticsearch.service;

import com.unibuc.ts.semanticsearch.dto.DocSearchResultDto;
import com.unibuc.ts.semanticsearch.dto.SearchResultDto;
import com.unibuc.ts.semanticsearch.model.Doc;
import com.unibuc.ts.semanticsearch.model.DocumentPiece;
import com.unibuc.ts.semanticsearch.repository.DocRepository;
import com.unibuc.ts.semanticsearch.repository.DocumentPieceRepository;
import dev.langchain4j.model.embedding.EmbeddingModel;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.springframework.ai.reader.pdf.PagePdfDocumentReader;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class DocumentService {

    private final DocRepository docRepository;
    private final DocumentPieceRepository pieceRepository;
    private final EmbeddingModel embeddingModel;

    private static final int CHUNK_SIZE = 300; 
    private static final int CHUNK_OVERLAP = 50;

    public DocumentService(DocRepository docRepository, 
                           DocumentPieceRepository pieceRepository, 
                           EmbeddingModel embeddingModel) {
        this.docRepository = docRepository;
        this.pieceRepository = pieceRepository;
        this.embeddingModel = embeddingModel;
    }

    @Transactional
    public void uploadDocument(MultipartFile file) {
        String fileName = file.getOriginalFilename();
        String sourceType = "TEXT";
        
        if (fileName != null) {
            if (fileName.toLowerCase().endsWith(".pdf")) sourceType = "PDF";
            else if (fileName.toLowerCase().endsWith(".docx") || fileName.toLowerCase().endsWith(".doc")) sourceType = "DOC";
        }

        Doc doc = Doc.builder()
                .fileName(fileName)
                .sourceType(sourceType)
                .uploadedAt(LocalDateTime.now())
                .fileSizeBytes(file.getSize())
                .build();

        try {
            if ("PDF".equals(sourceType)) {
                processPdf(file, doc);
            } else if ("DOC".equals(sourceType)) {
                processDocx(file, doc);
            } else {
                processText(file, doc);
            }
        } catch (IOException e) {
            throw new RuntimeException("Eroare la procesarea fișierului: " + e.getMessage(), e);
        }

        docRepository.save(doc);
    }

    private void processPdf(MultipartFile file, Doc doc) throws IOException {
        PagePdfDocumentReader reader = new PagePdfDocumentReader(new ByteArrayResource(file.getBytes()));
        List<org.springframework.ai.document.Document> documents = reader.get();

        int pieceIndex = 0;
        for (org.springframework.ai.document.Document d : documents) {
            String content = d.getContent().trim();
            if (content.isEmpty()) continue;

            Integer pageNumber = null;
            Object pageObj = d.getMetadata().get("page_number");
            if (pageObj instanceof Integer) {
                pageNumber = (Integer) pageObj;
            } else if (pageObj instanceof String) {
                pageNumber = Integer.parseInt((String) pageObj);
            }

            List<String> chunks = splitIntoChunks(content, CHUNK_SIZE, CHUNK_OVERLAP);
            for (String chunk : chunks) {
                addPiece(doc, chunk, pieceIndex++, pageNumber);
            }
        }
    }

    private void processDocx(MultipartFile file, Doc doc) throws IOException {
        try (XWPFDocument xdoc = new XWPFDocument(file.getInputStream())) {
            int pieceIndex = 0;
            StringBuilder fullText = new StringBuilder();
            List<XWPFParagraph> paragraphs = xdoc.getParagraphs();
            for (XWPFParagraph p : paragraphs) {
                fullText.append(p.getText()).append("\n");
            }
            
            List<String> chunks = splitIntoChunks(fullText.toString(), CHUNK_SIZE, CHUNK_OVERLAP);
            for (String chunk : chunks) {
                addPiece(doc, chunk, pieceIndex++, null);
            }
        }
    }

    private void processText(MultipartFile file, Doc doc) throws IOException {
        String content = new String(file.getBytes());
        List<String> chunks = splitIntoChunks(content, CHUNK_SIZE, CHUNK_OVERLAP);
        int pieceIndex = 0;
        for (String chunk : chunks) {
            addPiece(doc, chunk, pieceIndex++, null);
        }
    }

    private List<String> splitIntoChunks(String text, int size, int overlap) {
        List<String> chunks = new ArrayList<>();
        if (text == null || text.isEmpty()) return chunks;

        int start = 0;
        while (start < text.length()) {
            int end = Math.min(start + size, text.length());
            
            if (end < text.length()) {
                int lastSpace = text.lastIndexOf(' ', end);
                if (lastSpace > start) {
                    end = lastSpace;
                }
            }
            
            chunks.add(text.substring(start, end).trim());
            start = end - overlap;
            if (start < 0 || start >= text.length() || end == text.length()) break;
            
            if (start <= chunks.get(chunks.size() - 1).length() - size) {
                start = end;
            }
        }
        
        return chunks;
    }

    private void addPiece(Doc doc, String content, int index, Integer pageNumber) {
        if (content.trim().length() < 5) return; 
        
        float[] vector = embeddingModel.embed(content).content().vector();
        String vectorStr = Arrays.toString(vector);

        DocumentPiece piece = DocumentPiece.builder()
                .pieceIndex(index)
                .pageNumber(pageNumber)
                .content(content)
                .embedding(vectorStr)
                .document(doc)
                .build();
        doc.addChunk(piece);
    }

    public List<Doc> getAllDocs() {
        return docRepository.findAll();
    }

    @Transactional
    public void deleteDocument(Long id) {
        docRepository.deleteById(id);
    }

    public List<DocSearchResultDto> search(String query, Long docId, String searchMode) {
        if (query == null || query.trim().isEmpty()) return new ArrayList<>();
        
        List<Object[]> semanticRows = new ArrayList<>();
        List<Object[]> keywordRows = new ArrayList<>();

        if ("HYBRID".equals(searchMode) || "SEMANTIC".equals(searchMode)) {
            float[] queryVector = embeddingModel.embed(query).content().vector();
            String queryVectorStr = Arrays.toString(queryVector);
            semanticRows = pieceRepository.findTopKClosestNative(queryVectorStr, 40, docId);
        }

        if ("HYBRID".equals(searchMode) || "KEYWORD".equals(searchMode)) {
            keywordRows = pieceRepository.findByKeywordNative(query.trim(), 40, docId);
        }

        Map<Long, SearchResultDto> allPieces = new HashMap<>();
        Set<Long> keywordIds = keywordRows.stream().map(r -> ((Number) r[0]).longValue()).collect(Collectors.toSet());

        // Process Semantic
        for (Object[] row : semanticRows) {
            Long pieceId = ((Number) row[0]).longValue();
            Double semanticScore = ((Number) row[9]).doubleValue();
            
            if (semanticScore < 0.25) continue;

            boolean isHybrid = keywordIds.contains(pieceId);
            double combinedScore = isHybrid ? Math.min(1.0, semanticScore + 0.3) : semanticScore;
            String type = isHybrid ? "HYBRID" : "SEMANTIC";
            String expl = isHybrid ? "AI + Cuvânt cheie" : "AI (Similaritate)";

            allPieces.put(pieceId, mapToDto(row, semanticScore, isHybrid ? 1.0 : 0.0, combinedScore, expl, type));
        }

        // Process Keyword only
        for (Object[] row : keywordRows) {
            Long pieceId = ((Number) row[0]).longValue();
            if (!allPieces.containsKey(pieceId)) {
                allPieces.put(pieceId, mapToDto(row, 0.0, 1.0, 0.9, "Cuvânt cheie", "KEYWORD"));
            }
        }

        // Group by Document
        Map<Long, DocSearchResultDto> resultsMap = new HashMap<>();
        for (SearchResultDto piece : allPieces.values()) {
            DocSearchResultDto docDto = resultsMap.computeIfAbsent(piece.documentId(), id -> new DocSearchResultDto(
                    piece.documentId(), piece.fileName(), piece.sourceType(), piece.pdfTitle(), piece.pdfAuthor(),
                    null, -1.0, 0.0, 0, new ArrayList<>()
            ));
            docDto.topPieces().add(piece);
        }

        List<DocSearchResultDto> finalResults = new ArrayList<>();
        for (DocSearchResultDto temp : resultsMap.values()) {
            Double bestScore = temp.topPieces().stream().mapToDouble(SearchResultDto::combinedScore).max().orElse(0.0);
            Double avgScore = temp.topPieces().stream().mapToDouble(SearchResultDto::combinedScore).average().orElse(0.0);
            Integer bestPage = temp.topPieces().stream()
                    .filter(p -> p.combinedScore().equals(bestScore))
                    .map(SearchResultDto::pageNumber).filter(Objects::nonNull).findFirst().orElse(null);

            finalResults.add(new DocSearchResultDto(
                    temp.documentId(), temp.fileName(), temp.sourceType(), temp.pdfTitle(), temp.pdfAuthor(),
                    bestPage, bestScore, avgScore, temp.topPieces().size(), temp.topPieces()
            ));
        }

        finalResults.sort(Comparator.comparing(DocSearchResultDto::bestScore).reversed());
        return finalResults;
    }

    private SearchResultDto mapToDto(Object[] row, Double sem, Double kw, Double combined, String expl, String type) {
        return new SearchResultDto(
                ((Number) row[0]).longValue(),
                ((Number) row[4]).longValue(),
                toStringValue(row[5]),
                toStringValue(row[6]),
                toStringValue(row[7]),
                toStringValue(row[8]),
                toStringValue(row[3]),
                null,
                ((Number) row[1]).intValue(),
                row[2] != null ? ((Number) row[2]).intValue() : null,
                sem, kw, combined, expl, type
        );
    }

    private String toStringValue(Object obj) {
        if (obj == null) return null;
        if (obj instanceof String) return (String) obj;
        if (obj instanceof java.sql.Clob) {
            java.sql.Clob clob = (java.sql.Clob) obj;
            try {
                return clob.getSubString(1, (int) clob.length());
            } catch (java.sql.SQLException e) {
                return null;
            }
        }
        return obj.toString();
    }
}
