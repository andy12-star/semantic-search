package com.unibuc.ts.semanticsearch.service;


import com.unibuc.ts.semanticsearch.dto.*;
import com.unibuc.ts.semanticsearch.model.Doc;
import com.unibuc.ts.semanticsearch.model.DocumentPiece;
import com.unibuc.ts.semanticsearch.repository.DocRepository;
import com.unibuc.ts.semanticsearch.repository.DocumentPieceRepository;
import dev.langchain4j.model.embedding.EmbeddingModel;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.sql.Timestamp;
import java.text.BreakIterator;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DocumentService {

    private static final int CHUNK_SIZE = 700;
    private static final int CHUNK_OVERLAP = 150;
    private static final int MIN_LIMIT = 1;
    private static final int MAX_LIMIT = 25;
    private static final int MAX_HIGHLIGHTED_SENTENCES = 2;
    private static final double MIN_SEMANTIC_HIGHLIGHT_SCORE = 0.15;

    private final DocRepository documentRepository;
    private final DocumentPieceRepository documentPieceRepository;
    private final EmbeddingModel embeddingModel;
    private final TextChunkerService textChunkerService;
    private final DocumentTextExtractorService textExtractorService;

    @Transactional
    public DocSummaryDto saveDocumentWithPieces(String fileName, String sourceType, String content) {
        String safeFileName = normalizeFileName(fileName);
        ExtractedDoc extracted = new ExtractedDoc(
                safeFileName,
                normalizeSourceType(sourceType, safeFileName),
                null, null, null,
                List.of(new ExtractedPage(null, content))
        );
        return saveExtractedDocument(extracted);
    }

    @Transactional
    public DocSummaryDto saveMultipartDocument(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Fisierul incarcat nu poate fi gol");
        }
        return saveExtractedDocument(textExtractorService.extractDoc(file));
    }

    @Transactional(readOnly = true)
    public List<SearchResultDto> search(String query, int limit, String mode, Long documentId, boolean rerank) {
        String normalizedMode = mode == null ? "semantic" : mode.toLowerCase(Locale.ROOT).trim();
        int safeLimit = normalizeLimit(limit);
        return switch (normalizedMode) {
            case "keyword" -> searchKeyword(query, safeLimit, documentId, rerank);
            case "hybrid"  -> searchHybrid(query, safeLimit, documentId, rerank);
            default        -> searchSemantically(query, safeLimit, documentId, rerank);
        };
    }

    @Transactional(readOnly = true)
    public List<DocSearchResultDto> searchAggregatedByDocument(
            String query, int limit, String mode, Long documentId, boolean rerank) {
        int safeLimit = normalizeLimit(limit);
        List<SearchResultDto> pieceResults = search(query, Math.min(MAX_LIMIT, safeLimit * 4), mode, documentId, rerank);
        return pieceResults.stream()
                .collect(Collectors.groupingBy(SearchResultDto::documentId, LinkedHashMap::new, Collectors.toList()))
                .values().stream()
                .map(results -> {
                    SearchResultDto best = results.stream()
                            .max(Comparator.comparing(SearchResultDto::combinedScore)).orElseThrow();
                    double avgScore = results.stream().mapToDouble(SearchResultDto::combinedScore).average().orElse(0.0);
                    return new DocSearchResultDto(
                            best.documentId(), best.fileName(), best.sourceType(),
                            best.pdfTitle(), best.pdfAuthor(), best.pageNumber(),
                            best.combinedScore(), avgScore, results.size(),
                            results.stream()
                                    .sorted(Comparator.comparing(SearchResultDto::combinedScore).reversed())
                                    .limit(3).toList()
                    );
                })
                .sorted(Comparator.comparing(DocSearchResultDto::bestScore).reversed())
                .limit(safeLimit).toList();
    }

    @Transactional(readOnly = true)
    public List<SearchResultDto> searchSemantically(String query, int limit, Long documentId, boolean rerank) {
        if (query == null || query.isBlank()) return List.of();

        int candidateLimit = Math.min(MAX_LIMIT, Math.max(limit * 3, limit));
        String queryEmbedding = toOracleVector(embeddingModel.embed(query).content().vector());

        List<SearchCandidate> candidates = documentPieceRepository
                .semanticSearch(queryEmbedding, candidateLimit, documentId)
                .stream().map(row -> mapSemanticRow(row, query)).toList();

        return rankCandidates(candidates, query, "semantic", rerank).stream()
                .limit(normalizeLimit(limit))
                .map(c -> c.toDto("semantic")).toList();
    }

    @Transactional(readOnly = true)
    public List<SearchResultDto> searchKeyword(String query, int limit, Long documentId, boolean rerank) {
        if (query == null || query.isBlank()) return List.of();

        List<SearchCandidate> candidates = documentPieceRepository
                .keywordSearch(query, documentId).stream()
                .map(piece -> mapKeywordPiece(piece, query)).toList();

        return rankCandidates(candidates, query, "keyword", rerank).stream()
                .limit(normalizeLimit(limit))
                .map(c -> c.toDto("keyword")).toList();
    }

    @Transactional(readOnly = true)
    public List<DocSummaryDto> getAllDocuments() {
        return documentRepository.findAll().stream()
                .sorted(Comparator.comparing(Doc::getUploadedAt,
                        Comparator.nullsLast(Comparator.naturalOrder())).reversed())
                .map(this::mapToSummary).toList();
    }

    @Transactional(readOnly = true)
    public List<PieceDto> getPiecesForDocument(Long documentId) {
        if (!documentRepository.existsById(documentId)) {
            throw new EntityNotFoundException("Document not found: " + documentId);
        }
        return documentPieceRepository.findByDocumentIdOrderByPieceIndexAsc(documentId).stream()
                .map(c -> new PieceDto(c.getId(), c.getPieceIndex(), c.getPageNumber(),
                        c.getContent(), c.getContent() == null ? 0 : c.getContent().length()))
                .toList();
    }

    @Transactional(readOnly = true)
    public DocStatsDto getStats() {
        List<Doc> docs = documentRepository.findAll();
        List<DocumentPiece> pieces = documentPieceRepository.findAll();

        long totalChars = pieces.stream()
                .map(DocumentPiece::getContent).filter(Objects::nonNull)
                .mapToLong(String::length).sum();

        LocalDateTime lastUploaded = docs.stream()
                .map(Doc::getUploadedAt).filter(Objects::nonNull)
                .max(Comparator.naturalOrder()).orElse(null);

        Map<String, Long> sourceTypeCounts = docs.stream()
                .map(d -> d.getSourceType() == null ? "manual" : d.getSourceType())
                .collect(Collectors.groupingBy(Function.identity(), LinkedHashMap::new, Collectors.counting()));

        long docCount = docs.size();
        return new DocStatsDto(
                docCount, (long) pieces.size(), totalChars,
                docCount == 0 ? 0.0 : (double) pieces.size() / docCount,
                lastUploaded, sourceTypeCounts
        );
    }

    @Transactional
    public void deleteDocument(Long documentId) {
        if (!documentRepository.existsById(documentId)) {
            throw new EntityNotFoundException("Document not found: " + documentId);
        }
        documentRepository.deleteById(documentId);
    }

    private DocSummaryDto saveExtractedDocument(ExtractedDoc extracted) {
        String safeFileName = normalizeFileName(extracted.fileName());
        String safeSourceType = normalizeSourceType(extracted.sourceType(), safeFileName);

        List<TextPiece> pieces = textChunkerService.piecePages(extracted.pages(), CHUNK_SIZE, CHUNK_OVERLAP);
        if (pieces.isEmpty()) {
            throw new IllegalArgumentException("Documentul nu a produs niciun piece");
        }

        Doc document = Doc.builder()
                .fileName(safeFileName).sourceType(safeSourceType)
                .uploadedAt(LocalDateTime.now())
                .pdfTitle(extracted.pdfTitle()).pdfAuthor(extracted.pdfAuthor())
                .fileSizeBytes(extracted.fileSizeBytes())
                .build();

        int index = 0;
        for (TextPiece tc : pieces) {
            String normalized = normalizeContent(tc.content());
            if (normalized.isBlank()) continue;
            DocumentPiece piece = DocumentPiece.builder()
                    .pieceIndex(index++)
                    .pageNumber(tc.pageNumber())
                    .content(normalized)
                    .embedding(toOracleVector(embeddingModel.embed(normalized).content().vector()))
                    .build();
            document.addChunk(piece);
        }

        if (document.getPieces().isEmpty()) {
            throw new IllegalArgumentException("Documentul nu a produs niciun piece");
        }

        return mapToSummary(documentRepository.save(document));
    }

    private List<SearchResultDto> searchHybrid(String query, int limit, Long documentId, boolean rerank) {
        if (query == null || query.isBlank()) return List.of();

        int candidateLimit = Math.min(MAX_LIMIT, Math.max(limit * 3, limit));
        Map<Long, SearchCandidate> merged = new LinkedHashMap<>();

        String queryEmbedding = toOracleVector(embeddingModel.embed(query).content().vector());
        documentPieceRepository.semanticSearch(queryEmbedding, candidateLimit, documentId).stream()
                .map(row -> mapSemanticRow(row, query))
                .forEach(c -> merged.merge(c.pieceId, c, SearchCandidate::merge));

        documentPieceRepository.keywordSearch(query, documentId).stream()
                .map(piece -> mapKeywordPiece(piece, query))
                .forEach(c -> merged.merge(c.pieceId, c, SearchCandidate::merge));

        return rankCandidates(new ArrayList<>(merged.values()), query, "hybrid", rerank).stream()
                .limit(limit)
                .map(c -> c.toDto(c.semanticScore > 0 && c.keywordScore > 0 ? "hybrid"
                        : c.semanticScore > 0 ? "semantic" : "keyword"))
                .toList();
    }

    private List<SearchCandidate> rankCandidates(List<SearchCandidate> candidates, String query,
                                                 String mode, boolean rerank) {
        Map<Long, Long> matchesPerDoc = candidates.stream()
                .collect(Collectors.groupingBy(c -> c.documentId, Collectors.counting()));

        candidates.forEach(c -> {
            c.exactPhraseScore = scoreExactPhrase(query, c.content);
            c.metadataScore    = scoreMetadataMatch(query, c.fileName, c.pdfTitle, c.pdfAuthor);
            c.recencyScore     = scoreRecency(c.uploadedAt);
            c.lengthScore      = scorePieceLength(c.content);
            c.documentBoost    = Math.min(0.08, matchesPerDoc.getOrDefault(c.documentId, 1L) * 0.02);
            c.combinedScore    = rerank ? scoreCandidate(c, mode) : scoreCandidateSimple(c, mode);
            c.rankExplanation  = rerank ? buildExplanation(c) : buildSimpleExplanation(c, mode);
            c.highlightedContent = highlightSemantically(c.content, query);
        });

        return candidates.stream()
                .sorted(Comparator.comparing(SearchCandidate::combinedScore).reversed())
                .toList();
    }

    private double scoreCandidate(SearchCandidate c, String mode) {
        double score = switch (mode) {
            case "keyword" -> c.keywordScore * 0.70 + c.exactPhraseScore * 0.15
                    + c.metadataScore * 0.05 + c.recencyScore * 0.03 + c.lengthScore * 0.07;
            case "hybrid"  -> c.semanticScore * 0.55 + c.keywordScore * 0.25
                    + c.exactPhraseScore * 0.08 + c.metadataScore * 0.05
                    + c.recencyScore * 0.03 + c.lengthScore * 0.04;
            default        -> c.semanticScore * 0.72 + c.keywordScore * 0.08
                    + c.exactPhraseScore * 0.08 + c.metadataScore * 0.05
                    + c.recencyScore * 0.03 + c.lengthScore * 0.04;
        };
        return clamp(score + c.documentBoost);
    }

    private double scoreCandidateSimple(SearchCandidate c, String mode) {
        return switch (mode) {
            case "keyword" -> clamp(c.keywordScore);
            case "hybrid"  -> clamp(c.semanticScore * 0.75 + c.keywordScore * 0.25);
            default        -> clamp(c.semanticScore);
        };
    }

    private SearchCandidate mapSemanticRow(Object[] row, String query) {
        SearchCandidate c = new SearchCandidate();
        c.pieceId    = ((Number) row[0]).longValue();
        c.documentId = ((Number) row[1]).longValue();
        c.fileName   = str(row[2]);
        c.sourceType = str(row[3]);
        c.pdfTitle   = str(row[4]);
        c.pdfAuthor  = str(row[5]);
        c.uploadedAt = toLocalDateTime(row[6]);
        c.content    = str(row[7]);
        c.pieceIndex = ((Number) row[8]).intValue();
        c.pageNumber = row[9] == null ? null : ((Number) row[9]).intValue();
        double distance = ((Number) row[10]).doubleValue();
        c.semanticScore = clamp(1.0 - distance);
        c.keywordScore  = scoreKeyword(query, c.content);
        return c;
    }

    private SearchCandidate mapKeywordPiece(DocumentPiece piece, String query) {
        SearchCandidate c = new SearchCandidate();
        c.pieceId    = piece.getId();
        c.documentId = piece.getDocument().getId();
        c.fileName   = piece.getDocument().getFileName();
        c.sourceType = piece.getDocument().getSourceType();
        c.pdfTitle   = piece.getDocument().getPdfTitle();
        c.pdfAuthor  = piece.getDocument().getPdfAuthor();
        c.uploadedAt = piece.getDocument().getUploadedAt();
        c.content    = piece.getContent();
        c.pieceIndex = piece.getPieceIndex();
        c.pageNumber = piece.getPageNumber();
        c.semanticScore = 0.0;
        c.keywordScore  = scoreKeyword(query, c.content);
        return c;
    }

    private DocSummaryDto mapToSummary(Doc doc) {
        return new DocSummaryDto(
                doc.getId(), doc.getFileName(), doc.getSourceType(), doc.getUploadedAt(),
                doc.getPdfTitle(), doc.getPdfAuthor(), doc.getFileSizeBytes(),
                documentPieceRepository.countByDocumentId(doc.getId())
        );
    }

    private String highlightSemantically(String content, String query) {
        if (content == null || content.isBlank()) return "";

        List<TextSegment> segments = splitSentences(content);
        if (segments.isEmpty() || query == null || query.isBlank()) return escapeHtml(content);

        float[] queryVec = embeddingModel.embed(query).content().vector();
        List<ScoredSegment> scored = segments.stream()
                .filter(s -> !s.text().isBlank())
                .map(s -> new ScoredSegment(s, cosineSim(queryVec,
                        embeddingModel.embed(s.text()).content().vector())))
                .sorted(Comparator.comparing(ScoredSegment::score).reversed())
                .toList();

        if (scored.isEmpty() || scored.get(0).score() < MIN_SEMANTIC_HIGHLIGHT_SCORE) {
            return escapeHtml(content);
        }

        Set<Integer> highlighted = scored.stream()
                .limit(MAX_HIGHLIGHTED_SENTENCES)
                .map(s -> s.segment().start())
                .collect(Collectors.toCollection(HashSet::new));

        StringBuilder html = new StringBuilder();
        for (TextSegment seg : segments) {
            String escaped = escapeHtml(seg.text());
            if (highlighted.contains(seg.start())) {
                html.append("<mark class=\"semantic-highlight\">").append(escaped).append("</mark>");
            } else {
                html.append(escaped);
            }
        }
        return html.toString();
    }

    private List<TextSegment> splitSentences(String content) {
        BreakIterator it = BreakIterator.getSentenceInstance(Locale.forLanguageTag("ro-RO"));
        it.setText(content);
        List<TextSegment> result = new ArrayList<>();
        int start = it.first();
        for (int end = it.next(); end != BreakIterator.DONE; start = end, end = it.next()) {
            String s = content.substring(start, end);
            if (!s.isBlank()) result.add(new TextSegment(start, s));
        }
        if (result.isEmpty()) result.add(new TextSegment(0, content));
        return result;
    }

    private double scoreKeyword(String query, String content) {
        List<String> terms = extractTerms(query);
        if (terms.isEmpty() || content == null || content.isBlank()) return 0.0;
        String lower = content.toLowerCase(Locale.ROOT);
        long matched = terms.stream().filter(lower::contains).count();
        return clamp((double) matched / terms.size());
    }

    private double scoreExactPhrase(String query, String content) {
        if (query == null || query.isBlank() || content == null || content.isBlank()) return 0.0;
        return content.toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT).trim()) ? 1.0 : 0.0;
    }

    private double scoreMetadataMatch(String query, String... values) {
        List<String> terms = extractTerms(query);
        if (terms.isEmpty()) return 0.0;
        String meta = Arrays.stream(values).filter(v -> v != null && !v.isBlank())
                .collect(Collectors.joining(" ")).toLowerCase(Locale.ROOT);
        if (meta.isBlank()) return 0.0;
        long matched = terms.stream().filter(meta::contains).count();
        return clamp((double) matched / terms.size());
    }

    private double scoreRecency(LocalDateTime uploadedAt) {
        if (uploadedAt == null) return 0.0;
        long days = Math.max(0, Duration.between(uploadedAt, LocalDateTime.now()).toDays());
        return clamp(1.0 / (1.0 + (days / 30.0)));
    }

    private double scorePieceLength(String content) {
        if (content == null || content.isBlank()) return 0.0;
        int target = 850, length = content.length();
        return clamp(1.0 - (Math.abs(length - target) / (double) target));
    }

    private String buildExplanation(SearchCandidate c) {
        return "semantic=" + pct(c.semanticScore) + ", keyword=" + pct(c.keywordScore)
                + ", exact=" + pct(c.exactPhraseScore) + ", metadata=" + pct(c.metadataScore)
                + ", recency=" + pct(c.recencyScore) + ", length=" + pct(c.lengthScore)
                + ", docBoost=" + pct(c.documentBoost);
    }

    private String buildSimpleExplanation(SearchCandidate c, String mode) {
        return switch (mode) {
            case "keyword" -> "re-ranking dezactivat: keyword=" + pct(c.keywordScore);
            case "hybrid"  -> "re-ranking dezactivat: semantic=" + pct(c.semanticScore)
                    + ", keyword=" + pct(c.keywordScore);
            default        -> "re-ranking dezactivat: similaritate vectoriala=" + pct(c.semanticScore);
        };
    }

    private double cosineSim(float[] a, float[] b) {
        double dot = 0, na = 0, nb = 0;
        int len = Math.min(a.length, b.length);
        for (int i = 0; i < len; i++) { dot += a[i] * b[i]; na += a[i] * a[i]; nb += b[i] * b[i]; }
        return (na == 0 || nb == 0) ? 0.0 : dot / (Math.sqrt(na) * Math.sqrt(nb));
    }

    private List<String> extractTerms(String query) {
        if (query == null || query.isBlank()) return List.of();
        return List.of(query.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+")).stream()
                .filter(t -> t.length() >= 2).distinct().toList();
    }

    private String toOracleVector(float[] vector) {
        StringJoiner sj = new StringJoiner(",", "[", "]");
        for (float v : vector) sj.add(Float.toString(v));
        return sj.toString();
    }


    private String normalizeContent(String content) {
        return content == null ? "" : content.replace("", " ").replaceAll("[\\t\\x0B\\f\\r]+", " ").trim();
    }

    private String normalizeFileName(String name) {
        if (name == null || name.isBlank()) return "untitled.txt";
        return name.trim().replaceAll("[\\\\/:*?\"<>|]+", "_");
    }

    private String normalizeSourceType(String sourceType, String fileName) {
        String norm = sourceType == null ? "" : sourceType.trim().toLowerCase(Locale.ROOT);
        if (List.of("pdf", "txt", "md", "manual").contains(norm)) return norm;
        return textExtractorService.detectSourceType(fileName);
    }

    private int normalizeLimit(int limit) { return Math.max(MIN_LIMIT, Math.min(MAX_LIMIT, limit)); }

    private double clamp(double v) { return Math.max(0.0, Math.min(1.0, v)); }

    private String pct(double v) { return Math.round(v * 100) + "%"; }

    private String str(Object o) { return o == null ? null : o.toString(); }

    private LocalDateTime toLocalDateTime(Object o) {
        if (o instanceof Timestamp ts) return ts.toLocalDateTime();
        if (o instanceof LocalDateTime ldt) return ldt;
        return null;
    }

    private String escapeHtml(String v) {
        return v.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }

    private record TextSegment(int start, String text) {}
    private record ScoredSegment(TextSegment segment, double score) {}

    private static final class SearchCandidate {
        Long pieceId, documentId;
        String fileName, sourceType, pdfTitle, pdfAuthor, content, highlightedContent, rankExplanation;
        Integer pieceIndex, pageNumber;
        LocalDateTime uploadedAt;
        double semanticScore, keywordScore, exactPhraseScore, metadataScore,
                recencyScore, lengthScore, documentBoost, combinedScore;

        static SearchCandidate merge(SearchCandidate a, SearchCandidate b) {
            a.semanticScore = Math.max(a.semanticScore, b.semanticScore);
            a.keywordScore  = Math.max(a.keywordScore,  b.keywordScore);
            return a;
        }

        double combinedScore() { return combinedScore; }

        SearchResultDto toDto(String matchType) {
            return new SearchResultDto(pieceId, documentId, fileName, sourceType, pdfTitle, pdfAuthor,
                    content, highlightedContent, pieceIndex, pageNumber,
                    semanticScore, keywordScore, combinedScore, rankExplanation, matchType);
        }
    }
}
