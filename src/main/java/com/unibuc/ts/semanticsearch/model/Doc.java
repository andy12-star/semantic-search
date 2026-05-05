package com.unibuc.ts.semanticsearch.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "documents")
public class Doc {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "file_name", nullable = false)
    private String fileName;

    @Column(name = "source_type")
    private String sourceType;

    @Column(name = "uploaded_at")
    private LocalDateTime uploadedAt;

    @Column(name = "pdf_title")
    private String pdfTitle;

    @Column(name = "pdf_author")
    private String pdfAuthor;

    @Column(name = "file_size_bytes")
    private Long fileSizeBytes;

    @OneToMany(mappedBy = "document", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<DocumentPiece> pieces = new ArrayList<>();

    public Doc() {}

    public Doc(String fileName, String sourceType, LocalDateTime uploadedAt) {
        this.fileName = fileName;
        this.sourceType = sourceType;
        this.uploadedAt = uploadedAt;
    }

    public static DocBuilder builder() {
        return new DocBuilder();
    }

    public void addChunk(DocumentPiece piece) {
        pieces.add(piece);
        piece.setDocument(this);
    }

    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public LocalDateTime getUploadedAt() { return uploadedAt; }
    public void setUploadedAt(LocalDateTime uploadedAt) { this.uploadedAt = uploadedAt; }
    public String getPdfTitle() { return pdfTitle; }
    public void setPdfTitle(String pdfTitle) { this.pdfTitle = pdfTitle; }
    public String getPdfAuthor() { return pdfAuthor; }
    public void setPdfAuthor(String pdfAuthor) { this.pdfAuthor = pdfAuthor; }
    public Long getFileSizeBytes() { return fileSizeBytes; }
    public void setFileSizeBytes(Long fileSizeBytes) { this.fileSizeBytes = fileSizeBytes; }
    public List<DocumentPiece> getPieces() { return pieces; }
    public void setPieces(List<DocumentPiece> pieces) { this.pieces = pieces; }

    public static class DocBuilder {
        private String fileName;
        private String sourceType;
        private LocalDateTime uploadedAt;
        private String pdfTitle;
        private String pdfAuthor;
        private Long fileSizeBytes;

        public DocBuilder fileName(String fileName) { this.fileName = fileName; return this; }
        public DocBuilder sourceType(String sourceType) { this.sourceType = sourceType; return this; }
        public DocBuilder uploadedAt(LocalDateTime uploadedAt) { this.uploadedAt = uploadedAt; return this; }
        public DocBuilder pdfTitle(String pdfTitle) { this.pdfTitle = pdfTitle; return this; }
        public DocBuilder pdfAuthor(String pdfAuthor) { this.pdfAuthor = pdfAuthor; return this; }
        public DocBuilder fileSizeBytes(Long fileSizeBytes) { this.fileSizeBytes = fileSizeBytes; return this; }

        public Doc build() {
            Doc doc = new Doc();
            doc.setFileName(this.fileName);
            doc.setSourceType(this.sourceType);
            doc.setUploadedAt(this.uploadedAt);
            doc.setPdfTitle(this.pdfTitle);
            doc.setPdfAuthor(this.pdfAuthor);
            doc.setFileSizeBytes(this.fileSizeBytes);
            return doc;
        }
    }
}
