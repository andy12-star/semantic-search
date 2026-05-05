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
                SELECT dp.*, VECTOR_DISTANCE(dp.embedding, TO_VECTOR(:queryVector), COSINE) as distance
                FROM document_pieces dp
                ORDER BY distance ASC
            ) WHERE rownum <= :topK
            """, nativeQuery = true)
    List<DocumentPiece> findTopKClosest(@Param("queryVector") String queryVector, @Param("topK") int topK);
}
