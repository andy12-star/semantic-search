package com.unibuc.ts.semanticsearch.repository;

import com.unibuc.ts.semanticsearch.model.DocumentPiece;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DocumentPieceRepository extends JpaRepository<DocumentPiece, Long> {

    @Query(value = """
            SELECT * FROM (
                SELECT 
                    dp.id as piece_id, 
                    dp.piece_index, 
                    dp.page_number, 
                    dp.content, 
                    d.id as doc_id,
                    d.file_name,
                    d.source_type,
                    d.pdf_title,
                    d.pdf_author,
                    (1 - VECTOR_DISTANCE(dp.embedding, TO_VECTOR(:queryVector), COSINE)) as score
                FROM document_pieces dp
                JOIN documents d ON dp.document_id = d.id
                WHERE (:docId IS NULL OR d.id = :docId)
                ORDER BY score DESC
            ) WHERE rownum <= :topK
            """, nativeQuery = true)
    List<Object[]> findTopKClosestNative(@Param("queryVector") String queryVector, @Param("topK") int topK, @Param("docId") Long docId);

    @Query(value = """
            SELECT 
                dp.id as piece_id, 
                dp.piece_index, 
                dp.page_number, 
                dp.content, 
                d.id as doc_id,
                d.file_name,
                d.source_type,
                d.pdf_title,
                d.pdf_author,
                1.0 as score
            FROM document_pieces dp
            JOIN documents d ON dp.document_id = d.id
            WHERE LOWER(dp.content) LIKE LOWER(CONCAT('%', CONCAT(:keyword, '%')))
              AND (:docId IS NULL OR d.id = :docId)
            FETCH FIRST :topK ROWS ONLY
            """, nativeQuery = true)
    List<Object[]> findByKeywordNative(@Param("keyword") String keyword, @Param("topK") int topK, @Param("docId") Long docId);
}
