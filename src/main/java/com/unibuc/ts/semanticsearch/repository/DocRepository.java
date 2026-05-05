package com.unibuc.ts.semanticsearch.repository;

import com.unibuc.ts.semanticsearch.model.Doc;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface DocRepository extends JpaRepository<Doc, Long> {
}
