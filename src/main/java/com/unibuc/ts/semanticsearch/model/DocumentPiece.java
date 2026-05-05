package com.unibuc.ts.semanticsearch.model;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "document_pieces")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DocumentPiece{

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
}