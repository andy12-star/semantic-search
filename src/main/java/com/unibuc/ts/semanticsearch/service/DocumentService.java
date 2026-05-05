package com.unibuc.ts.semanticsearch.service;

import com.unibuc.ts.semanticsearch.dto.DocSearchResultDto;
import com.unibuc.ts.semanticsearch.dto.SearchResultDto;
import com.unibuc.ts.semanticsearch.dto.UploadDocRequestDto;
import com.unibuc.ts.semanticsearch.model.Doc;
import com.unibuc.ts.semanticsearch.model.DocumentPiece;
import com.unibuc.ts.semanticsearch.repository.DocRepository;
import com.unibuc.ts.semanticsearch.repository.DocumentPieceRepository;
import dev.langchain4j.model.embedding.EmbeddingModel;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
public class DocumentService {

    private final DocRepository docRepository;
    private final DocumentPieceRepository pieceRepository;
    private final EmbeddingModel embeddingModel;

    public DocumentService(DocRepository docRepository, 
                           DocumentPieceRepository pieceRepository, 
                           EmbeddingModel embeddingModel) {
        this.docRepository = docRepository;
        this.pieceRepository = pieceRepository;
        this.embeddingModel = embeddingModel;
    }

    @Transactional
    public void uploadDocument(UploadDocRequestDto request) {
        Doc doc = Doc.builder()
                .fileName(request.fileName())
                .sourceType(request.sourceType())
                .uploadedAt(LocalDateTime.now())
                .build();

        // Simple chunking for demo: split by paragraphs or fixed length
        String[] chunks = request.content().split("\\n\\n+");
        for (int i = 0; i < chunks.length; i++) {
            String content = chunks[i].trim();
            if (content.isEmpty()) continue;

            float[] vector = embeddingModel.embed(content).content().vector();
            String vectorStr = Arrays.toString(vector);

            DocumentPiece piece = DocumentPiece.builder()
                    .pieceIndex(i)
                    .content(content)
                    .embedding(vectorStr)
                    .document(doc)
                    .build();
            doc.addChunk(piece);
        }

        docRepository.save(doc);
    }

    public List<Doc> getAllDocs() {
        return docRepository.findAll();
    }

    public List<DocSearchResultDto> search(String query) {
        float[] queryVector = embeddingModel.embed(query).content().vector();
        String queryVectorStr = Arrays.toString(queryVector);

        List<DocumentPiece> closestPieces = pieceRepository.findTopKClosest(queryVectorStr, 10);

        Map<Long, DocSearchResultDto> resultsMap = new HashMap<>();

        for (DocumentPiece piece : closestPieces) {
            Doc doc = piece.getDocument();
            DocSearchResultDto dto = resultsMap.computeIfAbsent(doc.getId(), id -> new DocSearchResultDto(
                    doc.getId(),
                    doc.getFileName(),
                    doc.getSourceType(),
                    doc.getPdfTitle(),
                    doc.getPdfAuthor(),
                    null, // bestPageNumber
                    null, // bestScore
                    null, // averageScore
                    0,    // matchedPieceCount
                    new ArrayList<>()
            ));

            dto.topPieces().add(new SearchResultDto(
                    piece.getId(),
                    doc.getId(),
                    doc.getFileName(),
                    doc.getSourceType(),
                    doc.getPdfTitle(),
                    doc.getPdfAuthor(),
                    piece.getContent(),
                    null, // highlightedContent
                    piece.getPieceIndex(),
                    piece.getPageNumber(),
                    null, // semanticScore (could be calculated if needed)
                    null, // keywordScore
                    null, // combinedScore
                    null, // rankExplanation
                    "SEMANTIC"
            ));
        }
        
        List<DocSearchResultDto> finalResults = new ArrayList<>();
        for (Map.Entry<Long, DocSearchResultDto> entry : resultsMap.entrySet()) {
            DocSearchResultDto temp = entry.getValue();
            finalResults.add(new DocSearchResultDto(
                    temp.documentId(),
                    temp.fileName(),
                    temp.sourceType(),
                    temp.pdfTitle(),
                    temp.pdfAuthor(),
                    temp.bestPageNumber(),
                    temp.bestScore(),
                    temp.averageScore(),
                    temp.topPieces().size(),
                    temp.topPieces()
            ));
        }

        return finalResults;
    }
}
