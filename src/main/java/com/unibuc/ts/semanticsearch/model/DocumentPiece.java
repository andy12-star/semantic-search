package com.unibuc.ts.semanticsearch.model;

import jakarta.persistence.*;

@Entity
@Table(name = "document_pieces")
public class DocumentPiece {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "piece_index", nullable = false)
    private Integer pieceIndex;

    @Column(name = "page_number")
    private Integer pageNumber;

    @Lob
    @Column(nullable = false, columnDefinition = "CLOB")
    private String content;

    @Column(nullable = false, columnDefinition = "VECTOR")
    private String embedding;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "document_id", nullable = false)
    private Doc document;

    public DocumentPiece() {}

    public static DocumentPieceBuilder builder() {
        return new DocumentPieceBuilder();
    }

    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Integer getPieceIndex() { return pieceIndex; }
    public void setPieceIndex(Integer pieceIndex) { this.pieceIndex = pieceIndex; }
    public Integer getPageNumber() { return pageNumber; }
    public void setPageNumber(Integer pageNumber) { this.pageNumber = pageNumber; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public String getEmbedding() { return embedding; }
    public void setEmbedding(String embedding) { this.embedding = embedding; }
    public Doc getDocument() { return document; }
    public void setDocument(Doc document) { this.document = document; }

    public static class DocumentPieceBuilder {
        private Integer pieceIndex;
        private Integer pageNumber;
        private String content;
        private String embedding;
        private Doc document;

        public DocumentPieceBuilder pieceIndex(Integer pieceIndex) { this.pieceIndex = pieceIndex; return this; }
        public DocumentPieceBuilder pageNumber(Integer pageNumber) { this.pageNumber = pageNumber; return this; }
        public DocumentPieceBuilder content(String content) { this.content = content; return this; }
        public DocumentPieceBuilder embedding(String embedding) { this.embedding = embedding; return this; }
        public DocumentPieceBuilder document(Doc document) { this.document = document; return this; }

        public DocumentPiece build() {
            DocumentPiece piece = new DocumentPiece();
            piece.setPieceIndex(this.pieceIndex);
            piece.setPageNumber(this.pageNumber);
            piece.setContent(this.content);
            piece.setEmbedding(this.embedding);
            piece.setDocument(this.document);
            return piece;
        }
    }
}
