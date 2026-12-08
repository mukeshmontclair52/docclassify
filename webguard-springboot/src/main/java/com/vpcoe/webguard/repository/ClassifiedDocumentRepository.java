package com.vpcoe.webguard.repository;

import com.vpcoe.webguard.model.ClassifiedDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ClassifiedDocumentRepository extends JpaRepository<ClassifiedDocument, Long> {
    List<ClassifiedDocument> findByPredictedCategory(String predictedCategory);
    List<ClassifiedDocument> findTop20ByOrderByClassifiedAtDesc();
}
